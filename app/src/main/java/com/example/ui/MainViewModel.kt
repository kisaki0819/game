package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CodexProgressState
import com.example.data.CoopPlayerState
import com.example.data.CoopRoom
import com.example.data.EquipmentStorageState
import com.example.data.GameStore
import com.example.data.HeroSkinPrefsState
import com.example.data.LanCoopManager
import com.example.data.LanRoomBeacon
import com.example.data.LeaderboardEntry
import com.example.data.LocalSettingsAndSaveStore
import com.example.data.PetProgressState
import com.example.data.PlayerControlSettings
import com.example.data.RemotePeerPacket
import com.example.data.SavedRunState
import com.example.data.SkillProgressState
import com.example.data.TalentProgressState
import com.example.data.UserProfile
import com.example.data.addDroppedEquipmentToStorage
import com.example.game.catalog.EquipRarity
import com.example.game.catalog.EquipSlot
import com.example.game.catalog.EquipmentCatalog
import com.example.game.catalog.EquipmentItem
import com.example.game.catalog.EventAndAchievementCatalog
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.SkillCatalog
import com.example.game.catalog.SkillSlotType
import com.example.game.catalog.TalentCatalog
import com.example.game.engine.GameDifficulty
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.pow
import kotlin.math.roundToLong

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TalentKind(val fieldKey: String, val title: String, val desc: String, val maxLevel: Int) {
    ATK("atkLevel", "利刃淬炼", "每级攻击力 +8%", 20),
    HP("hpLevel", "铁壁体魄", "每级血量上限 +15，护盾上限 +8", 20),
    CRIT("critLevel", "疾风直觉", "每级暴击率 +2.5%，移动速度 +2%", 20),
    ENERGY("energyLevel", "星能循环", "每级蓝量回复速度 +12%，技能冷却缩减 +2.5%", 20),
    GREED("greedLevel", "寻宝嗅觉", "每级魂晶收益 +15%，极品掉率提升", 20)
}

