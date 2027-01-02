package com.example.data

import android.content.Context
import com.example.game.catalog.WeaponAffix
import com.example.game.catalog.WeaponCatalog
import com.example.game.catalog.WeaponInstance
import com.example.game.catalog.WeaponRarity
import com.example.game.engine.GameMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Player-customizable audio volumes, haptics, control scale, handedness,
 * per-button custom drag offsets (in dp), and permanent backpack expansion level.
 */
data class PlayerControlSettings(
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.85f,
    val bgmVolume: Float = 0.72f,
    val hapticsEnabled: Boolean = true,
    val powerSaveMode: Boolean = false,
    val customBossBgmUris: List<String> = emptyList(),
    val customBossBgmNames: List<String> = emptyList(),
    val controlScale: Float = 1.0f,
    val leftHandedMode: Boolean = false,
    val floatingMoveJoystick: Boolean = true,
    val floatingAimJoystick: Boolean = true,
    val moveStickOffsetX: Float = 0f,
    val moveStickOffsetY: Float = 0f,
    val aimStickOffsetX: Float = 0f,
    val aimStickOffsetY: Float = 0f,
    val skillBtnOffsetX: Float = 0f,
    val skillBtnOffsetY: Float = 0f,
    val skill2BtnOffsetX: Float = 0f,
    val skill2BtnOffsetY: Float = 0f,
    val dashBtnOffsetX: Float = 0f,
    val dashBtnOffsetY: Float = 0f,
    val bagBtnOffsetX: Float = 0f,
    val bagBtnOffsetY: Float = 0f,
    val bagLevel: Int = 0,
    val bagLayoutVersion: Int = CURRENT_BAG_LAYOUT_VERSION,
    val keybindLayoutVersion: Int = CURRENT_KEYBIND_LAYOUT_VERSION,
    val selectedDifficultyName: String = "NORMAL"
) {
    /**
     * Permanent weapon capacity: 1 auto-unlocked main weapon + up to 10 camp-upgradable slots (1..11).
     * Up to 2 additional temporary slots can be unlocked inside a single run via random events (total max 13).
     */
    val maxBagSlots: Int
        get() = (BASE_BAG_SLOTS + bagLevel.coerceIn(0, MAX_BAG_LEVEL))

    companion object {
        const val BASE_BAG_SLOTS = 1
        const val MAX_BAG_LEVEL = 10
        const val MAX_TEMP_BAG_SLOTS = 2
        const val TOTAL_SLOTS_CAP = BASE_BAG_SLOTS + MAX_BAG_LEVEL + MAX_TEMP_BAG_SLOTS // 13
        const val CURRENT_BAG_LAYOUT_VERSION = 2
        const val CURRENT_KEYBIND_LAYOUT_VERSION = 2
    }
}

data class SavedWeaponRecord(
    val uid: String,
    val templateId: String,
    val rarityName: String,
    val affixNames: List<String>,
    val upgradeLevel: Int,
    val isSignature: Boolean = false,
    val awakeningBranch: Int = 0,
    val forgeMastery: Int = 0,
    val guaranteedSupremeNext: Boolean = false
) {
    fun toWeaponInstance(): WeaponInstance {
        val tmpl = WeaponCatalog.templateById(templateId)
        val rarity = WeaponRarity.entries.firstOrNull { it.name == rarityName } ?: tmpl.baseRarity
        val affixes = affixNames.mapNotNull { n -> WeaponAffix.entries.firstOrNull { it.name == n } }
        return WeaponInstance(
            uid = uid,
            template = tmpl,
            rarity = rarity,
            affixes = affixes,
            upgradeLevel = upgradeLevel.coerceAtLeast(0),
            isSignature = isSignature,
            awakeningBranch = awakeningBranch,
            forgeMastery = forgeMastery.coerceAtLeast(0),
            guaranteedSupremeNext = guaranteedSupremeNext
        )
    }

    companion object {
        fun fromWeaponInstance(w: WeaponInstance) = SavedWeaponRecord(
            uid = w.uid,
            templateId = w.template.id,
            rarityName = w.rarity.name,
            affixNames = w.affixes.map { it.name },
            upgradeLevel = w.upgradeLevel,
            isSignature = w.isSignature,
            awakeningBranch = w.awakeningBranch,
            forgeMastery = w.forgeMastery,
            guaranteedSupremeNext = w.guaranteedSupremeNext
        )
    }
}

/**
 * Full mid-run auto-save snapshot so players can leave anytime and resume
 * on the exact floor, wave, HP/shield/energy, weapons, backpack, and collected buffs.
 */
data class SavedRunState(
    val modeName: String,
    val seed: Long,
    val heroId: String,
    val skinId: String,
    val petId: String,
    val floor: Int,
    val wave: Int,
    val totalWaves: Int,
    val floorCleared: Boolean,
    val mapLayoutIndex: Int,
    val biomeOffset: Int,
    val hp: Int,
    val maxHp: Int,
    val shield: Int,
    val maxShield: Int,
    val energy: Int,
    val maxEnergy: Int,
    val score: Long,
    val kills: Int,
    val gold: Int,
    val runShards: Int,
    val synthesesCount: Int,
    val weapons: List<SavedWeaponRecord>,
    val activeWeaponIndex: Int,
    val ownedRelicIds: List<String>,
    val relicChoiceIds: List<String>,
    val cursedEnemyEnrage: Boolean,
    val savedAtMillis: Long,
    val equippedSkill1Id: String = "",
    val equippedSkill2Id: String = "",
    val petLevel: Int = 1,
    val petSkinId: String = "",
    val eventAtkBonus: Float = 0f,
    val eventCritBonus: Float = 0f,
    val eventFireRateBonus: Float = 0f,
    val pendingSkillBookId: String = "",
    val activeEventId: String = "",
    val usedPropKinds: List<String> = emptyList(),
    val merchantRefreshCount: Int = 0,
    val anvilRemainingUses: Int = -1,
    val anvilMaxUses: Int = -1,
    val difficultyName: String = "NORMAL",
    val roomRouteName: String = "STANDARD",
    val floorAffixName: String = "NONE",
    val maxCombo: Int = 0,
    val relicRerollUsed: Boolean = false,
    val awakeningPrompted: Boolean = false,
    val unlockedBookNames: List<String> = emptyList(),
    val tempBagSlots: Int = 0,
    val isOverlordRelicChoice: Boolean = false,
    val eventEnergyRegenBonus: Float = 0f
) {
    val gameMode: GameMode
        get() = GameMode.entries.firstOrNull { it.name == modeName } ?: GameMode.ENDLESS
}

