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
    val hapticsEnabled: Boolean = true,
    val controlScale: Float = 1.0f,
    val leftHandedMode: Boolean = false,
    val moveStickOffsetX: Float = 0f,
    val moveStickOffsetY: Float = 0f,
    val aimStickOffsetX: Float = 0f,
    val aimStickOffsetY: Float = 0f,
    val skillBtnOffsetX: Float = 0f,
    val skillBtnOffsetY: Float = 0f,
    val dashBtnOffsetX: Float = 0f,
    val dashBtnOffsetY: Float = 0f,
    val swapBtnOffsetX: Float = 0f,
    val swapBtnOffsetY: Float = 0f,
    val bagBtnOffsetX: Float = 0f,
    val bagBtnOffsetY: Float = 0f,
    val bagLevel: Int = 0
) {
    /** Base backpack holds 3 weapons; each bagLevel upgrade adds +1 slot up to 8 slots. */
    val maxBagSlots: Int
        get() = (BASE_BAG_SLOTS + bagLevel.coerceIn(0, MAX_BAG_LEVEL))

    companion object {
        const val BASE_BAG_SLOTS = 3
        const val MAX_BAG_LEVEL = 5
    }
}

data class SavedWeaponRecord(
    val uid: String,
    val templateId: String,
    val rarityName: String,
    val affixNames: List<String>,
    val upgradeLevel: Int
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
            upgradeLevel = upgradeLevel.coerceAtLeast(0)
        )
    }

    companion object {
        fun fromWeaponInstance(w: WeaponInstance) = SavedWeaponRecord(
            uid = w.uid,
            templateId = w.template.id,
            rarityName = w.rarity.name,
            affixNames = w.affixes.map { it.name },
            upgradeLevel = w.upgradeLevel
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
    val savedAtMillis: Long
) {
    val gameMode: GameMode
        get() = GameMode.entries.firstOrNull { it.name == modeName } ?: GameMode.ENDLESS
}

class LocalSettingsAndSaveStore(context: Context, private val userId: String) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val settingsKey = "settings_$userId"
    private val saveKey = "run_save_$userId"

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<PlayerControlSettings> = _settings.asStateFlow()

    private val _savedRun = MutableStateFlow(loadSavedRun())
    val savedRun: StateFlow<SavedRunState?> = _savedRun.asStateFlow()

    fun updateSettings(transform: (PlayerControlSettings) -> PlayerControlSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        persistSettings(next)
    }

    fun resetKeybinds() {
        updateSettings { cur ->
            cur.copy(
                controlScale = 1.0f,
                leftHandedMode = false,
                moveStickOffsetX = 0f,
                moveStickOffsetY = 0f,
                aimStickOffsetX = 0f,
                aimStickOffsetY = 0f,
                skillBtnOffsetX = 0f,
                skillBtnOffsetY = 0f,
                dashBtnOffsetX = 0f,
                dashBtnOffsetY = 0f,
                swapBtnOffsetX = 0f,
                swapBtnOffsetY = 0f,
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
            put("hapticsEnabled", s.hapticsEnabled)
            put("controlScale", s.controlScale.toDouble())
            put("leftHandedMode", s.leftHandedMode)
            put("moveStickOffsetX", s.moveStickOffsetX.toDouble())
            put("moveStickOffsetY", s.moveStickOffsetY.toDouble())
            put("aimStickOffsetX", s.aimStickOffsetX.toDouble())
            put("aimStickOffsetY", s.aimStickOffsetY.toDouble())
            put("skillBtnOffsetX", s.skillBtnOffsetX.toDouble())
            put("skillBtnOffsetY", s.skillBtnOffsetY.toDouble())
            put("dashBtnOffsetX", s.dashBtnOffsetX.toDouble())
            put("dashBtnOffsetY", s.dashBtnOffsetY.toDouble())
            put("swapBtnOffsetX", s.swapBtnOffsetX.toDouble())
            put("swapBtnOffsetY", s.swapBtnOffsetY.toDouble())
            put("bagBtnOffsetX", s.bagBtnOffsetX.toDouble())
            put("bagBtnOffsetY", s.bagBtnOffsetY.toDouble())
            put("bagLevel", s.bagLevel)
        }
        prefs.edit().putString(settingsKey, obj.toString()).apply()
    }

    private fun loadSettings(): PlayerControlSettings {
        val raw = prefs.getString(settingsKey, null) ?: return PlayerControlSettings()
        return runCatching {
            val o = JSONObject(raw)
            PlayerControlSettings(
                masterVolume = o.optDouble("masterVolume", 0.85).toFloat().coerceIn(0f, 1f),
                sfxVolume = o.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                hapticsEnabled = o.optBoolean("hapticsEnabled", true),
                controlScale = o.optDouble("controlScale", 1.0).toFloat().coerceIn(0.75f, 1.35f),
                leftHandedMode = o.optBoolean("leftHandedMode", false),
                moveStickOffsetX = o.optDouble("moveStickOffsetX", 0.0).toFloat(),
                moveStickOffsetY = o.optDouble("moveStickOffsetY", 0.0).toFloat(),
                aimStickOffsetX = o.optDouble("aimStickOffsetX", 0.0).toFloat(),
                aimStickOffsetY = o.optDouble("aimStickOffsetY", 0.0).toFloat(),
                skillBtnOffsetX = o.optDouble("skillBtnOffsetX", 0.0).toFloat(),
                skillBtnOffsetY = o.optDouble("skillBtnOffsetY", 0.0).toFloat(),
                dashBtnOffsetX = o.optDouble("dashBtnOffsetX", 0.0).toFloat(),
                dashBtnOffsetY = o.optDouble("dashBtnOffsetY", 0.0).toFloat(),
                swapBtnOffsetX = o.optDouble("swapBtnOffsetX", 0.0).toFloat(),
                swapBtnOffsetY = o.optDouble("swapBtnOffsetY", 0.0).toFloat(),
                bagBtnOffsetX = o.optDouble("bagBtnOffsetX", 0.0).toFloat(),
                bagBtnOffsetY = o.optDouble("bagBtnOffsetY", 0.0).toFloat(),
                bagLevel = o.optInt("bagLevel", 0).coerceIn(0, PlayerControlSettings.MAX_BAG_LEVEL)
            )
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
                    val wo = wpnArr.getJSONObject(i)
                    add(
                        SavedWeaponRecord(
                            uid = wo.optString("uid", "saved_$i"),
                            templateId = wo.optString("templateId", "wpn_pulse_katana"),
                            rarityName = wo.optString("rarityName", WeaponRarity.COMMON.name),
                            affixNames = wo.optJSONArray("affixNames").toStringList(),
                            upgradeLevel = wo.optInt("upgradeLevel", 0)
                        )
                    )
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
                savedAtMillis = o.optLong("savedAtMillis", System.currentTimeMillis())
            )
        }.getOrNull()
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