class MainViewModel(
    private val repository: GameStore,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val settingsStore: LocalSettingsAndSaveStore? = null,
    appContext: Context? = null
) : ViewModel() {

    val lanManager = LanCoopManager(appContext)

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

    private val _fallbackSkillProgress = MutableStateFlow(SkillProgressState())
    val skillProgressState: StateFlow<SkillProgressState> =
        settingsStore?.skillProgressState ?: _fallbackSkillProgress.asStateFlow()

    private val _fallbackHeroSkinPrefs = MutableStateFlow(HeroSkinPrefsState())
    val heroSkinPrefs: StateFlow<HeroSkinPrefsState> =
        settingsStore?.heroSkinPrefs ?: _fallbackHeroSkinPrefs.asStateFlow()

    private val _fallbackRedeemedCodes = MutableStateFlow<Set<String>>(emptySet())
    val redeemedCodes: StateFlow<Set<String>> =
        settingsStore?.redeemedCodes ?: _fallbackRedeemedCodes.asStateFlow()

    private val _fallbackTalentProgress = MutableStateFlow(TalentProgressState())
    val talentProgressState: StateFlow<TalentProgressState> =
        settingsStore?.talentProgressState ?: _fallbackTalentProgress.asStateFlow()

    private val _fallbackCodexProgress = MutableStateFlow(CodexProgressState())
    val codexProgressState: StateFlow<CodexProgressState> =
        settingsStore?.codexProgressState ?: _fallbackCodexProgress.asStateFlow()

    fun recordMonsterEncounter(kindName: String) {
        if (settingsStore != null) {
            settingsStore.recordMonsterEncounter(kindName)
        } else {
            val cur = _fallbackCodexProgress.value
            if (kindName !in cur.discoveredMonsters) {
                _fallbackCodexProgress.value = cur.copy(discoveredMonsters = cur.discoveredMonsters + kindName)
            }
        }
    }

    fun recordMonsterKill(kindName: String) {
        if (settingsStore != null) {
            settingsStore.recordMonsterKill(kindName)
        } else {
            val cur = _fallbackCodexProgress.value
            val n = (cur.monsterKillCounts[kindName] ?: 0) + 1
            _fallbackCodexProgress.value = cur.copy(
                discoveredMonsters = cur.discoveredMonsters + kindName,
                monsterKillCounts = cur.monsterKillCounts + (kindName to n)
            )
        }
    }

    fun recordWeaponDiscovery(weaponId: String) {
        if (settingsStore != null) {
            settingsStore.recordWeaponDiscovery(weaponId)
        } else {
            val cur = _fallbackCodexProgress.value
            if (weaponId !in cur.discoveredWeapons) {
                _fallbackCodexProgress.value = cur.copy(discoveredWeapons = cur.discoveredWeapons + weaponId)
            }
        }
    }

    private fun updateTalentProgress(transform: (TalentProgressState) -> TalentProgressState) {
        if (settingsStore != null) {
            settingsStore.updateTalentProgress(transform)
        } else {
            _fallbackTalentProgress.value = transform(_fallbackTalentProgress.value)
        }
    }

    fun upgradeStandardTalent(talentId: String) {
        val spec = TalentCatalog.standardTalents.firstOrNull { it.id == talentId } ?: return
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val curLv = (talentProgressState.value.standardLevels[talentId] ?: 0).coerceAtLeast(0)
            if (curLv >= spec.maxLevel) {
                _statusToast.value = "${spec.title}已达最高等级"
                return@launchEconomyOp
            }
            val cost = TalentCatalog.standardTalentCost(curLv)
            if (profile.soulShards < cost) {
                _statusToast.value = "魂晶不足（需要 $cost 魂晶）"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - cost).coerceAtLeast(0L)
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
                    val nextLv = curLv + 1
                    updateTalentProgress { cur ->
                        cur.copy(standardLevels = cur.standardLevels + (talentId to nextLv))
                    }
                    emitCelebration(
                        kind = CelebrationKind.UPGRADE,
                        title = "✦ 进阶天赋 Lv.$nextLv！",
                        subtitle = "${spec.title}  ${spec.desc}",
                        accentColor = spec.accentColor
                    )
                    _statusToast.value = "${spec.title} 升级至 Lv.$nextLv"
                }
                .onFailure { _statusToast.value = "升级失败：${it.localizedMessage}" }
        }
    }

    fun upgradeInfiniteTalent(talentId: String, times: Int = 1) {
        val spec = TalentCatalog.infiniteTalents.firstOrNull { it.id == talentId } ?: return
        val safeTimes = times.coerceIn(1, 20)
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val curLv = (talentProgressState.value.infiniteLevels[talentId] ?: 0).coerceAtLeast(0)
            var totalCost = 0L
            for (step in 0 until safeTimes) {
                totalCost += TalentCatalog.infiniteTalentCost(curLv + step)
            }
            if (profile.soulShards < totalCost) {
                _statusToast.value = "魂晶不足（连升 $safeTimes 级需要 $totalCost 魂晶）"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - totalCost).coerceAtLeast(0L)
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
                    val nextLv = curLv + safeTimes
                    updateTalentProgress { cur ->
                        cur.copy(infiniteLevels = cur.infiniteLevels + (talentId to nextLv))
                    }
                    emitCelebration(
                        kind = CelebrationKind.UPGRADE,
                        title = "✦ 基础成长 Lv.$nextLv！",
                        subtitle = "${spec.title} (+$safeTimes 级)",
                        accentColor = spec.accentColor
                    )
                    _statusToast.value = "${spec.title} 提升至 Lv.$nextLv"
                }
                .onFailure { _statusToast.value = "升级失败：${it.localizedMessage}" }
        }
    }

    fun upgradeTalentTreeNode(nodeId: String) {
        val node = TalentCatalog.treeNodeById(nodeId) ?: return
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val state = talentProgressState.value
            if (!TalentCatalog.isTreeNodeUnlocked(node, state)) {
                _statusToast.value = "前置天赋节点等级不足，无法点亮"
                return@launchEconomyOp
            }
            val curLv = (state.treeNodeLevels[nodeId] ?: 0).coerceAtLeast(0)
            if (curLv >= node.maxLevel) {
                _statusToast.value = "${node.title}已达最高等级"
                return@launchEconomyOp
            }
            val cost = TalentCatalog.treeNodeCost(node, curLv)
            if (profile.soulShards < cost) {
                _statusToast.value = "魂晶不足（需要 $cost 魂晶）"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - cost).coerceAtLeast(0L)
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
                    val nextLv = curLv + 1
                    updateTalentProgress { cur ->
                        cur.copy(treeNodeLevels = cur.treeNodeLevels + (nodeId to nextLv))
                    }
                    val unlockedSkId = node.unlocksSkillId
                    if (unlockedSkId != null && nextLv == 1) {
                        val sk = SkillCatalog.allSkills.firstOrNull { it.id == unlockedSkId }
                        if (sk != null) {
                            updateSkillProgress { cur ->
                                cur.copy(unlockedSkillIds = cur.unlockedSkillIds + unlockedSkId)
                            }
                            emitCelebration(
                                kind = CelebrationKind.FORGE_MYTHIC,
                                title = "★ 解锁天赋树专属技能！",
                                subtitle = "[${sk.rarity.label}] 《${sk.name}》",
                                accentColor = sk.accentColor
                            )
                            _statusToast.value = "点亮「${node.title}」，永久解锁技能《${sk.name}》！"
                            return@onSuccess
                        }
                    }
                    emitCelebration(
                        kind = CelebrationKind.UPGRADE,
                        title = "✦ 天赋树节点进阶 Lv.$nextLv！",
                        subtitle = node.title,
                        accentColor = node.branch.accentColor
                    )
                    _statusToast.value = "「${node.title}」升级至 Lv.$nextLv/${node.maxLevel}"
                }
                .onFailure { _statusToast.value = "点亮失败：${it.localizedMessage}" }
        }
    }

    fun redeemGiftCode(rawCode: String) {
        val normalized = normalizeGiftCode(rawCode)
        if (normalized.isEmpty()) {
            _statusToast.value = "请输入兑换码"
            return
        }
        val reward = lookupGiftCodeReward(rawCode)
        if (reward == null) {
            _statusToast.value = "兑换码无效，请检查后重试"
            return
        }
        if (normalized in redeemedCodes.value) {
            _statusToast.value = "该兑换码已领取过，请勿重复兑换"
            return
        }
        launchEconomyOp {
            val profile = latestProfileOrNull()
                ?: repository.ensureProfileExists(currentUserId, initialDisplayName).getOrNull()
                ?: run {
                    _statusToast.value = "存档尚未就绪，请稍后再试"
                    return@launchEconomyOp
                }
            if (normalized in redeemedCodes.value) {
                _statusToast.value = "该兑换码已领取过，请勿重复兑换"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards + reward).coerceAtMost(1_000_000_000L)
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
                    if (settingsStore != null) {
                        settingsStore.markCodeRedeemed(normalized)
                    } else {
                        _fallbackRedeemedCodes.value = _fallbackRedeemedCodes.value + normalized
                    }
                    emitCelebration(
                        kind = CelebrationKind.UNLOCK_OR_BUY,
                        title = "★ 兑换码领取成功！",
                        subtitle = "+99,999,999 魂晶已发放",
                        accentColor = AmberGold
                    )
                    _statusToast.value = "兑换成功！已发放 99,999,999 魂晶"
                }
                .onFailure {
                    _statusToast.value = "兑换失败：${it.localizedMessage}"
                }
        }
    }

    private fun updatePetProgress(transform: (PetProgressState) -> PetProgressState) {
        if (settingsStore != null) {
            settingsStore.updatePetProgress(transform)
        } else {
            _fallbackPetProgress.value = transform(_fallbackPetProgress.value)
        }
    }

    private fun updateHeroSkinPrefs(transform: (HeroSkinPrefsState) -> HeroSkinPrefsState) {
        if (settingsStore != null) {
            settingsStore.updateHeroSkinPrefs(transform)
        } else {
            _fallbackHeroSkinPrefs.value = transform(_fallbackHeroSkinPrefs.value)
        }
    }

    private fun updateSkillProgress(transform: (SkillProgressState) -> SkillProgressState) {
        if (settingsStore != null) {
            settingsStore.updateSkillProgress(transform)
        } else {
            _fallbackSkillProgress.value = transform(_fallbackSkillProgress.value)
        }
    }

    /** Permanently unlocks a discovered Skill Book. Returns true if newly unlocked, false if duplicate. */
    fun unlockSkillBook(skillId: String): Boolean {
        val spec = SkillCatalog.allSkills.firstOrNull { it.id == skillId } ?: return false
        if (!spec.isBookExclusive) return false
        val already = skillId in skillProgressState.value.unlockedSkillIds
        if (already) return false
        updateSkillProgress { cur -> cur.copy(unlockedSkillIds = cur.unlockedSkillIds + skillId) }
        emitCelebration(
            kind = CelebrationKind.UNLOCK_OR_BUY,
            title = "★ 永久解锁技能书！",
            subtitle = "[${spec.rarity.label}] 《${spec.name}》",
            accentColor = spec.rarity.color
        )
        return true
    }

    /** Equips an unlocked skill into its matching slot type (ACTIVE -> Slot 1, ULTIMATE -> Slot 2). */
    fun equipHeroSkill(heroId: String, skillId: String) {
        val spec = SkillCatalog.allSkills.firstOrNull { it.id == skillId } ?: return
        if (!skillProgressState.value.isUnlocked(spec)) {
            _statusToast.value = "尚未解锁《${spec.name}》技能书"
            return
        }
        if (!SkillCatalog.canHeroEquip(spec, heroId)) {
            _statusToast.value = "《${spec.name}》为其他角色专属"
            return
        }
        updateSkillProgress { cur ->
            if (spec.slotType == SkillSlotType.ULTIMATE) {
                cur.copy(equippedSkill2ByHero = cur.equippedSkill2ByHero + (heroId to spec.id))
            } else {
                cur.copy(equippedSkill1ByHero = cur.equippedSkill1ByHero + (heroId to spec.id))
            }
        }
        _statusToast.value = "已装配 ${spec.slotType.label}：《${spec.name}》"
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

    private val profileMutex = Mutex()
    @Volatile
    private var lastAuthoritativeProfile: UserProfile? = null

    private fun latestProfileOrNull(): UserProfile? =
        lastAuthoritativeProfile ?: (profileState.value as? UiState.Success)?.data

    private inline fun launchEconomyOp(crossinline block: suspend () -> Unit) {
        viewModelScope.launch {
            profileMutex.withLock {
                block()
            }
        }
    }

    private val _activeRoomId = MutableStateFlow<String?>(null)
    private val _activeRoom = MutableStateFlow<CoopRoom?>(null)
    val activeRoom: StateFlow<CoopRoom?> = _activeRoom.asStateFlow()

    private val _onlineTeammates = MutableStateFlow<Map<String, CoopPlayerState>>(emptyMap())
    private var activeRoomJob: Job? = null
    private var onlineTelemetryJob: Job? = null
    private val teammateJobs = HashMap<String, Job>()
    private var playedCoopInSession = false

    private val _profileInitError = MutableStateFlow<String?>(null)
    val profileState: StateFlow<UiState<UserProfile>> = combine(
        repository.observeProfile(currentUserId),
        _profileInitError
    ) { profile, initErr ->
        when {
            profile != null -> {
                if (!profileMutex.isLocked) lastAuthoritativeProfile = profile
                UiState.Success(profile)
            }
            initErr != null -> UiState.Error(initErr)
            else -> UiState.Loading
        }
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
                    heroId = st.heroId,
                    skinId = st.skinId,
                    x = st.x.toFloat(),
                    y = st.y.toFloat(),
                    aimAngle = st.aimAngle.toFloat(),
                    hp = st.hp.toInt(),
                    maxHp = st.maxHp.toInt(),
                    firing = st.firing,
                    alive = st.alive
                )
            )
        }
        for ((peerId, p) in lan) {
            if (peerId == currentUserId) continue
            out.add(
                RemoteTeammateRender(
                    uid = peerId,
                    heroId = p.heroId,
                    skinId = p.skinId,
                    x = p.x,
                    y = p.y,
                    aimAngle = p.aimAngle,
                    hp = p.hp,
                    maxHp = p.maxHp,
                    firing = p.firing,
                    alive = p.alive
                )
            )
        }
        out
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        retryProfileInit()
        lanManager.startDiscovery()
    }

    fun retryProfileInit() {
        _profileInitError.value = null
        viewModelScope.launch {
            val res = repository.ensureProfileExists(currentUserId, initialDisplayName)
            res.onSuccess { ensured ->
                profileMutex.withLock {
                    if (lastAuthoritativeProfile == null) {
                        lastAuthoritativeProfile = ensured
                    }
                }
            }.onFailure {
                val msg = "初始化档案失败：${it.localizedMessage}"
                _profileInitError.value = msg
                _statusToast.value = msg
            }
        }
    }

    fun currentProfileOrDefault(): UserProfile =
        latestProfileOrNull()
            ?: UserProfile(id = currentUserId, userId = currentUserId, displayName = initialDisplayName)

    fun computeMetaBonuses(profile: UserProfile): MetaBonuses {
        val gear = EquipmentCatalog.aggregateTotals(equipmentState.value.equippedItems())
        val tal = TalentCatalog.aggregateTalentBonuses(talentProgressState.value)
        return MetaBonuses(
            atkMultiplier = 1f + profile.atkLevel * 0.08f + gear.atkPct / 100f + tal.atkPct / 100f,
            bonusMaxHp = (profile.hpLevel * 15).toInt() + gear.bonusHp + tal.bonusHp,
            bonusMaxShield = (profile.hpLevel * 8).toInt() + gear.bonusShield + tal.bonusShield,
            bonusCritRate = profile.critLevel * 0.025f + gear.critRatePct / 100f + tal.critRate,
            bonusCritDamage = gear.critDmgPct / 100f + tal.critDamage,
            fireRateMult = 1f + gear.fireRatePct / 100f + tal.fireRatePct / 100f,
            moveSpeedMult = 1f + profile.critLevel * 0.02f + gear.moveSpeedPct / 100f + tal.moveSpeedPct / 100f,
            energyRegenMult = 1f + profile.energyLevel * 0.06f + gear.energyRegenPct / 100f + tal.energyRegenPct / 100f,
            skillCdrMult = (1f - profile.energyLevel * 0.025f - gear.skillCdrPct / 100f - tal.skillCdr).coerceAtLeast(0.40f),
            shardBonusMult = 1f + profile.greedLevel * 0.15f + gear.shardBonusPct / 100f + tal.shardBonusPct / 100f,
            luckBonus = profile.greedLevel * 0.04f + gear.luckPct / 100f + tal.luckBonus,
            gearVampOnKill = gear.vampOnKill + tal.vampOnKill,
            maxBagSlots = controlSettings.value.maxBagSlots,
            activeSetFourPieceIds = gear.activeSetFourPieceIds,
            activeSetSummaries = gear.activeSets.map { s ->
                if (s.has4pc) "${s.setKind.label} 4件套" else "${s.setKind.label} 2件套"
            },
            bonusMaxEnergy = tal.bonusEnergy + gear.bonusEnergy,
            bonusDamageReduction = (tal.damageReduction + gear.damageReductionPct / 100f).coerceAtMost(0.55f),
            bonusSkillDamagePct = tal.skillDamagePct + gear.skillDmgPct / 100f,
            critOverflowConvertBonus = tal.critOverflowConvertBonus,
            forgeMasteryStepBonus = tal.forgeMasteryStepBonus,
            bonusExecuteDamage = tal.executeDamage,
            bonusDashCdr = (tal.dashCdr + gear.dashCdrPct / 100f).coerceAtMost(0.45f),
            bonusShieldBreakInvuln = tal.shieldBreakInvuln,
            bonusBossDmgPct = gear.bossDmgPct / 100f,
            bonusElementalDmgPct = gear.elementalDmgPct / 100f,
            bonusGoldGainPct = gear.goldGainPct / 100f,
            bonusShieldRegenPct = gear.shieldRegenPct / 100f
        )
    }

    fun selectDifficulty(difficulty: GameDifficulty) {
        updateControlSettings { it.copy(selectedDifficultyName = difficulty.name) }
    }

    fun toggleLockEquipment(uid: String) {
        val target = equipmentState.value.stash.firstOrNull { it.uid == uid } ?: return
        val willLock = uid !in equipmentState.value.lockedUids
        updateEquipmentStorage { cur ->
            val nextLocks = if (willLock) cur.lockedUids + uid else cur.lockedUids - uid
            cur.copy(lockedUids = nextLocks)
        }
        _statusToast.value = if (willLock) "已锁定「${target.displayName}」，防止误分解" else "已解除「${target.displayName}」锁定"
    }

    fun dismantleAllUnlockedRare() {
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val cur = equipmentState.value
            val equippedUids = cur.equippedBySlot.values.toSet()
            val targets = cur.stash.filter {
                it.rarity == EquipRarity.RARE && it.uid !in equippedUids && it.uid !in cur.lockedUids
            }
            if (targets.isEmpty()) {
                _statusToast.value = "没有可一键分解的未锁定精良装备"
                return@launchEconomyOp
            }
            val refund = targets.sumOf { it.rarity.dismantleShards + it.enhanceLevel * 20L }
            val nextShards = (profile.soulShards + refund).coerceIn(0L, 1_000_000_000L)
            val removeSet = targets.map { it.uid }.toSet()
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
                    updateEquipmentStorage { st ->
                        st.copy(
                            stash = st.stash.filterNot { it.uid in removeSet },
                            lockedUids = st.lockedUids - removeSet
                        )
                    }
                    _statusToast.value = "已一键分解 ${targets.size} 件精良装备，获得 +$refund 魂晶"
                }
                .onFailure { _statusToast.value = "一键分解失败：${it.localizedMessage}" }
        }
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
            updateEquipmentStorage { cur -> addDroppedEquipmentToStorage(cur, item) }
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
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val item = equipmentState.value.stash.firstOrNull { it.uid == uid } ?: return@launchEconomyOp
            if (item.enhanceLevel >= EquipmentItem.MAX_ENHANCE_LEVEL) {
                _statusToast.value = "「${item.displayName}」已强化至满级 +10"
                return@launchEconomyOp
            }
            val cost = item.enhanceCost()
            if (profile.soulShards < cost) {
                _statusToast.value = "魂晶不足（强化需要 $cost 魂晶）"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - cost).coerceAtLeast(0L)
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
                    var upgraded: EquipmentItem? = null
                    updateEquipmentStorage { cur ->
                        cur.copy(
                            stash = cur.stash.map { entry ->
                                if (entry.uid == uid) {
                                    entry.copy(enhanceLevel = (entry.enhanceLevel + 1).coerceAtMost(EquipmentItem.MAX_ENHANCE_LEVEL))
                                        .also { upgraded = it }
                                } else entry
                            }
                        )
                    }
                    val up = upgraded ?: item.copy(enhanceLevel = item.enhanceLevel + 1)
                    emitCelebration(
                        kind = CelebrationKind.UPGRADE,
                        title = "✦ 装备强化 +${up.enhanceLevel}！",
                        subtitle = "${up.name}  ${up.primaryDisplayText()}",
                        accentColor = up.rarity.color
                    )
                    _statusToast.value = "强化成功！「${up.displayName}」主属性提升"
                }
                .onFailure { _statusToast.value = "强化失败：${it.localizedMessage}" }
        }
    }

    fun toggleLockAffix(uid: String, affixIndex: Int) {
        val target = equipmentState.value.stash.firstOrNull { it.uid == uid } ?: return
        if (target.affixes.size <= 1) {
            _statusToast.value = "单词条装备无需锁定，直接重铸即可"
            return
        }
        updateEquipmentStorage { cur ->
            cur.copy(
                stash = cur.stash.map { item ->
                    if (item.uid != uid || affixIndex !in item.affixes.indices || item.affixes.size <= 1) item
                    else item.copy(lockedAffixIndex = if (item.lockedAffixIndex == affixIndex) -1 else affixIndex)
                }
            )
        }
    }

    fun rerollEquipmentAffixes(uid: String) {
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val item = equipmentState.value.stash.firstOrNull { it.uid == uid } ?: return@launchEconomyOp
            val cost = item.rerollCost()
            if (profile.soulShards < cost) {
                _statusToast.value = "魂晶不足（洗炼词条需要 $cost 魂晶）"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - cost).coerceAtLeast(0L)
            val rerolled = EquipmentCatalog.rerollAffixes(item)
            val hasGodRoll = rerolled.affixes.any { it.tier >= 4 }
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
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
        if (uid in equipmentState.value.lockedUids) {
            _statusToast.value = "该装备已锁定，请先解锁再分解"
            return
        }
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val item = equipmentState.value.stash.firstOrNull { it.uid == uid } ?: return@launchEconomyOp
            val refund = item.rarity.dismantleShards + item.enhanceLevel * 20L
            val nextShards = (profile.soulShards + refund).coerceIn(0L, 1_000_000_000L)
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
                    updateEquipmentStorage { cur ->
                        val nextEquipped = cur.equippedBySlot.filterValues { it != uid }
                        cur.copy(
                            stash = cur.stash.filterNot { it.uid == uid },
                            equippedBySlot = nextEquipped,
                            lockedUids = cur.lockedUids - uid
                        )
                    }
                    _statusToast.value = "已分解「${item.displayName}」，返还 +$refund 魂晶"
                }
                .onFailure { _statusToast.value = "分解失败：${it.localizedMessage}" }
        }
    }

    fun buyMysteryGearBox(onObtained: ((EquipmentItem) -> Unit)? = null) {
        launchEconomyOp {
            val cur = equipmentState.value
            if (cur.stash.size >= EquipmentCatalog.MAX_STASH_SIZE) {
                _statusToast.value = "装备仓库已满 (${EquipmentCatalog.MAX_STASH_SIZE}件)，请先分解多余装备"
                return@launchEconomyOp
            }
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val cost = EquipmentCatalog.MYSTERY_BOX_PRICE
            if (profile.soulShards < cost) {
                _statusToast.value = "魂晶不足（深渊秘匣需要 $cost 魂晶）"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - cost).coerceAtLeast(0L)
            val rolled = EquipmentCatalog.rollMysteryBox()
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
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
        launchEconomyOp {
            val cur = equipmentState.value
            if (cur.stash.size >= EquipmentCatalog.MAX_STASH_SIZE) {
                _statusToast.value = "装备仓库已满，请先分解多余装备"
                return@launchEconomyOp
            }
            val offer = cur.shopOffers.firstOrNull { it.offerId == offerId && !it.sold } ?: return@launchEconomyOp
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            if (profile.soulShards < offer.priceShards) {
                _statusToast.value = "魂晶不足（需要 ${offer.priceShards} 魂晶）"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - offer.priceShards).coerceAtLeast(0L)
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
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
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val cost = EquipmentCatalog.SHOP_REFRESH_PRICE
            if (profile.soulShards < cost) {
                _statusToast.value = "魂晶不足（刷新黑市需要 $cost 魂晶）"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - cost).coerceAtLeast(0L)
            val nextStock = EquipmentCatalog.generateBlackMarketStock()
            repository.updateProfileFields(currentUserId, mapOf("soulShards" to nextShards))
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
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
                floatingMoveJoystick = true,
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
        launchEconomyOp {
            val current = controlSettings.value
            if (current.bagLevel >= PlayerControlSettings.MAX_BAG_LEVEL) {
                _statusToast.value = "次元行囊已扩充至最大容量 (${current.maxBagSlots}格)"
                return@launchEconomyOp
            }
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val cost = backpackUpgradeCost(current.bagLevel)
            if (profile.soulShards < cost) {
                _statusToast.value = "魂晶不足（扩充背包需要 $cost 魂晶）"
                return@launchEconomyOp
            }
            val nextLevel = current.bagLevel + 1
            val nextSlots = PlayerControlSettings.BASE_BAG_SLOTS + nextLevel
            val nextShards = (profile.soulShards - cost).coerceAtLeast(0L)
            repository.updateProfileFields(
                currentUserId,
                mapOf("soulShards" to nextShards)
            ).onSuccess {
                lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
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
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val level = when (kind) {
                TalentKind.ATK -> profile.atkLevel
                TalentKind.HP -> profile.hpLevel
                TalentKind.CRIT -> profile.critLevel
                TalentKind.ENERGY -> profile.energyLevel
                TalentKind.GREED -> profile.greedLevel
            }
            if (level >= kind.maxLevel) {
                _statusToast.value = "${kind.title}已达最高等级"
                return@launchEconomyOp
            }
            val cost = talentCost(level)
            if (profile.soulShards < cost) {
                _statusToast.value = "魂晶不足（需要 $cost 魂晶）"
                return@launchEconomyOp
            }
            val nextLevel = level + 1
            val remainingShards = (profile.soulShards - cost).coerceAtLeast(0L)
            val maxTalent = maxOf(
                if (kind == TalentKind.ATK) nextLevel else profile.atkLevel,
                if (kind == TalentKind.HP) nextLevel else profile.hpLevel,
                if (kind == TalentKind.CRIT) nextLevel else profile.critLevel,
                if (kind == TalentKind.ENERGY) nextLevel else profile.energyLevel,
                if (kind == TalentKind.GREED) nextLevel else profile.greedLevel
            )
            val (newAch, newlyUnlocked) = evaluateAchievements(
                profile = profile.copy(soulShards = remainingShards),
                maxTalentOverride = maxTalent
            )
            val updates = mutableMapOf<String, Any>(
                kind.fieldKey to nextLevel,
                "soulShards" to remainingShards
            )
            if (newAch != profile.unlockedAchievementIds) {
                updates["unlockedAchievementIds"] = newAch
            }
            repository.updateProfileFields(currentUserId, updates)
                .onSuccess {
                    lastAuthoritativeProfile = profile.copy(
                        soulShards = remainingShards,
                        atkLevel = if (kind == TalentKind.ATK) nextLevel else profile.atkLevel,
                        hpLevel = if (kind == TalentKind.HP) nextLevel else profile.hpLevel,
                        critLevel = if (kind == TalentKind.CRIT) nextLevel else profile.critLevel,
                        energyLevel = if (kind == TalentKind.ENERGY) nextLevel else profile.energyLevel,
                        greedLevel = if (kind == TalentKind.GREED) nextLevel else profile.greedLevel,
                        unlockedAchievementIds = newAch
                    )
                    emitCelebration(
                        kind = CelebrationKind.UPGRADE,
                        title = "✦ 天赋进阶 Lv.$nextLevel！",
                        subtitle = "${kind.title}  ${kind.desc}",
                        accentColor = AmberGold
                    )
                    _statusToast.value = "${kind.title} 升级至 Lv.$nextLevel" +
                        if (newlyUnlocked > 0) "（★ 解锁 $newlyUnlocked 项新成就，前往【成就】领取魂晶）" else ""
                }
                .onFailure { _statusToast.value = "升级失败：${it.localizedMessage}" }
        }
    }

    fun selectOrUnlockHero(heroId: String) {
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val hero = HeroCatalog.heroById(heroId)
            val defaultSkin = HeroCatalog.defaultSkinForHero(heroId)

            if (HeroCatalog.skinById(profile.selectedSkinId).heroId == profile.selectedHeroId &&
                profile.selectedSkinId in profile.unlockedSkinIds
            ) {
                updateHeroSkinPrefs { cur ->
                    cur.copy(equippedSkinByHero = cur.equippedSkinByHero + (profile.selectedHeroId to profile.selectedSkinId))
                }
            }

            if (heroId in profile.unlockedHeroIds) {
                val skinToUse = heroSkinPrefs.value.equippedSkinIdFor(
                    heroId = heroId,
                    unlockedSkinIds = profile.unlockedSkinIds,
                    fallbackCurrentSkinId = profile.selectedSkinId
                )
                repository.updateProfileFields(
                    currentUserId,
                    mapOf("selectedHeroId" to heroId, "selectedSkinId" to skinToUse)
                ).onSuccess {
                    lastAuthoritativeProfile = profile.copy(selectedHeroId = heroId, selectedSkinId = skinToUse)
                    updateHeroSkinPrefs { cur ->
                        cur.copy(equippedSkinByHero = cur.equippedSkinByHero + (heroId to skinToUse))
                    }
                }
                return@launchEconomyOp
            }

            if (profile.soulShards < hero.unlockCostShards) {
                _statusToast.value = "解锁 ${hero.name} 需要 ${hero.unlockCostShards} 魂晶"
                return@launchEconomyOp
            }

            val nextShards = (profile.soulShards - hero.unlockCostShards).coerceAtLeast(0L)
            val updatedHeroes = (profile.unlockedHeroIds + heroId).distinct()
            val updatedSkins = (profile.unlockedSkinIds + defaultSkin.id).distinct()
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to nextShards,
                    "unlockedHeroIds" to updatedHeroes,
                    "unlockedSkinIds" to updatedSkins,
                    "selectedHeroId" to heroId,
                    "selectedSkinId" to defaultSkin.id
                )
            ).onSuccess {
                lastAuthoritativeProfile = profile.copy(
                    soulShards = nextShards,
                    unlockedHeroIds = updatedHeroes,
                    unlockedSkinIds = updatedSkins,
                    selectedHeroId = heroId,
                    selectedSkinId = defaultSkin.id
                )
                updateHeroSkinPrefs { cur ->
                    cur.copy(equippedSkinByHero = cur.equippedSkinByHero + (heroId to defaultSkin.id))
                }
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
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val skin = HeroCatalog.skinById(skinId)
            if (skin.heroId !in profile.unlockedHeroIds) {
                _statusToast.value = "请先解锁角色 ${HeroCatalog.heroById(skin.heroId).name}"
                return@launchEconomyOp
            }
            if (skinId in profile.unlockedSkinIds) {
                repository.updateProfileFields(
                    currentUserId,
                    mapOf("selectedHeroId" to skin.heroId, "selectedSkinId" to skinId)
                ).onSuccess {
                    lastAuthoritativeProfile = profile.copy(selectedHeroId = skin.heroId, selectedSkinId = skinId)
                    updateHeroSkinPrefs { cur ->
                        cur.copy(equippedSkinByHero = cur.equippedSkinByHero + (skin.heroId to skinId))
                    }
                    _statusToast.value = "已将「${skin.name}」设为${HeroCatalog.heroById(skin.heroId).name}默认时装"
                }
                return@launchEconomyOp
            }
            if (profile.soulShards < skin.costShards) {
                _statusToast.value = "解锁皮肤需要 ${skin.costShards} 魂晶"
                return@launchEconomyOp
            }
            val updatedSkins = (profile.unlockedSkinIds + skinId).distinct()
            val remShards = (profile.soulShards - skin.costShards).coerceAtLeast(0L)
            val (achIds, newlyUnlocked) = evaluateAchievements(profile.copy(unlockedSkinIds = updatedSkins))
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to remShards,
                    "unlockedSkinIds" to updatedSkins,
                    "selectedHeroId" to skin.heroId,
                    "selectedSkinId" to skinId,
                    "unlockedAchievementIds" to achIds
                )
            ).onSuccess {
                lastAuthoritativeProfile = profile.copy(
                    soulShards = remShards,
                    unlockedSkinIds = updatedSkins,
                    selectedHeroId = skin.heroId,
                    selectedSkinId = skinId,
                    unlockedAchievementIds = achIds
                )
                updateHeroSkinPrefs { cur ->
                    cur.copy(equippedSkinByHero = cur.equippedSkinByHero + (skin.heroId to skinId))
                }
                emitCelebration(
                    kind = CelebrationKind.UNLOCK_OR_BUY,
                    title = "★ 新装扮解锁！",
                    subtitle = "${skin.name}  ${skin.subtitle}",
                    accentColor = skin.accentColor
                )
                _statusToast.value = "已换上「${skin.name}」" +
                    if (newlyUnlocked > 0) "（★ 解锁 $newlyUnlocked 项新成就）" else ""
            }.onFailure {
                _statusToast.value = "解锁失败：${it.localizedMessage}"
            }
        }
    }

    fun selectOrUnlockPet(petId: String) {
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val pet = HeroCatalog.petById(petId)
            if (petId in profile.unlockedPetIds) {
                repository.updateProfileFields(currentUserId, mapOf("selectedPetId" to petId))
                    .onSuccess { lastAuthoritativeProfile = profile.copy(selectedPetId = petId) }
                return@launchEconomyOp
            }
            if (profile.soulShards < pet.unlockCostShards) {
                _statusToast.value = "契约宠物需要 ${pet.unlockCostShards} 魂晶"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - pet.unlockCostShards).coerceAtLeast(0L)
            val nextPets = (profile.unlockedPetIds + petId).distinct()
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to nextShards,
                    "unlockedPetIds" to nextPets,
                    "selectedPetId" to petId
                )
            ).onSuccess {
                lastAuthoritativeProfile = profile.copy(
                    soulShards = nextShards,
                    unlockedPetIds = nextPets,
                    selectedPetId = petId
                )
                emitCelebration(
                    kind = CelebrationKind.UNLOCK_OR_BUY,
                    title = "★ 伙伴契约缔结！",
                    subtitle = "${pet.name}  ${pet.passiveBonus}",
                    accentColor = pet.accentColor
                )
                _statusToast.value = "已契约伙伴：${pet.name}！"
            }.onFailure {
                _statusToast.value = "契约失败：${it.localizedMessage}"
            }
        }
    }

    fun upgradePet(petId: String) {
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val pet = HeroCatalog.petById(petId)
            if (petId !in profile.unlockedPetIds) {
                _statusToast.value = "请先契约解锁 ${pet.name}"
                return@launchEconomyOp
            }
            val curLv = petProgressState.value.levelOf(petId)
            if (curLv >= PetProgressState.MAX_PET_LEVEL) {
                _statusToast.value = "${pet.name} 已培养至满级 Lv.${PetProgressState.MAX_PET_LEVEL}"
                return@launchEconomyOp
            }
            val cost = HeroCatalog.petUpgradeCost(curLv)
            if (profile.soulShards < cost) {
                _statusToast.value = "魂晶不足（培养 ${pet.name} 至 Lv.${curLv + 1} 需要 $cost 魂晶）"
                return@launchEconomyOp
            }
            val nextLv = curLv + 1
            val nextShards = (profile.soulShards - cost).coerceAtLeast(0L)
            repository.updateProfileFields(
                currentUserId,
                mapOf("soulShards" to nextShards)
            ).onSuccess {
                lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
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
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val skin = HeroCatalog.petSkinById(petSkinId)
            val pet = HeroCatalog.petById(skin.petId)
            if (skin.petId !in profile.unlockedPetIds) {
                _statusToast.value = "请先契约解锁伙伴 ${pet.name}"
                return@launchEconomyOp
            }
            val progress = petProgressState.value
            if (progress.isSkinUnlocked(skin)) {
                updatePetProgress { st ->
                    st.copy(equippedPetSkinByPet = st.equippedPetSkinByPet + (skin.petId to skin.id))
                }
                _statusToast.value = "${pet.name} 已换上「${skin.displayName}」"
                return@launchEconomyOp
            }
            if (profile.soulShards < skin.costShards) {
                _statusToast.value = "魂晶不足（解锁「${skin.displayName}」需要 ${skin.costShards} 魂晶）"
                return@launchEconomyOp
            }
            val nextShards = (profile.soulShards - skin.costShards).coerceAtLeast(0L)
            repository.updateProfileFields(
                currentUserId,
                mapOf("soulShards" to nextShards)
            ).onSuccess {
                lastAuthoritativeProfile = profile.copy(soulShards = nextShards)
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
        launchEconomyOp {
            val profile = latestProfileOrNull()
            repository.updateProfileFields(currentUserId, mapOf("targetFps" to safeFps))
                .onSuccess {
                    if (profile != null) lastAuthoritativeProfile = profile.copy(targetFps = safeFps)
                    _statusToast.value = "目标帧率已设为 ${safeFps}Hz"
                }
        }
    }

    fun updateDisplayName(newName: String) {
        val trimmed = newName.trim().take(30)
        if (trimmed.isEmpty()) return
        launchEconomyOp {
            val profile = latestProfileOrNull()
            repository.updateProfileFields(currentUserId, mapOf("displayName" to trimmed))
                .onSuccess {
                    if (profile != null) lastAuthoritativeProfile = profile.copy(displayName = trimmed)
                    _statusToast.value = "昵称已改为「$trimmed」"
                }
        }
    }

    fun recordRunCompleted(summary: RunSummary) {
        launchEconomyOp {
            val profile = latestProfileOrNull()
                ?: repository.ensureProfileExists(currentUserId, initialDisplayName).getOrNull()
                ?: return@launchEconomyOp
            val newBestFloor = maxOf(profile.bestEndlessFloor, summary.floorReached.toLong()).coerceIn(0L, 9999L)
            val newBestScore = maxOf(profile.bestScore, summary.score).coerceIn(0L, 1_000_000_000L)
            val newTotalKills = (profile.totalKills + summary.kills).coerceIn(0L, 1_000_000_000L)
            val newTotalRuns = (profile.totalRuns + 1L).coerceIn(0L, 1_000_000L)
            val newTotalSynth = (profile.totalSyntheses + summary.synthesesPerformed.toLong()).coerceIn(0L, 1_000_000L)
            val updatedPreview = profile.copy(
                bestEndlessFloor = newBestFloor,
                bestScore = newBestScore,
                totalKills = newTotalKills,
                totalRuns = newTotalRuns,
                totalSyntheses = newTotalSynth
            )
            val (newAch, newlyUnlocked) = evaluateAchievements(updatedPreview)
            val totalShards = (profile.soulShards + summary.shardsEarned).coerceIn(0L, 1_000_000_000L)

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
            ).onSuccess {
                lastAuthoritativeProfile = updatedPreview.copy(
                    soulShards = totalShards,
                    unlockedAchievementIds = newAch
                )
                if (newlyUnlocked > 0) {
                    _statusToast.value = "★ 解锁 $newlyUnlocked 项新成就！前往【成就】页面领取魂晶奖励"
                }
            }
            repository.submitLeaderboardRecord(
                playerName = profile.displayName,
                heroId = summary.heroId,
                skinId = summary.skinId,
                mode = summary.mode.cloudValue,
                endlessFloor = summary.floorReached.toLong().coerceIn(1L, 9999L),
                score = summary.score.coerceIn(0L, 1_000_000_000L),
                kills = summary.kills.toLong().coerceIn(0L, 10_000_000L)
            )
        }
    }

    fun claimAchievementReward(achId: String) {
        launchEconomyOp {
            val ach = EventAndAchievementCatalog.achievements.firstOrNull { it.id == achId } ?: return@launchEconomyOp
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            if (achId !in profile.unlockedAchievementIds && !isAchievementConditionMet(profile, ach)) {
                _statusToast.value = "该成就尚未达成"
                return@launchEconomyOp
            }
            if (achId in claimedAchievementIds.value) {
                _statusToast.value = "该成就奖励已领取"
                return@launchEconomyOp
            }
            val nextUnlocked = (profile.unlockedAchievementIds + achId).distinct()
            val reward = ach.rewardShards
            val nextShards = (profile.soulShards + reward).coerceIn(0L, 1_000_000_000L)
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to nextShards,
                    "unlockedAchievementIds" to nextUnlocked
                )
            ).onSuccess {
                lastAuthoritativeProfile = profile.copy(soulShards = nextShards, unlockedAchievementIds = nextUnlocked)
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
        launchEconomyOp {
            val profile = latestProfileOrNull() ?: return@launchEconomyOp
            val claimed = claimedAchievementIds.value
            val claimable = EventAndAchievementCatalog.achievements.filter { ach ->
                ach.id !in claimed && (ach.id in profile.unlockedAchievementIds || isAchievementConditionMet(profile, ach))
            }
            if (claimable.isEmpty()) {
                _statusToast.value = "暂无可领取的成就奖励"
                return@launchEconomyOp
            }
            val totalReward = claimable.sumOf { it.rewardShards }
            val ids = claimable.map { it.id }
            val nextUnlocked = (profile.unlockedAchievementIds + ids).distinct()
            val nextShards = (profile.soulShards + totalReward).coerceIn(0L, 1_000_000_000L)
            repository.updateProfileFields(
                currentUserId,
                mapOf(
                    "soulShards" to nextShards,
                    "unlockedAchievementIds" to nextUnlocked
                )
            ).onSuccess {
                lastAuthoritativeProfile = profile.copy(soulShards = nextShards, unlockedAchievementIds = nextUnlocked)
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
    ): Pair<List<String>, Int> {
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
        return owned to newlyUnlockedCount
    }

    // --- ONLINE CO-OP ---
    fun createOnlineRoom(mode: GameMode) {
        val profile = currentProfileOrDefault()
        playedCoopInSession = true
        viewModelScope.launch {
            repository.createCoopRoom(profile.displayName, mode.cloudValue)
                .onSuccess { room ->
                    attachToOnlineRoom(room.id, room)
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
                    attachToOnlineRoom(room.id, room)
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

    suspend fun prepareForSignOut() {
        val room = _activeRoom.value
        detachOnlineRoomListeners()
        if (room != null) {
            runCatching { repository.leaveCoopRoom(room) }
        }
        lanManager.stopSession()
        lanManager.stopDiscovery()
    }

    private fun attachToOnlineRoom(roomId: String, initialRoom: CoopRoom? = null) {
        detachOnlineRoomListeners()
        _activeRoomId.value = roomId
        _activeRoom.value = initialRoom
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
        onlineTelemetryJob?.cancel()
        onlineTelemetryJob = null
        clearTeammateJobs()
        _activeRoomId.value = null
        _activeRoom.value = null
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
        // Online Firestore sync (single in-flight write to avoid overlapping out-of-order updates)
        val roomId = _activeRoomId.value ?: return
        if (onlineTelemetryJob?.isActive == true) return
        onlineTelemetryJob = viewModelScope.launch {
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
                )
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
        const val MASTER_SHARD_GIFT_CODE_NORMALIZED = "SPB7K9X4M2Q8V5N3"
        const val MASTER_SHARD_GIFT_REWARD = 99_999_999L

        fun normalizeGiftCode(raw: String): String =
            raw.trim().uppercase(java.util.Locale.US).replace("-", "").replace(" ", "")

        fun lookupGiftCodeReward(raw: String): Long? =
            if (normalizeGiftCode(raw) == MASTER_SHARD_GIFT_CODE_NORMALIZED) MASTER_SHARD_GIFT_REWARD else null

        fun computeTalentCost(currentLevel: Long): Long {
            val lv = currentLevel.coerceAtLeast(0L).toDouble()
            val raw = 70.0 * (lv + 1.0).pow(1.45) * 1.135.pow(lv)
            return ((raw / 5.0).roundToLong() * 5L).coerceAtLeast(70L)
        }

        fun computeBackpackUpgradeCost(bagLevel: Int): Long {
            val lv = bagLevel.coerceAtLeast(0).toDouble()
            val raw = 180.0 * (lv + 1.0).pow(1.45) * 1.38.pow(lv)
            return ((raw / 10.0).roundToLong() * 10L).coerceAtLeast(180L)
        }
    }
}
