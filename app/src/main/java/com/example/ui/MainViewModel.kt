package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CoopPlayerState
import com.example.data.CoopRoom
import com.example.data.EquipmentStorageState
import com.example.data.GameStore
import com.example.data.LanCoopManager
import com.example.data.LanRoomBeacon
import com.example.data.LeaderboardEntry
import com.example.data.LocalSettingsAndSaveStore
import com.example.data.PetProgressState
import com.example.data.PlayerControlSettings
import com.example.data.RemotePeerPacket
import com.example.data.SavedRunState
import com.example.data.UserProfile
import com.example.game.catalog.EquipRarity
import com.example.game.catalog.EquipSlot
import com.example.game.catalog.EquipmentCatalog
import com.example.game.catalog.EquipmentItem
import com.example.game.catalog.EventAndAchievementCatalog
import com.example.game.catalog.HeroCatalog
import com.example.game.engine.GameMode
import com.example.game.engine.MetaBonuses
import com.example.game.engine.RemoteTeammateRender
import com.example.game.engine.RunSummary
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.pow
import kotlin.math.roundToLong

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TalentKind(val fieldKey: String, val title: String, val desc: String, val maxLevel: Int) {
    ATK("atkLevel", "利刃淬炼", "每级攻击力 +8%", 20),
    HP("hpLevel", "铁壁体魄", "每级生命 +15，护盾 +8", 20),
    CRIT("critLevel", "疾风直觉", "每级暴击 +2.5%，移速 +2%", 20),
    ENERGY("energyLevel", "星能循环", "每级回蓝 +12%，冷却 -2.5%", 20),
    GREED("greedLevel", "寻宝嗅觉", "每级魂晶收益 +15%，提升掉率", 20)
}