class LocalSettingsAndSaveStore(context: Context, private val userId: String) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val settingsKey = "settings_$userId"
    private val saveKey = "run_save_$userId"
    private val equipKey = "equipment_state_$userId"
    private val claimedAchKey = "claimed_ach_$userId"
    private val petProgressKey = "pet_progress_$userId"
    private val skillProgressKey = "skill_progress_$userId"
    private val heroSkinPrefsKey = "hero_skin_prefs_$userId"
    private val redeemedCodesKey = "redeemed_codes_$userId"
    private val talentProgressKey = "talent_progress_$userId"
    private val codexProgressKey = "codex_progress_$userId"

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<PlayerControlSettings> = _settings.asStateFlow()

    private val _savedRun = MutableStateFlow(loadSavedRun())
    val savedRun: StateFlow<SavedRunState?> = _savedRun.asStateFlow()

    private val _equipmentState = MutableStateFlow(loadEquipmentState())
    val equipmentState: StateFlow<EquipmentStorageState> = _equipmentState.asStateFlow()

    private val _claimedAchievementIds = MutableStateFlow(loadClaimedAchievements())
    val claimedAchievementIds: StateFlow<Set<String>> = _claimedAchievementIds.asStateFlow()

    private val _petProgressState = MutableStateFlow(loadPetProgress())
    val petProgressState: StateFlow<PetProgressState> = _petProgressState.asStateFlow()

    private val _skillProgressState = MutableStateFlow(loadSkillProgress())
    val skillProgressState: StateFlow<SkillProgressState> = _skillProgressState.asStateFlow()

    private val _heroSkinPrefs = MutableStateFlow(loadHeroSkinPrefs())
    val heroSkinPrefs: StateFlow<HeroSkinPrefsState> = _heroSkinPrefs.asStateFlow()

    private val _redeemedCodes = MutableStateFlow(loadRedeemedCodes())
    val redeemedCodes: StateFlow<Set<String>> = _redeemedCodes.asStateFlow()

    private val _talentProgressState = MutableStateFlow(loadTalentProgress())
    val talentProgressState: StateFlow<TalentProgressState> = _talentProgressState.asStateFlow()

    private val _codexProgressState = MutableStateFlow(loadCodexProgress())
    val codexProgressState: StateFlow<CodexProgressState> = _codexProgressState.asStateFlow()

    fun recordMonsterEncounter(kindName: String) {
        if (kindName.isBlank()) return
        val cur = _codexProgressState.value
        if (kindName in cur.discoveredMonsters) return
        val next = cur.copy(discoveredMonsters = cur.discoveredMonsters + kindName)
        _codexProgressState.value = next
        persistCodexProgress(next)
    }

    fun recordMonsterKill(kindName: String) {
        if (kindName.isBlank()) return
        val cur = _codexProgressState.value
        val nextCount = (cur.monsterKillCounts[kindName] ?: 0) + 1
        val next = cur.copy(
            discoveredMonsters = cur.discoveredMonsters + kindName,
            monsterKillCounts = cur.monsterKillCounts + (kindName to nextCount)
        )
        _codexProgressState.value = next
        persistCodexProgress(next)
    }

    fun recordWeaponDiscovery(weaponId: String) {
        if (weaponId.isBlank()) return
        val cur = _codexProgressState.value
        if (weaponId in cur.discoveredWeapons) return
        val next = cur.copy(discoveredWeapons = cur.discoveredWeapons + weaponId)
        _codexProgressState.value = next
        persistCodexProgress(next)
    }

    private fun persistCodexProgress(st: CodexProgressState) {
        val obj = JSONObject().apply {
            put("discoveredMonsters", JSONArray(st.discoveredMonsters.toList()))
            put("discoveredWeapons", JSONArray(st.discoveredWeapons.toList()))
            val killsObj = JSONObject()
            for ((k, v) in st.monsterKillCounts) killsObj.put(k, v.coerceAtLeast(0))
            put("monsterKillCounts", killsObj)
        }
        prefs.edit().putString(codexProgressKey, obj.toString()).apply()
    }

    private fun loadCodexProgress(): CodexProgressState {
        val raw = prefs.getString(codexProgressKey, null) ?: return CodexProgressState()
        return runCatching {
            val o = JSONObject(raw)
            val monsters = o.optJSONArray("discoveredMonsters").toStringList().toSet()
            val weapons = o.optJSONArray("discoveredWeapons").toStringList().toSet()
            val killsObj = o.optJSONObject("monsterKillCounts")
            val killMap = mutableMapOf<String, Int>()
            if (killsObj != null) {
                val keys = killsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    killMap[k] = killsObj.optInt(k, 0).coerceAtLeast(0)
                }
            }
            CodexProgressState(monsters, weapons, killMap)
        }.getOrDefault(CodexProgressState())
    }

    fun updateTalentProgress(transform: (TalentProgressState) -> TalentProgressState) {
        val next = transform(_talentProgressState.value)
        _talentProgressState.value = next
        persistTalentProgress(next)
    }

    private fun persistTalentProgress(st: TalentProgressState) {
        val obj = JSONObject().apply {
            val stdObj = JSONObject()
            for ((k, v) in st.standardLevels) stdObj.put(k, v.coerceAtLeast(0))
            put("standardLevels", stdObj)
            val infObj = JSONObject()
            for ((k, v) in st.infiniteLevels) infObj.put(k, v.coerceAtLeast(0))
            put("infiniteLevels", infObj)
            val treeObj = JSONObject()
            for ((k, v) in st.treeNodeLevels) treeObj.put(k, v.coerceAtLeast(0))
            put("treeNodeLevels", treeObj)
        }
        prefs.edit().putString(talentProgressKey, obj.toString()).apply()
    }

    private fun loadTalentProgress(): TalentProgressState {
        val raw = prefs.getString(talentProgressKey, null) ?: return TalentProgressState()
        return runCatching {
            val o = JSONObject(raw)
            fun readIntMap(key: String): Map<String, Int> {
                val sub = o.optJSONObject(key) ?: return emptyMap()
                val out = mutableMapOf<String, Int>()
                val keys = sub.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    out[k] = sub.optInt(k, 0).coerceAtLeast(0)
                }
                return out
            }
            TalentProgressState(
                standardLevels = readIntMap("standardLevels"),
                infiniteLevels = readIntMap("infiniteLevels"),
                treeNodeLevels = readIntMap("treeNodeLevels")
            )
        }.getOrDefault(TalentProgressState())
    }

    fun markCodeRedeemed(normalizedCode: String) {
        if (normalizedCode.isBlank()) return
        val next = _redeemedCodes.value + normalizedCode
        _redeemedCodes.value = next
        prefs.edit().putString(redeemedCodesKey, JSONArray(next.toList()).toString()).apply()
    }

    private fun loadRedeemedCodes(): Set<String> {
        val raw = prefs.getString(redeemedCodesKey, null) ?: return emptySet()
        return runCatching { JSONArray(raw).toStringList().toSet() }.getOrDefault(emptySet())
    }

    fun updateHeroSkinPrefs(transform: (HeroSkinPrefsState) -> HeroSkinPrefsState) {
        val next = transform(_heroSkinPrefs.value)
        _heroSkinPrefs.value = next
        persistHeroSkinPrefs(next)
    }

    private fun persistHeroSkinPrefs(prefsState: HeroSkinPrefsState) {
        val obj = JSONObject().apply {
            val mapObj = JSONObject()
            for ((k, v) in prefsState.equippedSkinByHero) {
                if (k.isNotBlank() && v.isNotBlank()) mapObj.put(k, v)
            }
            put("equippedSkinByHero", mapObj)
        }
        prefs.edit().putString(heroSkinPrefsKey, obj.toString()).apply()
    }

    private fun loadHeroSkinPrefs(): HeroSkinPrefsState {
        val raw = prefs.getString(heroSkinPrefsKey, null) ?: return HeroSkinPrefsState()
        return runCatching {
            val o = JSONObject(raw)
            val eqObj = o.optJSONObject("equippedSkinByHero")
            val map = mutableMapOf<String, String>()
            if (eqObj != null) {
                val keys = eqObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = eqObj.optString(k, "")
                    if (k.isNotBlank() && v.isNotBlank()) map[k] = v
                }
            }
            HeroSkinPrefsState(equippedSkinByHero = map)
        }.getOrDefault(HeroSkinPrefsState())
    }

    fun updateSkillProgress(transform: (SkillProgressState) -> SkillProgressState) {
        val next = transform(_skillProgressState.value)
        _skillProgressState.value = next
        persistSkillProgress(next)
    }

    private fun persistSkillProgress(s: SkillProgressState) {
        val obj = JSONObject().apply {
            put("unlockedSkillIds", JSONArray(s.unlockedSkillIds.toList()))
            val s1 = JSONObject()
            for ((k, v) in s.equippedSkill1ByHero) s1.put(k, v)
            put("equippedSkill1ByHero", s1)
            val s2 = JSONObject()
            for ((k, v) in s.equippedSkill2ByHero) s2.put(k, v)
            put("equippedSkill2ByHero", s2)
        }
        prefs.edit().putString(skillProgressKey, obj.toString()).apply()
    }

    private fun loadSkillProgress(): SkillProgressState {
        val raw = prefs.getString(skillProgressKey, null) ?: return SkillProgressState()
        return runCatching {
            val o = JSONObject(raw)
            val unlocked = o.optJSONArray("unlockedSkillIds").toStringList().toSet()
            val s1 = mutableMapOf<String, String>()
            val s1Obj = o.optJSONObject("equippedSkill1ByHero")
            if (s1Obj != null) {
                val keys = s1Obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = s1Obj.optString(k, "")
                    if (v.isNotEmpty()) s1[k] = v
                }
            }
            val s2 = mutableMapOf<String, String>()
            val s2Obj = o.optJSONObject("equippedSkill2ByHero")
            if (s2Obj != null) {
                val keys = s2Obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = s2Obj.optString(k, "")
                    if (v.isNotEmpty()) s2[k] = v
                }
            }
            SkillProgressState(unlocked, s1, s2)
        }.getOrDefault(SkillProgressState())
    }

    fun updatePetProgress(transform: (PetProgressState) -> PetProgressState) {
        val next = transform(_petProgressState.value)
        _petProgressState.value = next
        persistPetProgress(next)
    }

    private fun persistPetProgress(p: PetProgressState) {
        val obj = JSONObject().apply {
            val lvObj = JSONObject()
            for ((k, v) in p.petLevels) lvObj.put(k, v.coerceIn(1, PetProgressState.MAX_PET_LEVEL))
            put("petLevels", lvObj)
            put("unlockedPetSkinIds", JSONArray(p.unlockedPetSkinIds.toList()))
            val eqObj = JSONObject()
            for ((k, v) in p.equippedPetSkinByPet) eqObj.put(k, v)
            put("equippedPetSkinByPet", eqObj)
        }
        prefs.edit().putString(petProgressKey, obj.toString()).apply()
    }

    private fun loadPetProgress(): PetProgressState {
        val raw = prefs.getString(petProgressKey, null) ?: return PetProgressState()
        return runCatching {
            val o = JSONObject(raw)
            val levels = mutableMapOf<String, Int>()
            val lvObj = o.optJSONObject("petLevels")
            if (lvObj != null) {
                val keys = lvObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    levels[k] = lvObj.optInt(k, 1).coerceIn(1, PetProgressState.MAX_PET_LEVEL)
                }
            }
            val unlocked = o.optJSONArray("unlockedPetSkinIds").toStringList().toSet()
            val equipped = mutableMapOf<String, String>()
            val eqObj = o.optJSONObject("equippedPetSkinByPet")
            if (eqObj != null) {
                val keys = eqObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = eqObj.optString(k, "")
                    if (v.isNotEmpty()) equipped[k] = v
                }
            }
            PetProgressState(
                petLevels = levels,
                unlockedPetSkinIds = unlocked,
                equippedPetSkinByPet = equipped
            )
        }.getOrDefault(PetProgressState())
    }

    fun markAchievementsClaimed(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val next = _claimedAchievementIds.value + ids
        _claimedAchievementIds.value = next
        prefs.edit().putString(claimedAchKey, JSONArray(next.toList()).toString()).apply()
    }

    private fun loadClaimedAchievements(): Set<String> {
        val raw = prefs.getString(claimedAchKey, null) ?: return emptySet()
        return runCatching { JSONArray(raw).toStringList().toSet() }.getOrDefault(emptySet())
    }

    fun updateSettings(transform: (PlayerControlSettings) -> PlayerControlSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        persistSettings(next)
    }

    fun updateEquipmentState(transform: (EquipmentStorageState) -> EquipmentStorageState) {
        val next = transform(_equipmentState.value)
        _equipmentState.value = next
        persistEquipmentState(next)
    }

    fun addDroppedEquipment(item: com.example.game.catalog.EquipmentItem) {
        updateEquipmentState { cur -> addDroppedEquipmentToStorage(cur, item) }
    }

    fun resetKeybinds() {
        updateSettings { cur ->
            cur.copy(
                controlScale = 1.0f,
                leftHandedMode = false,
                floatingMoveJoystick = true,
                floatingAimJoystick = true,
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
    }

    fun saveRun(state: SavedRunState) {
        _savedRun.value = state
        persistRun(state)
    }

    fun clearSavedRun() {
        _savedRun.value = null
        prefs.edit().remove(saveKey).apply()
    }

    private fun persistSettings(s: PlayerControlSettings) {
        val obj = JSONObject().apply {
            put("masterVolume", s.masterVolume.toDouble())
            put("sfxVolume", s.sfxVolume.toDouble())
            put("bgmVolume", s.bgmVolume.toDouble())
            put("hapticsEnabled", s.hapticsEnabled)
            put("powerSaveMode", s.powerSaveMode)
            put("customBossBgmUris", JSONArray(s.customBossBgmUris))
            put("customBossBgmNames", JSONArray(s.customBossBgmNames))
            put("controlScale", s.controlScale.toDouble())
            put("leftHandedMode", s.leftHandedMode)
            put("floatingMoveJoystick", s.floatingMoveJoystick)
            put("floatingAimJoystick", s.floatingAimJoystick)
            put("moveStickOffsetX", s.moveStickOffsetX.toDouble())
            put("moveStickOffsetY", s.moveStickOffsetY.toDouble())
            put("aimStickOffsetX", s.aimStickOffsetX.toDouble())
            put("aimStickOffsetY", s.aimStickOffsetY.toDouble())
            put("skillBtnOffsetX", s.skillBtnOffsetX.toDouble())
            put("skillBtnOffsetY", s.skillBtnOffsetY.toDouble())
            put("skill2BtnOffsetX", s.skill2BtnOffsetX.toDouble())
            put("skill2BtnOffsetY", s.skill2BtnOffsetY.toDouble())
            put("dashBtnOffsetX", s.dashBtnOffsetX.toDouble())
            put("dashBtnOffsetY", s.dashBtnOffsetY.toDouble())
            put("bagBtnOffsetX", s.bagBtnOffsetX.toDouble())
            put("bagBtnOffsetY", s.bagBtnOffsetY.toDouble())
            put("bagLevel", s.bagLevel)
            put("bagLayoutVersion", s.bagLayoutVersion)
            put("keybindLayoutVersion", s.keybindLayoutVersion)
            put("selectedDifficultyName", s.selectedDifficultyName)
        }
        prefs.edit().putString(settingsKey, obj.toString()).apply()
    }

    private fun loadSettings(): PlayerControlSettings {
        val raw = prefs.getString(settingsKey, null) ?: return PlayerControlSettings()
        return runCatching {
            val o = JSONObject(raw)
            val savedVersion = o.optInt("keybindLayoutVersion", 1)
            val resetOffsets = savedVersion < PlayerControlSettings.CURRENT_KEYBIND_LAYOUT_VERSION
            val savedBagVersion = o.optInt("bagLayoutVersion", 1)
            val rawBagLevel = o.optInt("bagLevel", 0).coerceAtLeast(0)
            val migratedBagLevel = if (savedBagVersion < PlayerControlSettings.CURRENT_BAG_LAYOUT_VERSION) {
                (2 + rawBagLevel).coerceIn(0, PlayerControlSettings.MAX_BAG_LEVEL)
            } else {
                rawBagLevel.coerceIn(0, PlayerControlSettings.MAX_BAG_LEVEL)
            }
            val loaded = PlayerControlSettings(
                masterVolume = o.optDouble("masterVolume", 0.85).toFloat().coerceIn(0f, 1f),
                sfxVolume = o.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                bgmVolume = o.optDouble("bgmVolume", 0.72).toFloat().coerceIn(0f, 1f),
                hapticsEnabled = o.optBoolean("hapticsEnabled", true),
                powerSaveMode = o.optBoolean("powerSaveMode", false),
                customBossBgmUris = o.optJSONArray("customBossBgmUris").toStringList(),
                customBossBgmNames = o.optJSONArray("customBossBgmNames").toStringList(),
                controlScale = o.optDouble("controlScale", 1.0).toFloat().coerceIn(0.75f, 1.35f),
                leftHandedMode = o.optBoolean("leftHandedMode", false),
                floatingMoveJoystick = o.optBoolean("floatingMoveJoystick", true),
                floatingAimJoystick = o.optBoolean("floatingAimJoystick", true),
                moveStickOffsetX = if (resetOffsets) 0f else o.optDouble("moveStickOffsetX", 0.0).toFloat(),
                moveStickOffsetY = if (resetOffsets) 0f else o.optDouble("moveStickOffsetY", 0.0).toFloat(),
                aimStickOffsetX = if (resetOffsets) 0f else o.optDouble("aimStickOffsetX", 0.0).toFloat(),
                aimStickOffsetY = if (resetOffsets) 0f else o.optDouble("aimStickOffsetY", 0.0).toFloat(),
                skillBtnOffsetX = if (resetOffsets) 0f else o.optDouble("skillBtnOffsetX", 0.0).toFloat(),
                skillBtnOffsetY = if (resetOffsets) 0f else o.optDouble("skillBtnOffsetY", 0.0).toFloat(),
                skill2BtnOffsetX = if (resetOffsets) 0f else o.optDouble("skill2BtnOffsetX", 0.0).toFloat(),
                skill2BtnOffsetY = if (resetOffsets) 0f else o.optDouble("skill2BtnOffsetY", 0.0).toFloat(),
                dashBtnOffsetX = if (resetOffsets) 0f else o.optDouble("dashBtnOffsetX", 0.0).toFloat(),
                dashBtnOffsetY = if (resetOffsets) 0f else o.optDouble("dashBtnOffsetY", 0.0).toFloat(),
                bagBtnOffsetX = if (resetOffsets) 0f else o.optDouble("bagBtnOffsetX", 0.0).toFloat(),
                bagBtnOffsetY = if (resetOffsets) 0f else o.optDouble("bagBtnOffsetY", 0.0).toFloat(),
                bagLevel = migratedBagLevel,
                bagLayoutVersion = PlayerControlSettings.CURRENT_BAG_LAYOUT_VERSION,
                keybindLayoutVersion = PlayerControlSettings.CURRENT_KEYBIND_LAYOUT_VERSION,
                selectedDifficultyName = o.optString("selectedDifficultyName", "NORMAL").ifBlank { "NORMAL" }
            )
            if (resetOffsets || savedBagVersion < PlayerControlSettings.CURRENT_BAG_LAYOUT_VERSION) {
                persistSettings(loaded)
            }
            loaded
        }.getOrDefault(PlayerControlSettings())
    }

    private fun persistRun(r: SavedRunState) {
        val wpnArr = JSONArray()
        for (w in r.weapons) {
            wpnArr.put(
                JSONObject().apply {
                    put("uid", w.uid)
                    put("templateId", w.templateId)
                    put("rarityName", w.rarityName)
                    put("affixNames", JSONArray(w.affixNames))
                    put("upgradeLevel", w.upgradeLevel)
                    put("isSignature", w.isSignature)
                    put("awakeningBranch", w.awakeningBranch)
                    put("forgeMastery", w.forgeMastery)
                    put("guaranteedSupremeNext", w.guaranteedSupremeNext)
                }
            )
        }
        val obj = JSONObject().apply {
            put("modeName", r.modeName)
            put("seed", r.seed)
            put("heroId", r.heroId)
            put("skinId", r.skinId)
            put("petId", r.petId)
            put("floor", r.floor)
            put("wave", r.wave)
            put("totalWaves", r.totalWaves)
            put("floorCleared", r.floorCleared)
            put("mapLayoutIndex", r.mapLayoutIndex)
            put("biomeOffset", r.biomeOffset)
            put("hp", r.hp)
            put("maxHp", r.maxHp)
            put("shield", r.shield)
            put("maxShield", r.maxShield)
            put("energy", r.energy)
            put("maxEnergy", r.maxEnergy)
            put("score", r.score)
            put("kills", r.kills)
            put("gold", r.gold)
            put("runShards", r.runShards)
            put("synthesesCount", r.synthesesCount)
            put("weapons", wpnArr)
            put("activeWeaponIndex", r.activeWeaponIndex)
            put("ownedRelicIds", JSONArray(r.ownedRelicIds))
            put("relicChoiceIds", JSONArray(r.relicChoiceIds))
            put("cursedEnemyEnrage", r.cursedEnemyEnrage)
            put("savedAtMillis", r.savedAtMillis)
            put("equippedSkill1Id", r.equippedSkill1Id)
            put("equippedSkill2Id", r.equippedSkill2Id)
            put("petLevel", r.petLevel.coerceIn(1, PetProgressState.MAX_PET_LEVEL))
            put("petSkinId", r.petSkinId)
            put("eventAtkBonus", r.eventAtkBonus.toDouble())
            put("eventCritBonus", r.eventCritBonus.toDouble())
            put("eventFireRateBonus", r.eventFireRateBonus.toDouble())
            put("pendingSkillBookId", r.pendingSkillBookId)
            put("activeEventId", r.activeEventId)
            put("usedPropKinds", JSONArray(r.usedPropKinds))
            put("merchantRefreshCount", r.merchantRefreshCount)
            put("anvilRemainingUses", r.anvilRemainingUses)
            put("anvilMaxUses", r.anvilMaxUses)
            put("difficultyName", r.difficultyName)
            put("roomRouteName", r.roomRouteName)
            put("floorAffixName", r.floorAffixName)
            put("maxCombo", r.maxCombo)
            put("relicRerollUsed", r.relicRerollUsed)
            put("awakeningPrompted", r.awakeningPrompted)
            put("unlockedBookNames", JSONArray(r.unlockedBookNames))
            put("tempBagSlots", r.tempBagSlots.coerceIn(0, PlayerControlSettings.MAX_TEMP_BAG_SLOTS))
            put("isOverlordRelicChoice", r.isOverlordRelicChoice)
            put("eventEnergyRegenBonus", r.eventEnergyRegenBonus.toDouble())
        }
        prefs.edit().putString(saveKey, obj.toString()).apply()
    }

    private fun loadSavedRun(): SavedRunState? {
        val raw = prefs.getString(saveKey, null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val wpnArr = o.optJSONArray("weapons") ?: JSONArray()
            val weapons = buildList {
                for (i in 0 until wpnArr.length()) {
                    val wo = wpnArr.optJSONObject(i) ?: continue
                    runCatching {
                        SavedWeaponRecord(
                            uid = wo.optString("uid", "saved_$i"),
                            templateId = wo.optString("templateId", "wpn_pulse_katana"),
                            rarityName = wo.optString("rarityName", WeaponRarity.COMMON.name),
                            affixNames = wo.optJSONArray("affixNames").toStringList(),
                            upgradeLevel = wo.optInt("upgradeLevel", 0),
                            isSignature = wo.optBoolean("isSignature", i == 0),
                            awakeningBranch = wo.optInt("awakeningBranch", 0),
                            forgeMastery = wo.optInt("forgeMastery", 0).coerceAtLeast(0),
                            guaranteedSupremeNext = wo.optBoolean("guaranteedSupremeNext", false)
                        )
                    }.getOrNull()?.let { add(it) }
                }
            }
            if (weapons.isEmpty()) return null
            SavedRunState(
                modeName = o.optString("modeName", GameMode.ENDLESS.name),
                seed = o.optLong("seed", System.currentTimeMillis()),
                heroId = o.optString("heroId", "iceya"),
                skinId = o.optString("skinId", "iceya_default"),
                petId = o.optString("petId", "pet_wisp"),
                floor = o.optInt("floor", 1).coerceAtLeast(1),
                wave = o.optInt("wave", 1).coerceAtLeast(1),
                totalWaves = o.optInt("totalWaves", 2).coerceAtLeast(1),
                floorCleared = o.optBoolean("floorCleared", false),
                mapLayoutIndex = o.optInt("mapLayoutIndex", 0),
                biomeOffset = o.optInt("biomeOffset", 0),
                hp = o.optInt("hp", 80).coerceAtLeast(1),
                maxHp = o.optInt("maxHp", 100).coerceAtLeast(1),
                shield = o.optInt("shield", 40).coerceAtLeast(0),
                maxShield = o.optInt("maxShield", 50).coerceAtLeast(1),
                energy = o.optInt("energy", 100).coerceAtLeast(0),
                maxEnergy = o.optInt("maxEnergy", 120).coerceAtLeast(1),
                score = o.optLong("score", 0L),
                kills = o.optInt("kills", 0),
                gold = o.optInt("gold", 0),
                runShards = o.optInt("runShards", 0),
                synthesesCount = o.optInt("synthesesCount", 0),
                weapons = weapons,
                activeWeaponIndex = o.optInt("activeWeaponIndex", 0).coerceIn(0, weapons.lastIndex),
                ownedRelicIds = o.optJSONArray("ownedRelicIds").toStringList(),
                relicChoiceIds = o.optJSONArray("relicChoiceIds").toStringList(),
                cursedEnemyEnrage = o.optBoolean("cursedEnemyEnrage", false),
                savedAtMillis = o.optLong("savedAtMillis", System.currentTimeMillis()),
                equippedSkill1Id = o.optString("equippedSkill1Id", ""),
                equippedSkill2Id = o.optString("equippedSkill2Id", ""),
                petLevel = o.optInt("petLevel", 1).coerceIn(1, PetProgressState.MAX_PET_LEVEL),
                petSkinId = o.optString("petSkinId", ""),
                eventAtkBonus = o.optDouble("eventAtkBonus", 0.0).toFloat().coerceAtLeast(0f),
                eventCritBonus = o.optDouble("eventCritBonus", 0.0).toFloat().coerceAtLeast(0f),
                eventFireRateBonus = o.optDouble("eventFireRateBonus", 0.0).toFloat().coerceAtLeast(0f),
                pendingSkillBookId = o.optString("pendingSkillBookId", ""),
                activeEventId = o.optString("activeEventId", ""),
                usedPropKinds = o.optJSONArray("usedPropKinds").toStringList(),
                merchantRefreshCount = o.optInt("merchantRefreshCount", 0).coerceAtLeast(0),
                anvilRemainingUses = o.optInt("anvilRemainingUses", -1),
                anvilMaxUses = o.optInt("anvilMaxUses", -1),
                difficultyName = o.optString("difficultyName", "NORMAL").ifBlank { "NORMAL" },
                roomRouteName = o.optString("roomRouteName", "STANDARD").ifBlank { "STANDARD" },
                floorAffixName = o.optString("floorAffixName", "NONE").ifBlank { "NONE" },
                maxCombo = o.optInt("maxCombo", 0).coerceAtLeast(0),
                relicRerollUsed = o.optBoolean("relicRerollUsed", false),
                awakeningPrompted = o.optBoolean("awakeningPrompted", false),
                unlockedBookNames = o.optJSONArray("unlockedBookNames").toStringList(),
                tempBagSlots = o.optInt("tempBagSlots", 0).coerceIn(0, PlayerControlSettings.MAX_TEMP_BAG_SLOTS),
                isOverlordRelicChoice = o.optBoolean("isOverlordRelicChoice", false),
                eventEnergyRegenBonus = o.optDouble("eventEnergyRegenBonus", 0.0).toFloat().coerceAtLeast(0f)
            )
        }.getOrNull()
    }

    private fun persistEquipmentState(st: EquipmentStorageState) {
        val obj = JSONObject().apply {
            val stashArr = JSONArray()
            for (item in st.stash) stashArr.put(item.toJson())
            put("stash", stashArr)

            val eqObj = JSONObject()
            for ((slot, uid) in st.equippedBySlot) eqObj.put(slot.name, uid)
            put("equippedBySlot", eqObj)

            val shopArr = JSONArray()
            for (offer in st.shopOffers) {
                shopArr.put(
                    JSONObject().apply {
                        put("offerId", offer.offerId)
                        put("priceShards", offer.priceShards)
                        put("sold", offer.sold)
                        put("item", offer.item.toJson())
                    }
                )
            }
            put("shopOffers", shopArr)
            put("lockedUids", JSONArray(st.lockedUids.toList()))
        }
        prefs.edit().putString(equipKey, obj.toString()).apply()
    }

    private fun loadEquipmentState(): EquipmentStorageState {
        val raw = prefs.getString(equipKey, null)
        if (raw == null) {
            val fresh = EquipmentStorageState(
                stash = emptyList(),
                equippedBySlot = emptyMap(),
                shopOffers = com.example.game.catalog.EquipmentCatalog.generateBlackMarketStock()
            )
            persistEquipmentState(fresh)
            return fresh
        }
        return runCatching {
            val o = JSONObject(raw)
            val stashArr = o.optJSONArray("stash") ?: JSONArray()
            val stash = buildList {
                for (i in 0 until stashArr.length()) {
                    val itemObj = stashArr.optJSONObject(i) ?: continue
                    runCatching { parseEquipmentItem(itemObj) }.getOrNull()?.let { add(it) }
                }
            }
            val eqObj = o.optJSONObject("equippedBySlot") ?: JSONObject()
            val equipped = mutableMapOf<com.example.game.catalog.EquipSlot, String>()
            for (slot in com.example.game.catalog.EquipSlot.entries) {
                val uid = eqObj.optString(slot.name, "")
                if (uid.isNotEmpty() && stash.any { it.uid == uid }) {
                    equipped[slot] = uid
                }
            }
            val shopArr = o.optJSONArray("shopOffers") ?: JSONArray()
            val offers = buildList {
                for (i in 0 until shopArr.length()) {
                    val so = shopArr.optJSONObject(i) ?: continue
                    runCatching {
                        val item = so.optJSONObject("item")?.let { parseEquipmentItem(it) } ?: return@runCatching null
                        com.example.game.catalog.ShopEquipmentOffer(
                            offerId = so.optString("offerId", "shop_$i"),
                            item = item,
                            priceShards = item.rarity.shopPrice,
                            sold = so.optBoolean("sold", false)
                        )
                    }.getOrNull()?.let { add(it) }
                }
            }.ifEmpty { com.example.game.catalog.EquipmentCatalog.generateBlackMarketStock() }
            val lockedUids = o.optJSONArray("lockedUids").toStringList().filter { uid -> stash.any { it.uid == uid } }.toSet()
            EquipmentStorageState(stash = stash, equippedBySlot = equipped, shopOffers = offers, lockedUids = lockedUids)
        }.getOrElse {
            EquipmentStorageState(
                stash = emptyList(),
                equippedBySlot = emptyMap(),
                shopOffers = com.example.game.catalog.EquipmentCatalog.generateBlackMarketStock()
            )
        }
    }

    private fun com.example.game.catalog.EquipmentItem.toJson(): JSONObject = JSONObject().apply {
        put("uid", uid)
        put("name", name)
        put("slot", slot.name)
        put("rarity", rarity.name)
        put("primaryValue", primaryValue.toDouble())
        put("enhanceLevel", enhanceLevel)
        put("lockedAffixIndex", lockedAffixIndex)
        put("setKind", setKind.name)
        val afArr = JSONArray()
        for (af in affixes) {
            afArr.put(
                JSONObject().apply {
                    put("type", af.type.name)
                    put("value", af.value.toDouble())
                    put("tier", af.tier)
                }
            )
        }
        put("affixes", afArr)
    }

    private fun parseEquipmentItem(o: JSONObject): com.example.game.catalog.EquipmentItem? {
        val slot = com.example.game.catalog.EquipSlot.entries.firstOrNull { it.name == o.optString("slot") } ?: return null
        val rarity = com.example.game.catalog.EquipRarity.entries.firstOrNull { it.name == o.optString("rarity") } ?: return null
        val afArr = o.optJSONArray("affixes") ?: JSONArray()
        val affixes = buildList {
            for (i in 0 until afArr.length()) {
                val ao = afArr.optJSONObject(i) ?: continue
                runCatching {
                    val type = com.example.game.catalog.EquipAffixType.entries.firstOrNull { it.name == ao.optString("type") }
                        ?: return@runCatching null
                    com.example.game.catalog.EquipAffixRoll(
                        type = type,
                        value = ao.optDouble("value", type.minVal.toDouble()).toFloat(),
                        tier = ao.optInt("tier", 1).coerceIn(1, 4)
                    )
                }.getOrNull()?.let { add(it) }
            }
        }
        val setKind = com.example.game.catalog.EquipSetKind.entries.firstOrNull { it.name == o.optString("setKind") }
            ?: com.example.game.catalog.EquipSetKind.NONE
        return com.example.game.catalog.EquipmentItem(
            uid = o.optString("uid", "eq_${System.nanoTime()}"),
            name = o.optString("name", "遗落圣物"),
            slot = slot,
            rarity = rarity,
            primaryValue = o.optDouble("primaryValue", 10.0).toFloat(),
            enhanceLevel = o.optInt("enhanceLevel", 0).coerceIn(0, com.example.game.catalog.EquipmentItem.MAX_ENHANCE_LEVEL),
            affixes = affixes,
            lockedAffixIndex = o.optInt("lockedAffixIndex", -1),
            setKind = setKind
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val s = optString(i)
                if (s.isNotEmpty()) add(s)
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "spireblade_settings_and_runs"
    }
}

data class TalentProgressState(
    val standardLevels: Map<String, Int> = emptyMap(),
    val infiniteLevels: Map<String, Int> = emptyMap(),
    val treeNodeLevels: Map<String, Int> = emptyMap()
) {
    fun standardLevelOf(id: String): Int = (standardLevels[id] ?: 0).coerceAtLeast(0)
    fun infiniteLevelOf(id: String): Int = (infiniteLevels[id] ?: 0).coerceAtLeast(0)
    fun treeNodeLevelOf(id: String): Int = (treeNodeLevels[id] ?: 0).coerceAtLeast(0)
}

data class CodexProgressState(
    val discoveredMonsters: Set<String> = emptySet(),
    val discoveredWeapons: Set<String> = emptySet(),
    val monsterKillCounts: Map<String, Int> = emptyMap()
) {
    fun isMonsterDiscovered(kindName: String): Boolean = kindName in discoveredMonsters
    fun isWeaponDiscovered(weaponId: String): Boolean = weaponId in discoveredWeapons
    fun killCountOf(kindName: String): Int = monsterKillCounts[kindName] ?: 0
}

data class SkillProgressState(
    val unlockedSkillIds: Set<String> = emptySet(),
    val equippedSkill1ByHero: Map<String, String> = emptyMap(),
    val equippedSkill2ByHero: Map<String, String> = emptyMap()
) {
    fun isUnlocked(skill: com.example.game.catalog.SkillSpec): Boolean =
        !skill.isBookExclusive || skill.id in unlockedSkillIds

    fun equippedSkill1For(heroId: String): com.example.game.catalog.SkillSpec {
        val savedId = equippedSkill1ByHero[heroId]
        val spec = savedId?.let { com.example.game.catalog.SkillCatalog.byId(it) }
        return if (spec != null &&
            isUnlocked(spec) &&
            spec.slotType == com.example.game.catalog.SkillSlotType.ACTIVE &&
            com.example.game.catalog.SkillCatalog.canHeroEquip(spec, heroId)
        ) spec else com.example.game.catalog.SkillCatalog.defaultSkill1ForHero(heroId)
    }

    fun equippedSkill2For(heroId: String): com.example.game.catalog.SkillSpec {
        val savedId = equippedSkill2ByHero[heroId]
        val spec = savedId?.let { com.example.game.catalog.SkillCatalog.byId(it) }
        return if (spec != null &&
            isUnlocked(spec) &&
            spec.slotType == com.example.game.catalog.SkillSlotType.ULTIMATE &&
            com.example.game.catalog.SkillCatalog.canHeroEquip(spec, heroId)
        ) spec else com.example.game.catalog.SkillCatalog.defaultSkill2ForHero(heroId)
    }
}

data class HeroSkinPrefsState(
    val equippedSkinByHero: Map<String, String> = emptyMap()
) {
    fun equippedSkinIdFor(
        heroId: String,
        unlockedSkinIds: Collection<String>,
        fallbackCurrentSkinId: String? = null
    ): String {
        val saved = equippedSkinByHero[heroId]
        if (saved != null &&
            saved in unlockedSkinIds &&
            com.example.game.catalog.HeroCatalog.skinById(saved).heroId == heroId
        ) return saved
        if (fallbackCurrentSkinId != null &&
            fallbackCurrentSkinId in unlockedSkinIds &&
            com.example.game.catalog.HeroCatalog.skinById(fallbackCurrentSkinId).heroId == heroId
        ) return fallbackCurrentSkinId
        return com.example.game.catalog.HeroCatalog.defaultSkinForHero(heroId).id
    }
}

data class PetProgressState(
    val petLevels: Map<String, Int> = emptyMap(),
    val unlockedPetSkinIds: Set<String> = emptySet(),
    val equippedPetSkinByPet: Map<String, String> = emptyMap()
) {
    fun levelOf(petId: String): Int = (petLevels[petId] ?: 1).coerceIn(1, MAX_PET_LEVEL)

    fun isSkinUnlocked(skin: com.example.game.catalog.PetSkin): Boolean =
        skin.isDefault || skin.id in unlockedPetSkinIds

    fun equippedSkinIdFor(petId: String): String =
        equippedPetSkinByPet[petId]
            ?: com.example.game.catalog.HeroCatalog.defaultPetSkinFor(petId).id

    companion object {
        const val MAX_PET_LEVEL = 15
    }
}

data class EquipmentStorageState(
    val stash: List<com.example.game.catalog.EquipmentItem> = emptyList(),
    val equippedBySlot: Map<com.example.game.catalog.EquipSlot, String> = emptyMap(),
    val shopOffers: List<com.example.game.catalog.ShopEquipmentOffer> = emptyList(),
    val lockedUids: Set<String> = emptySet()
) {
    fun equippedItems(): List<com.example.game.catalog.EquipmentItem> =
        equippedBySlot.values.mapNotNull { uid -> stash.firstOrNull { it.uid == uid } }

    fun equippedForSlot(slot: com.example.game.catalog.EquipSlot): com.example.game.catalog.EquipmentItem? {
        val uid = equippedBySlot[slot] ?: return null
        return stash.firstOrNull { it.uid == uid }
    }
}

/**
 * Adds a dropped equipment item without ever evicting an equipped item when the stash is full.
 * When full, drops the single lowest-priority unequipped item (lowest rarity, lowest enhance level, oldest).
 */
fun addDroppedEquipmentToStorage(
    cur: EquipmentStorageState,
    item: com.example.game.catalog.EquipmentItem
): EquipmentStorageState {
    if (cur.stash.size < com.example.game.catalog.EquipmentCatalog.MAX_STASH_SIZE) {
        return cur.copy(stash = listOf(item) + cur.stash)
    }
    val protectedUids = cur.equippedBySlot.values.toSet() + cur.lockedUids
    val evictIdx = cur.stash.withIndex()
        .filter { (_, entry) -> entry.uid !in protectedUids }
        .minWithOrNull(
            compareBy<IndexedValue<com.example.game.catalog.EquipmentItem>>(
                { it.value.rarity.ordinal },
                { it.value.enhanceLevel },
                { -it.index }
            )
        )?.index ?: return cur
    val retained = cur.stash.filterIndexed { index, _ -> index != evictIdx }
    return cur.copy(
        stash = (listOf(item) + retained).take(com.example.game.catalog.EquipmentCatalog.MAX_STASH_SIZE)
    )
}