class MainViewModel(
    private val repository: GameStore,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val settingsStore: LocalSettingsAndSaveStore? = null
) : ViewModel() {

    val lanManager = LanCoopManager()

    private val _fallbackSettings = MutableStateFlow(PlayerControlSettings())
    val controlSettings: StateFlow<PlayerControlSettings> =
        settingsStore?.settings ?: _fallbackSettings.asStateFlow()

    private val _fallbackSavedRun = MutableStateFlow<SavedRunState?>(null)
    val savedRun: StateFlow<SavedRunState?> =
        settingsStore?.savedRun ?: _fallbackSavedRun.asStateFlow()

    private val _fallbackEquipment = MutableStateFlow(
        EquipmentStorageState(shopOffers = EquipmentCatalog.generateBlackMarketStock())
    )
    val equipmentState: StateFlow<EquipmentStorageState> =
        settingsStore?.equipmentState ?: _fallbackEquipment.asStateFlow()

    private val _fallbackClaimedAch = MutableStateFlow<Set<String>>(emptySet())
    val claimedAchievementIds: StateFlow<Set<String>> =
        settingsStore?.claimedAchievementIds ?: _fallbackClaimedAch.asStateFlow()

    private val _fallbackPetProgress = MutableStateFlow(PetProgressState())
    val petProgressState: StateFlow<PetProgressState> =
        settingsStore?.petProgressState ?: _fallbackPetProgress.asStateFlow()

    private fun updatePetProgress(transform: (PetProgressState) -> PetProgressState) {
        if (settingsStore != null) {
            settingsStore.updatePetProgress(transform)
        } else {
            _fallbackPetProgress.value = transform(_fallbackPetProgress.value)
        }
    }

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _celebrationEvent = MutableStateFlow<CelebrationFxEvent?>(null)
    val celebrationEvent: StateFlow<CelebrationFxEvent?> = _celebrationEvent.asStateFlow()
    private var celebrationSeq = 1L

    private fun emitCelebration(
        kind: CelebrationKind,
        title: String,
        subtitle: String,
        accentColor: androidx.compose.ui.graphics.Color
    ) {
        _celebrationEvent.value = CelebrationFxEvent(
            id = System.nanoTime() + (celebrationSeq++),
            kind = kind,
            title = title,
            subtitle = subtitle,
            accentColor = accentColor
        )
    }

    fun clearCelebrationEvent() {
        _celebrationEvent.value = null
    }

    private val economyOpInFlight = AtomicBoolean(false)

    private inline fun launchEconomyOp(crossinline block: suspend () -> Unit) {
        if (!economyOpInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                block()
            } finally {
                economyOpInFlight.set(false)
            }
        }
    }

    private val _activeRoomId = MutableStateFlow<String?>(null)
    private val _activeRoom = MutableStateFlow<CoopRoom?>(null)
    val activeRoom: StateFlow<CoopRoom?> = _activeRoom.asStateFlow()

    private val _onlineTeammates = MutableStateFlow<Map<String, CoopPlayerState>>(emptyMap())
    private var activeRoomJob: Job? = null
    private val teammateJobs = HashMap<String, Job>()
    private var wroteCoopPlayerDocOnce = false
    private var playedCoopInSession = false

    val profileState: StateFlow<UiState<UserProfile>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile>> { profile ->
            if (profile != null) UiState.Success(profile) else UiState.Loading
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Profile stream error", rootError)
            emit(UiState.Error(rootError.message ?: "无法读取云端档案"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Leaderboard stream error", rootError)
            emit(UiState.Error(rootError.message ?: "排行榜加载失败"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val openRoomsState: StateFlow<UiState<List<CoopRoom>>> = repository.observeOpenRooms()
        .map<List<CoopRoom>, UiState<List<CoopRoom>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Open rooms stream error", rootError)
            emit(UiState.Error(rootError.message ?: "联机房间加载失败"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val lanRooms: StateFlow<List<LanRoomBeacon>> = lanManager.discoveredRooms
    val lanStatus: StateFlow<String> = lanManager.lanStatus
    val isLanActive: StateFlow<Boolean> = lanManager.isLanActive
    val localIp: StateFlow<String> = lanManager.localIp

    val mergedTeammates: StateFlow<List<RemoteTeammateRender>> = combine(
        _onlineTeammates,
        lanManager.remotePeers
    ) { online, lan ->
        val out = ArrayList<RemoteTeammateRender>()
        for ((uid, st) in online) {
            if (uid == currentUserId) continue
            out.add(
                RemoteTeammateRender(
                    uid = uid,
                    name = st.playerName,
                    heroId = st.heroId,
                    skinId = st.skinId,
                    x = st.x.toFloat(),
                    y = st.y.toFloat(),
                    aimAngle = st.aimAngle.toFloat(),
                    hp = st.hp.toInt(),
                    maxHp = st.maxHp.toInt(),
                    weaponName = st.weaponName,
                    firing = st.firing,
                    skillActive = st.skillActive,
                    kills = st.kills.toInt(),
                    alive = st.alive
                )
            )
        }
        for ((peerId, p) in lan) {
            if (peerId == currentUserId) continue
            out.add(
                RemoteTeammateRender(
                    uid = peerId,
                    name = p.playerName,
                    heroId = p.heroId,
                    skinId = p.skinId,
                    x = p.x,
                    y = p.y,
                    aimAngle = p.aimAngle,
                    hp = p.hp,
                    maxHp = p.maxHp,
                    weaponName = p.weaponName,
                    firing = p.firing,
                    skillActive = p.skillActive,
                    kills = p.kills,
                    alive = p.alive
                )
            )
        }
        out
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            val res = repository.ensureProfileExists(currentUserId, initialDisplayName)
            res.onFailure { _statusToast.value = "初始化档案失败：${it.localizedMessage}" }
        }
        lanManager.startDiscovery()
    }

    fun currentProfileOrDefault(): UserProfile =
        (profileState.value as? UiState.Success)?.data
            ?: UserProfile(id = currentUserId, userId = currentUserId, displayName = initialDisplayName)

    fun computeMetaBonuses(profile: UserProfile): MetaBonuses {
        val gear = EquipmentCatalog.aggregateTotals(equipmentState.value.equippedItems())
        return MetaBonuses(
            atkMultiplier = 1f + profile.atkLevel * 0.08f + gear.atkPct / 100f,
            bonusMaxHp = (profile.hpLevel * 15).toInt() + gear.bonusHp,
            bonusMaxShield = (profile.hpLevel * 8).toInt() + gear.bonusShield,
            bonusCritRate = profile.critLevel * 0.025f + gear.critRatePct / 100f,
            bonusCritDamage = gear.critDmgPct / 100f,
            fireRateMult = 1f + gear.fireRatePct / 100f,
            moveSpeedMult = 1f + profile.critLevel * 0.02f + gear.moveSpeedPct / 100f,
            energyRegenMult = 1f + profile.energyLevel * 0.12f + gear.energyRegenPct / 100f,
            skillCdrMult = (1f - profile.energyLevel * 0.025f - gear.skillCdrPct / 100f).coerceAtLeast(0.45f),
            shardBonusMult = 1f + profile.greedLevel * 0.15f + gear.shardBonusPct / 100f,
            luckBonus = profile.greedLevel * 0.04f + gear.luckPct / 100f,
            gearVampOnKill = gear.vampOnKill,
            maxBagSlots = controlSettings.value.maxBagSlots
        )
    }

    private fun updateEquipmentStorage(transform: (EquipmentStorageState) -> EquipmentStorageState) {
        if (settingsStore != null) {
            settingsStore.updateEquipmentState(transform)
        } else {
            _fallbackEquipment.value = transform(_fallbackEquipment.value)
        }
    }

    fun recordDroppedEquipment(item: EquipmentItem) {
        if (settingsStore != null) {
            settingsStore.addDroppedEquipment(item)
        } else {
            updateEquipmentStorage { cur ->
                cur.copy(stash = (listOf(item) + cur.stash).take(EquipmentCatalog.MAX_STASH_SIZE))
            }
        }
    }

    fun equipItem(uid: String) {
        val item = equipmentState.value.stash.firstOrNull { it.uid == uid } ?: return
        updateEquipmentStorage { cur ->
            cur.copy(equippedBySlot = cur.equippedBySlot + (item.slot to item.uid))
        }
        _statusToast.value = "已装备「${item.displayName}」"
    }

    fun unequipSlot(slot: EquipSlot) {
        updateEquipmentStorage { cur ->
            cur.copy(equippedBySlot = cur.equippedBySlot - slot)
        }
        _statusToast.value = "已卸下${slot.label}"
    }

    fun enhanceEquipment(uid: String) {
        val item = equipmentState.value.stash.firstOrNull { it.uid == uid } ?: return
        if (item.enhanceLevel >= EquipmentItem.MAX_ENHANCE_LEVEL) {
            _statusToast.value = "「${item.displayName}」已强化至满级 +10"
            return
        }
        val profile = currentProfileOrDefault()
        val cost = item.enhanceCost()
        if (profile.soulShards < cost) {
            _statusToast.value = "魂晶不足（强化需要 $cost 魂晶）"
            return
        }
        val upgraded = item.copy(enhanceLevel = item.enhanceLevel + 1)
        launchEconomyOp {
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to (profile.soulShards - cost)))
                .onSuccess {
                    updateEquipmentStorage { cur ->
                        cur.copy(stash = cur.stash.map { if (it.uid == uid) upgraded else it })
                    }
                    emitCelebration(
                        kind = CelebrationKind.UPGRADE,
                        title = "✦ 装备强化 +${upgraded.enhanceLevel}！",
                        subtitle = "${upgraded.name}  ${upgraded.primaryDisplayText()}",
                        accentColor = upgraded.rarity.color
                    )
                    _statusToast.value = "强化成功！「${upgraded.displayName}」主属性提升"
                }
                .onFailure { _statusToast.value = "强化失败：${it.localizedMessage}" }
        }
    }

    fun toggleLockAffix(uid: String, affixIndex: Int) {
        updateEquipmentStorage { cur ->
            cur.copy(
                stash = cur.stash.map { item ->
                    if (item.uid != uid || affixIndex !in item.affixes.indices) item
                    else item.copy(lockedAffixIndex = if (item.lockedAffixIndex == affixIndex) -1 else affixIndex)
                }
            )
        }
    }

    fun rerollEquipmentAffixes(uid: String) {
        val item = equipmentState.value.stash.firstOrNull { it.uid == uid } ?: return
        val profile = currentProfileOrDefault()
        val cost = item.rerollCost()
        if (profile.soulShards < cost) {
            _statusToast.value = "魂晶不足（洗炼词条需要 $cost 魂晶）"
            return
        }
        val rerolled = EquipmentCatalog.rerollAffixes(item)
        val hasGodRoll = rerolled.affixes.any { it.tier >= 4 }
        launchEconomyOp {
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to (profile.soulShards - cost)))
                .onSuccess {
                    updateEquipmentStorage { cur ->
                        cur.copy(stash = cur.stash.map { if (it.uid == uid) rerolled else it })
                    }
                    emitCelebration(
                        kind = if (hasGodRoll) CelebrationKind.REROLL_GODROLL else CelebrationKind.REROLL,
                        title = if (hasGodRoll) "★ 极品 T4 词条降临！" else "✦ 词条洗炼完成",
                        subtitle = rerolled.affixes.joinToString("  ") { it.displayText() },
                        accentColor = if (hasGodRoll) AmberGold else CyberCyan
                    )
                    _statusToast.value = if (hasGodRoll) {
                        "★ 词条洗炼完成！出现金色 T4 极品词条！"
                    } else {
                        "词条重铸完成！（可锁定 1 条心仪词条继续洗炼）"
                    }
                }
                .onFailure { _statusToast.value = "洗炼失败：${it.localizedMessage}" }
        }
    }

    fun dismantleEquipment(uid: String) {
        val item = equipmentState.value.stash.firstOrNull { it.uid == uid } ?: return
        val profile = currentProfileOrDefault()
        val refund = item.rarity.dismantleShards + item.enhanceLevel * 20L
        launchEconomyOp {
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to (profile.soulShards + refund)))
                .onSuccess {
                    updateEquipmentStorage { cur ->
                        val nextEquipped = cur.equippedBySlot.filterValues { it != uid }
                        cur.copy(
                            stash = cur.stash.filterNot { it.uid == uid },
                            equippedBySlot = nextEquipped
                        )
                    }
                    _statusToast.value = "已分解「${item.displayName}」，返还 +$refund 魂晶"
                }
                .onFailure { _statusToast.value = "分解失败：${it.localizedMessage}" }
        }
    }

    fun buyMysteryGearBox(onObtained: ((EquipmentItem) -> Unit)? = null) {
        val cur = equipmentState.value
        if (cur.stash.size >= EquipmentCatalog.MAX_STASH_SIZE) {
            _statusToast.value = "装备仓库已满 (${EquipmentCatalog.MAX_STASH_SIZE}件)，请先分解多余装备"
            return
        }
        val profile = currentProfileOrDefault()
        val cost = EquipmentCatalog.MYSTERY_BOX_PRICE
        if (profile.soulShards < cost) {
            _statusToast.value = "魂晶不足（深渊秘匣需要 $cost 魂晶）"
            return
        }
        val rolled = EquipmentCatalog.rollMysteryBox()
        launchEconomyOp {
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to (profile.soulShards - cost)))
                .onSuccess {
                    updateEquipmentStorage { st ->
                        st.copy(stash = listOf(rolled) + st.stash)
                    }
                    onObtained?.invoke(rolled)
                    emitCelebration(
                        kind = if (rolled.rarity == EquipRarity.MYTHIC) CelebrationKind.FORGE_MYTHIC else CelebrationKind.UNLOCK_OR_BUY,
                        title = "开启深渊秘匣：${rolled.rarity.label}",
                        subtitle = "${rolled.name}  ${rolled.primaryDisplayText()}",
                        accentColor = rolled.rarity.color
                    )
                    _statusToast.value = "★ 开启深渊秘匣获得 [${rolled.rarity.label}] ${rolled.name}！"
                }
                .onFailure { _statusToast.value = "购买失败：${it.localizedMessage}" }
        }
    }

    fun buyShopEquipment(offerId: String, onObtained: ((EquipmentItem) -> Unit)? = null) {
        val cur = equipmentState.value
        if (cur.stash.size >= EquipmentCatalog.MAX_STASH_SIZE) {
            _statusToast.value = "装备仓库已满，请先分解多余装备"
            return
        }
        val offer = cur.shopOffers.firstOrNull { it.offerId == offerId && !it.sold } ?: return
        val profile = currentProfileOrDefault()
        if (profile.soulShards < offer.priceShards) {
            _statusToast.value = "魂晶不足（需要 ${offer.priceShards} 魂晶）"
            return
        }
        launchEconomyOp {
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to (profile.soulShards - offer.priceShards)))
                .onSuccess {
                    updateEquipmentStorage { st ->
                        st.copy(
                            stash = listOf(offer.item) + st.stash,
                            shopOffers = st.shopOffers.map { if (it.offerId == offerId) it.copy(sold = true) else it }
                        )
                    }
                    onObtained?.invoke(offer.item)
                    emitCelebration(
                        kind = if (offer.item.rarity == EquipRarity.MYTHIC) CelebrationKind.FORGE_MYTHIC else CelebrationKind.UNLOCK_OR_BUY,
                        title = "★ 购入${offer.item.rarity.label}装备！",
                        subtitle = "${offer.item.name}  ${offer.item.primaryDisplayText()}",
                        accentColor = offer.item.rarity.color
                    )
                    _statusToast.value = "已购入 [${offer.item.rarity.label}] ${offer.item.name}！"
                }
                .onFailure { _statusToast.value = "购买失败：${it.localizedMessage}" }
        }
    }

    fun refreshBlackMarket() {
        val profile = currentProfileOrDefault()
        val cost = EquipmentCatalog.SHOP_REFRESH_PRICE
        if (profile.soulShards < cost) {
            _statusToast.value = "魂晶不足（刷新黑市需要 $cost 魂晶）"
            return
        }
        val nextStock = EquipmentCatalog.generateBlackMarketStock()
        launchEconomyOp {
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to (profile.soulShards - cost)))
                .onSuccess {
                    updateEquipmentStorage { st -> st.copy(shopOffers = nextStock) }
                    _statusToast.value = "黑市秘宝已刷新！"
                }
                .onFailure { _statusToast.value = "刷新失败：${it.localizedMessage}" }
        }
    }

    fun clearToast() {
        _statusToast.value = null
    }

    fun updateControlSettings(transform: (PlayerControlSettings) -> PlayerControlSettings) {
        if (settingsStore != null) {
            settingsStore.updateSettings(transform)
        } else {
            _fallbackSettings.value = transform(_fallbackSettings.value)
        }
    }

    fun resetKeybinds() {
        if (settingsStore != null) {
            settingsStore.resetKeybinds()
        } else {
            _fallbackSettings.value = _fallbackSettings.value.copy(
                controlScale = 1.0f,
                leftHandedMode = false,
                moveStickOffsetX = 0f,
                moveStickOffsetY = 0f,
                aimStickOffsetX = 0f,
                aimStickOffsetY = 0f,
                skillBtnOffsetX = 0f,
                skillBtnOffsetY = 0f,
                skill2BtnOffsetX = 0f,
                skill2BtnOffsetY = 0f,
                dashBtnOffsetX = 0f,
                dashBtnOffsetY = 0f,
                swapBtnOffsetX = 0f,
                swapBtnOffsetY = 0f,
                bagBtnOffsetX = 0f,
                bagBtnOffsetY = 0f
            )
        }
        _statusToast.value = "按键布局已恢复默认"
    }

    fun addCustomBossBgmTracks(tracks: List<Pair<String, String>>) {
        if (tracks.isEmpty()) return
        updateControlSettings { cur ->
            val existing = cur.customBossBgmUris.zip(cur.customBossBgmNames).toMutableList()
            val seen = existing.map { it.first }.toMutableSet()
            for ((uri, name) in tracks) {
                if (uri.isNotBlank() && seen.add(uri)) {
                    existing.add(uri to name.ifBlank { "自定义Boss音乐" })
                }
            }
            val capped = existing.take(12)
            cur.copy(
                customBossBgmUris = capped.map { it.first },
                customBossBgmNames = capped.map { it.second }
            )
        }
        _statusToast.value = "已导入 ${tracks.size} 首 Boss 战音乐，将在 Boss 战随机播放！"
    }

    fun removeCustomBossBgmTrack(uri: String) {
        updateControlSettings { cur ->
            val filtered = cur.customBossBgmUris.zip(cur.customBossBgmNames).filterNot { it.first == uri }
            cur.copy(
                customBossBgmUris = filtered.map { it.first },
                customBossBgmNames = filtered.map { it.second }
            )
        }
        _statusToast.value = "已移除该 Boss 音乐"
    }

    fun saveMidRun(state: SavedRunState) {
        if (settingsStore != null) {
            settingsStore.saveRun(state)
        } else {
            _fallbackSavedRun.value = state
        }
    }

    fun clearSavedRun() {
        if (settingsStore != null) {
            settingsStore.clearSavedRun()
        } else {
            _fallbackSavedRun.value = null
        }
    }

    fun backpackUpgradeCost(bagLevel: Int): Long = computeBackpackUpgradeCost(bagLevel)

    fun upgradeBackpack() {
        val current = controlSettings.value
        if (current.bagLevel >= PlayerControlSettings.MAX_BAG_LEVEL) {
            _statusToast.value = "次元行囊已扩充至最大容量 (${current.maxBagSlots}格)"
            return
        }
        val profile = currentProfileOrDefault()
        val cost = backpackUpgradeCost(current.bagLevel)
        if (profile.soulShards < cost) {
            _statusToast.value = "魂晶不足（扩充背包需要 $cost 魂晶）"
            return
        }
        val nextLevel = current.bagLevel + 1
        val nextSlots = PlayerControlSettings.BASE_BAG_SLOTS + nextLevel
        launchEconomyOp {
            repository.updateProfileFields(
                currentUserId,
                mapOf("soulShards" to (profile.soulShards - cost))
            ).onSuccess {
                updateControlSettings { it.copy(bagLevel = nextLevel) }
                emitCelebration(
                    kind = CelebrationKind.UPGRADE,
                    title = "✦ 次元行囊扩充！",
                    subtitle = "局内武器容量提升至 $nextSlots 格",
                    accentColor = EmeraldVital
                )
                _statusToast.value = "次元行囊扩充成功！当前上限 $nextSlots 格"
            }.onFailure {
                _statusToast.value = "背包扩充失败：${it.localizedMessage}"
            }
        }
    }

    fun talentCost(currentLevel: Long): Long = computeTalentCost(currentLevel)

    fun upgradeTalent(kind: TalentKind) {
        val profile = currentProfileOrDefault()
        val level = when (kind) {
            TalentKind.ATK -> profile.atkLevel
            TalentKind.HP -> profile.hpLevel
            TalentKind.CRIT -> profile.critLevel
            TalentKind.ENERGY -> profile.energyLevel
            TalentKind.GREED -> profile.greedLevel
        }
        if (level >= kind.maxLevel) {
            _statusToast.value = "${kind.title}已达最高等级"
            return
        }
        val cost = talentCost(level)
        if (profile.soulShards < cost) {
            _statusToast.value = "魂晶不足（需要 $cost 魂晶）"
            return
        }
        val nextLevel = level + 1
        val remainingShards = profile.soulShards - cost
        val maxTalent = maxOf(
            if (kind == TalentKind.ATK) nextLevel else profile.atkLevel,
            if (kind == TalentKind.HP) nextLevel else profile.hpLevel,
            if (kind == TalentKind.CRIT) nextLevel else profile.critLevel,
            if (kind == TalentKind.ENERGY) nextLevel else profile.energyLevel,
            if (kind == TalentKind.GREED) nextLevel else profile.greedLevel
        )
        val (newAch, bonusShards) = evaluateAchievements(
            profile = profile.copy(soulShards = remainingShards),
            maxTalentOverride = maxTalent
        )
        launchEconomyOp {
            val updates = mutableMapOf<String, Any>(
                kind.fieldKey to nextLevel,
                "soulShards" to (remainingShards + bonusShards)
            )
            if (newAch != profile.unlockedAchievementIds) {
                updates["unlockedAchievementIds"] = newAch
            }
            repository.updateProfileFields(currentUserId, updates)
                .onSuccess {
                    emitCelebration(
                        kind = CelebrationKind.UPGRADE,
                        title = "✦ 天赋进阶 Lv.$nextLevel！",
                        subtitle = "${kind.title}  ${kind.desc}",
                        accentColor = AmberGold
                    )
                    _statusToast.value = "${kind.title} 升级至 Lv.$nextLevel" +
                        if (bonusShards > 0) "（达成成就 +$bonusShards 魂晶）" else ""
                }
                .onFailure { _statusToast.value = "升级失败：${it.localizedMessage}" }
        }
    }

    fun selectOrUnlockHero(heroId: String) {
        val profile = currentProfileOrDefault()
        val hero = HeroCatalog.heroById(heroId)
        val defaultSkin = HeroCatalog.defaultSkinForHero(heroId)

        if (heroId in profile.unlockedHeroIds) {
            val skinToUse = if (HeroCatalog.skinById(profile.selectedSkinId).heroId == heroId) {
                profile.selectedSkinId
            } else defaultSkin.id
            viewModelScope.launch {
                repository.updateProfileFields(
                    currentUserId,
                    mapOf("selectedHeroId" to heroId, "selectedSkinId" to skinToUse)
                )
            }
            return
        }

        if (profile.soulShards < hero.unlockCostShards) {
            _statusToast.value = "解锁 ${hero.name} 需要 ${hero.unlockCostShards} 魂晶"
            return
        }

        val updatedHeroes = (profile.unlockedHeroIds + heroId).distinct()
        val updatedSkins = (profile.unlockedSkinIds + defaultSkin.id).distinct()
        launchEconomyOp {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to (profile.soulShards - hero.unlockCostShards),
                    "unlockedHeroIds" to updatedHeroes,
                    "unlockedSkinIds" to updatedSkins,
                    "selectedHeroId" to heroId,
                    "selectedSkinId" to defaultSkin.id
                )
            ).onSuccess {
                emitCelebration(
                    kind = CelebrationKind.UNLOCK_OR_BUY,
                    title = "★ 新角色加入小队！",
                    subtitle = "${hero.name}  ${hero.title}",
                    accentColor = hero.accentColor
                )
                _statusToast.value = "「${hero.name}」加入小队！"
            }.onFailure {
                _statusToast.value = "解锁失败：${it.localizedMessage}"
            }
        }
    }

    fun selectOrUnlockSkin(skinId: String) {
        val profile = currentProfileOrDefault()
        val skin = HeroCatalog.skinById(skinId)
        if (skin.heroId !in profile.unlockedHeroIds) {
            _statusToast.value = "请先解锁角色 ${HeroCatalog.heroById(skin.heroId).name}"
            return
        }
        if (skinId in profile.unlockedSkinIds) {
            viewModelScope.launch {
                repository.updateProfileFields(
                    currentUserId,
                    mapOf("selectedHeroId" to skin.heroId, "selectedSkinId" to skinId)
                )
            }
            return
        }
        if (profile.soulShards < skin.costShards) {
            _statusToast.value = "解锁皮肤需要 ${skin.costShards} 魂晶"
            return
        }
        val updatedSkins = (profile.unlockedSkinIds + skinId).distinct()
        val remShards = profile.soulShards - skin.costShards
        val (achIds, bonus) = evaluateAchievements(profile.copy(unlockedSkinIds = updatedSkins))
        launchEconomyOp {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to (remShards + bonus),
                    "unlockedSkinIds" to updatedSkins,
                    "selectedHeroId" to skin.heroId,
                    "selectedSkinId" to skinId,
                    "unlockedAchievementIds" to achIds
                )
            ).onSuccess {
                emitCelebration(
                    kind = CelebrationKind.UNLOCK_OR_BUY,
                    title = "★ 新装扮解锁！",
                    subtitle = "${skin.name}  ${skin.subtitle}",
                    accentColor = skin.accentColor
                )
                _statusToast.value = "已换上「${skin.name}」"
            }
        }
    }

    fun selectOrUnlockPet(petId: String) {
        val profile = currentProfileOrDefault()
        val pet = HeroCatalog.petById(petId)
        if (petId in profile.unlockedPetIds) {
            viewModelScope.launch {
                repository.updateProfileFields(currentUserId, mapOf("selectedPetId" to petId))
            }
            return
        }
        if (profile.soulShards < pet.unlockCostShards) {
            _statusToast.value = "契约宠物需要 ${pet.unlockCostShards} 魂晶"
            return
        }
        launchEconomyOp {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to (profile.soulShards - pet.unlockCostShards),
                    "unlockedPetIds" to (profile.unlockedPetIds + petId).distinct(),
                    "selectedPetId" to petId
                )
            ).onSuccess {
                emitCelebration(
                    kind = CelebrationKind.UNLOCK_OR_BUY,
                    title = "★ 伙伴契约缔结！",
                    subtitle = "${pet.name}  ${pet.passiveBonus}",
                    accentColor = pet.accentColor
                )
                _statusToast.value = "已契约伙伴：${pet.name}！"
            }
        }
    }

    fun upgradePet(petId: String) {
        val profile = currentProfileOrDefault()
        val pet = HeroCatalog.petById(petId)
        if (petId !in profile.unlockedPetIds) {
            _statusToast.value = "请先契约解锁 ${pet.name}"
            return
        }
        val curLv = petProgressState.value.levelOf(petId)
        if (curLv >= PetProgressState.MAX_PET_LEVEL) {
            _statusToast.value = "${pet.name} 已培养至满级 Lv.${PetProgressState.MAX_PET_LEVEL}"
            return
        }
        val cost = HeroCatalog.petUpgradeCost(curLv)
        if (profile.soulShards < cost) {
            _statusToast.value = "魂晶不足（培养 ${pet.name} 至 Lv.${curLv + 1} 需要 $cost 魂晶）"
            return
        }
        val nextLv = curLv + 1
        launchEconomyOp {
            repository.updateProfileFields(
                currentUserId,
                mapOf("soulShards" to (profile.soulShards - cost))
            ).onSuccess {
                updatePetProgress { st ->
                    st.copy(petLevels = st.petLevels + (petId to nextLv))
                }
                emitCelebration(
                    kind = CelebrationKind.UPGRADE,
                    title = "✦ ${pet.name} 进阶 Lv.$nextLv！",
                    subtitle = "${HeroCatalog.petPassiveSummary(pet, nextLv)}  伤害 ${HeroCatalog.petScaledDamage(pet, nextLv)}",
                    accentColor = pet.accentColor
                )
                _statusToast.value = "${pet.name} 培养至 Lv.$nextLv！"
            }.onFailure {
                _statusToast.value = "培养失败：${it.localizedMessage}"
            }
        }
    }

    fun selectOrUnlockPetSkin(petSkinId: String) {
        val profile = currentProfileOrDefault()
        val skin = HeroCatalog.petSkinById(petSkinId)
        val pet = HeroCatalog.petById(skin.petId)
        if (skin.petId !in profile.unlockedPetIds) {
            _statusToast.value = "请先契约解锁伙伴 ${pet.name}"
            return
        }
        val progress = petProgressState.value
        if (progress.isSkinUnlocked(skin)) {
            updatePetProgress { st ->
                st.copy(equippedPetSkinByPet = st.equippedPetSkinByPet + (skin.petId to skin.id))
            }
            _statusToast.value = "${pet.name} 已换上「${skin.displayName}」"
            return
        }
        if (profile.soulShards < skin.costShards) {
            _statusToast.value = "魂晶不足（解锁「${skin.displayName}」需要 ${skin.costShards} 魂晶）"
            return
        }
        launchEconomyOp {
            repository.updateProfileFields(
                currentUserId,
                mapOf("soulShards" to (profile.soulShards - skin.costShards))
            ).onSuccess {
                updatePetProgress { st ->
                    st.copy(
                        unlockedPetSkinIds = st.unlockedPetSkinIds + skin.id,
                        equippedPetSkinByPet = st.equippedPetSkinByPet + (skin.petId to skin.id)
                    )
                }
                emitCelebration(
                    kind = CelebrationKind.UNLOCK_OR_BUY,
                    title = "★ 伙伴新皮肤解锁！",
                    subtitle = "${skin.displayName}  ${skin.subtitle}",
                    accentColor = skin.accentColor
                )
                _statusToast.value = "${pet.name} 已换上「${skin.displayName}」！"
            }.onFailure {
                _statusToast.value = "解锁失败：${it.localizedMessage}"
            }
        }
    }

    fun updateTargetFps(fps: Int) {
        val safeFps = fps.coerceIn(60, 240).toLong()
        viewModelScope.launch {
            repository.updateProfileFields(currentUserId, mapOf("targetFps" to safeFps))
                .onSuccess { _statusToast.value = "目标帧率已设为 ${safeFps}Hz" }
        }
    }

    fun updateDisplayName(newName: String) {
        val trimmed = newName.trim().take(30)
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.updateProfileFields(currentUserId, mapOf("displayName" to trimmed))
                .onSuccess { _statusToast.value = "昵称已改为「$trimmed」" }
        }
    }

    fun recordRunCompleted(summary: RunSummary) {
        val profile = currentProfileOrDefault()
        val newBestFloor = maxOf(profile.bestEndlessFloor, summary.floorReached.toLong())
        val newBestScore = maxOf(profile.bestScore, summary.score)
        val newTotalKills = profile.totalKills + summary.kills
        val newTotalRuns = profile.totalRuns + 1L
        val newTotalSynth = profile.totalSyntheses + summary.synthesesPerformed.toLong()
        val updatedPreview = profile.copy(
            bestEndlessFloor = newBestFloor,
            bestScore = newBestScore,
            totalKills = newTotalKills,
            totalRuns = newTotalRuns,
            totalSyntheses = newTotalSynth
        )
        val (newAch, achShards) = evaluateAchievements(updatedPreview)
        val totalShards = profile.soulShards + summary.shardsEarned + achShards

        viewModelScope.launch {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to totalShards,
                    "bestEndlessFloor" to newBestFloor,
                    "bestScore" to newBestScore,
                    "totalKills" to newTotalKills,
                    "totalRuns" to newTotalRuns,
                    "totalSyntheses" to newTotalSynth,
                    "unlockedAchievementIds" to newAch
                )
            )
            repository.submitLeaderboardRecord(
                playerName = profile.displayName,
                heroId = summary.heroId,
                skinId = summary.skinId,
                mode = summary.mode.cloudValue,
                endlessFloor = summary.floorReached.toLong(),
                score = summary.score,
                kills = summary.kills
            )
            if (achShards > 0L) {
                _statusToast.value = "解锁新成就！额外奖励 +$achShards 魂晶"
            }
        }
    }

    fun claimAchievementReward(achId: String) {
        val ach = EventAndAchievementCatalog.achievements.firstOrNull { it.id == achId } ?: return
        val profile = currentProfileOrDefault()
        if (achId !in profile.unlockedAchievementIds && !isAchievementConditionMet(profile, ach)) {
            _statusToast.value = "该成就尚未达成"
            return
        }
        if (achId in claimedAchievementIds.value) {
            _statusToast.value = "该成就奖励已领取"
            return
        }
        val nextUnlocked = (profile.unlockedAchievementIds + achId).distinct()
        val reward = ach.rewardShards
        launchEconomyOp {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to (profile.soulShards + reward),
                    "unlockedAchievementIds" to nextUnlocked
                )
            ).onSuccess {
                markAchievementsClaimedLocal(listOf(achId))
                emitCelebration(
                    kind = CelebrationKind.UPGRADE,
                    title = "成就达成：${ach.title}",
                    subtitle = "获得 +$reward 魂晶   称号「${ach.rewardTitle}」",
                    accentColor = AmberGold
                )
                _statusToast.value = "领取成就「${ach.title}」奖励 +$reward 魂晶！"
            }.onFailure {
                _statusToast.value = "领取失败：${it.localizedMessage}"
            }
        }
    }

    fun claimAllAchievementRewards() {
        val profile = currentProfileOrDefault()
        val claimed = claimedAchievementIds.value
        val claimable = EventAndAchievementCatalog.achievements.filter { ach ->
            ach.id !in claimed && (ach.id in profile.unlockedAchievementIds || isAchievementConditionMet(profile, ach))
        }
        if (claimable.isEmpty()) {
            _statusToast.value = "暂无可领取的成就奖励"
            return
        }
        val totalReward = claimable.sumOf { it.rewardShards }
        val ids = claimable.map { it.id }
        val nextUnlocked = (profile.unlockedAchievementIds + ids).distinct()
        launchEconomyOp {
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to (profile.soulShards + totalReward),
                    "unlockedAchievementIds" to nextUnlocked
                )
            ).onSuccess {
                markAchievementsClaimedLocal(ids)
                emitCelebration(
                    kind = CelebrationKind.FORGE_MYTHIC,
                    title = "★ 一键领取 ${claimable.size} 项成就奖励！",
                    subtitle = "总计入账 +$totalReward 魂晶",
                    accentColor = AmberGold
                )
                _statusToast.value = "已领取 ${claimable.size} 项成就奖励，共 +$totalReward 魂晶！"
            }.onFailure {
                _statusToast.value = "领取失败：${it.localizedMessage}"
            }
        }
    }

    fun isAchievementConditionMet(profile: UserProfile, ach: com.example.game.catalog.AchievementSpec): Boolean {
        val maxTalent = maxOf(
            profile.atkLevel, profile.hpLevel, profile.critLevel, profile.energyLevel, profile.greedLevel
        )
        return ach.checkUnlocked(
            profile.bestEndlessFloor,
            profile.bestScore,
            profile.totalKills,
            profile.totalRuns,
            profile.totalSyntheses,
            profile.unlockedSkinIds.size,
            playedCoopInSession,
            maxTalent,
            profile.unlockedHeroIds.size,
            profile.unlockedPetIds.size,
            equipmentState.value.stash.size,
            controlSettings.value.bagLevel
        )
    }

    private fun markAchievementsClaimedLocal(ids: Collection<String>) {
        if (settingsStore != null) {
            settingsStore.markAchievementsClaimed(ids)
        } else {
            _fallbackClaimedAch.value = _fallbackClaimedAch.value + ids
        }
    }

    private fun evaluateAchievements(
        profile: UserProfile,
        maxTalentOverride: Long? = null
    ): Pair<List<String>, Long> {
        val maxTalent = maxTalentOverride ?: maxOf(
            profile.atkLevel, profile.hpLevel, profile.critLevel, profile.energyLevel, profile.greedLevel
        )
        val owned = profile.unlockedAchievementIds.toMutableList()
        var newlyUnlockedCount = 0
        for (ach in EventAndAchievementCatalog.achievements) {
            if (ach.id in owned) continue
            val unlocked = ach.checkUnlocked(
                profile.bestEndlessFloor,
                profile.bestScore,
                profile.totalKills,
                profile.totalRuns,
                profile.totalSyntheses,
                profile.unlockedSkinIds.size,
                playedCoopInSession,
                maxTalent,
                profile.unlockedHeroIds.size,
                profile.unlockedPetIds.size,
                equipmentState.value.stash.size,
                controlSettings.value.bagLevel
            )
            if (unlocked) {
                owned.add(ach.id)
                newlyUnlockedCount++
            }
        }
        if (newlyUnlockedCount > 0) {
            _statusToast.value = "★ 解锁 $newlyUnlockedCount 项新成就！前往【成就】页面领取魂晶奖励"
        }
        return owned to 0L
    }

    // --- ONLINE CO-OP ---
    fun createOnlineRoom(mode: GameMode) {
        val profile = currentProfileOrDefault()
        playedCoopInSession = true
        viewModelScope.launch {
            repository.createCoopRoom(profile.displayName, mode.cloudValue)
                .onSuccess { room ->
                    attachToOnlineRoom(room.id)
                    _statusToast.value = "在线房间已创建，房间码 ${room.roomCode}"
                }
                .onFailure { _statusToast.value = "创建房间失败：${it.localizedMessage}" }
        }
    }

    fun joinOnlineRoom(room: CoopRoom) {
        playedCoopInSession = true
        viewModelScope.launch {
            repository.joinCoopRoom(room)
                .onSuccess {
                    attachToOnlineRoom(room.id)
                    _statusToast.value = "已加入 ${room.hostName} 的房间"
                }
                .onFailure { _statusToast.value = "加入房间失败：${it.localizedMessage}" }
        }
    }

    fun startOnlineRoomMatch() {
        val room = _activeRoom.value ?: return
        if (room.hostUid != currentUserId) return
        viewModelScope.launch {
            repository.updateRoomState(room.id, "PLAYING", room.floor, room.seed)
                .onFailure { _statusToast.value = "启动联机失败：${it.localizedMessage}" }
        }
    }

    fun leaveOnlineRoom() {
        val room = _activeRoom.value
        detachOnlineRoomListeners()
        if (room != null) {
            viewModelScope.launch {
                repository.leaveCoopRoom(room)
            }
        }
    }

    private fun attachToOnlineRoom(roomId: String) {
        detachOnlineRoomListeners()
        _activeRoomId.value = roomId
        wroteCoopPlayerDocOnce = false
        activeRoomJob = viewModelScope.launch {
            repository.observeRoom(roomId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.w(TAG, "Active room error", fe ?: error)
                }
                .collect { room ->
                    _activeRoom.value = room
                    if (room == null) {
                        clearTeammateJobs()
                    } else {
                        syncTeammateListeners(room.id, room.memberUids)
                    }
                }
        }
    }

    private fun syncTeammateListeners(roomId: String, members: List<String>) {
        val others = members.filter { it != currentUserId }.toSet()
        val toRemove = teammateJobs.keys - others
        for (uid in toRemove) {
            teammateJobs.remove(uid)?.cancel()
            _onlineTeammates.value = _onlineTeammates.value - uid
        }
        for (uid in others) {
            if (uid !in teammateJobs) {
                teammateJobs[uid] = viewModelScope.launch {
                    repository.observeTeammateState(roomId, uid)
                        .catch { error ->
                            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                            if (fe == null && error is CancellationException) throw error
                        }
                        .collect { st ->
                            if (st != null) {
                                _onlineTeammates.value = _onlineTeammates.value + (uid to st)
                            }
                        }
                }
            }
        }
    }

    private fun detachOnlineRoomListeners() {
        activeRoomJob?.cancel()
        activeRoomJob = null
        clearTeammateJobs()
        _activeRoomId.value = null
        _activeRoom.value = null
        wroteCoopPlayerDocOnce = false
    }

    private fun clearTeammateJobs() {
        teammateJobs.values.forEach { it.cancel() }
        teammateJobs.clear()
        _onlineTeammates.value = emptyMap()
    }

    fun syncLiveCombatTelemetry(
        x: Float,
        y: Float,
        aimAngle: Float,
        hp: Int,
        maxHp: Int,
        weaponName: String,
        firing: Boolean,
        skillActive: Boolean,
        kills: Int
    ) {
        val profile = currentProfileOrDefault()
        // LAN sync (low latency TCP)
        if (lanManager.isLanActive.value) {
            lanManager.sendLocalState(
                RemotePeerPacket(
                    peerId = currentUserId,
                    playerName = profile.displayName,
                    heroId = profile.selectedHeroId,
                    skinId = profile.selectedSkinId,
                    x = x,
                    y = y,
                    aimAngle = aimAngle,
                    hp = hp,
                    maxHp = maxHp,
                    weaponName = weaponName,
                    firing = firing,
                    skillActive = skillActive,
                    kills = kills,
                    alive = hp > 0
                )
            )
        }
        // Online Firestore sync
        val roomId = _activeRoomId.value ?: return
        val firstWrite = !wroteCoopPlayerDocOnce
        wroteCoopPlayerDocOnce = true
        viewModelScope.launch {
            repository.upsertPlayerState(
                roomId = roomId,
                state = CoopPlayerState(
                    userId = currentUserId,
                    playerName = profile.displayName,
                    heroId = profile.selectedHeroId,
                    skinId = profile.selectedSkinId,
                    x = x.toDouble(),
                    y = y.toDouble(),
                    aimAngle = aimAngle.toDouble(),
                    hp = hp.toLong(),
                    maxHp = maxHp.toLong(),
                    weaponName = weaponName,
                    firing = firing,
                    skillActive = skillActive,
                    kills = kills.toLong(),
                    alive = hp > 0
                ),
                isFirstWrite = firstWrite
            )
        }
    }

    // --- LAN CO-OP ---
    fun currentLanSeed(): Long = lanManager.sessionSeed.value

    fun hostLanRoom(mode: GameMode) {
        val profile = currentProfileOrDefault()
        playedCoopInSession = true
        val seed = kotlin.random.Random.nextLong(1000L, 9_999_999L)
        lanManager.startHost(profile.displayName, "LAN${seed % 900 + 100}", mode.cloudValue, seed)
        _statusToast.value = "局域网房间已开启"
    }

    fun joinLanRoom(
        ip: String,
        knownSeed: Long? = null,
        knownMode: String? = null,
        onJoined: (seed: Long) -> Unit
    ) {
        playedCoopInSession = true
        lanManager.joinHost(
            hostIp = ip.trim(),
            initialSeed = knownSeed,
            initialMode = knownMode,
            onConnected = { resolvedSeed, _ ->
                _statusToast.value = "已连接局域网主机 $ip"
                onJoined(resolvedSeed)
            },
            onError = { msg -> _statusToast.value = msg }
        )
    }

    fun stopLanSession() {
        lanManager.stopSession()
    }

    override fun onCleared() {
        super.onCleared()
        detachOnlineRoomListeners()
        lanManager.shutdown()
    }

    companion object {
        private const val TAG = "MainVM"

        fun computeTalentCost(currentLevel: Long): Long {
            val lv = currentLevel.coerceAtLeast(0L).toDouble()
            val raw = 70.0 * (lv + 1.0).pow(1.45) * 1.135.pow(lv)
            return ((raw / 5.0).roundToLong() * 5L).coerceAtLeast(70L)
        }

        fun computeBackpackUpgradeCost(bagLevel: Int): Long {
            val lv = bagLevel.coerceAtLeast(0).toDouble()
            val raw = 180.0 * (lv + 1.0).pow(1.55) * 1.48.pow(lv)
            return ((raw / 10.0).roundToLong() * 10L).coerceAtLeast(180L)
        }
    }
}
