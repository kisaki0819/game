package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * Storage contract implemented by both cloud Firestore [GameRepository] and
 * offline [LocalGameStore] (used automatically when the APK is built without
 * Firebase google-services.json, preventing startup crashes).
 */
interface GameStore {
    fun observeProfile(userId: String): Flow<UserProfile?>
    suspend fun ensureProfileExists(userId: String, initialName: String): Result<UserProfile>
    suspend fun updateProfileFields(userId: String, updates: Map<String, Any>): Result<Unit>
    fun observeLeaderboard(): Flow<List<LeaderboardEntry>>
    suspend fun submitLeaderboardRecord(
        playerName: String,
        heroId: String,
        skinId: String,
        mode: String,
        endlessFloor: Long,
        score: Long,
        kills: Long
    ): Result<Unit>

    fun observeOpenRooms(): Flow<List<CoopRoom>>
    fun observeRoom(roomId: String): Flow<CoopRoom?>
    fun observeTeammateState(roomId: String, teammateUid: String): Flow<CoopPlayerState?>
    suspend fun createCoopRoom(hostName: String, mode: String): Result<CoopRoom>
    suspend fun joinCoopRoom(room: CoopRoom): Result<Unit>
    suspend fun leaveCoopRoom(room: CoopRoom): Result<Unit>
    suspend fun updateRoomState(roomId: String, status: String, floor: Long, seed: Long): Result<Unit>
    suspend fun upsertPlayerState(roomId: String, state: CoopPlayerState, isFirstWrite: Boolean = false): Result<Unit>
}

class LocalGameStore(context: Context) : GameStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val profileFlow = MutableStateFlow<UserProfile?>(loadProfile())
    private val leaderboardFlow = MutableStateFlow(loadLeaderboard())

    override fun observeProfile(userId: String): Flow<UserProfile?> = profileFlow.asStateFlow()

    override suspend fun ensureProfileExists(userId: String, initialName: String): Result<UserProfile> {
        val existing = profileFlow.value
        if (existing != null) return Result.success(existing)
        val safeName = initialName.trim().take(30).ifBlank { "尖塔指挥官" }
        val fresh = UserProfile(
            id = userId,
            userId = userId,
            displayName = safeName,
            soulShards = 120L
        )
        saveProfile(fresh)
        profileFlow.value = fresh
        return Result.success(fresh)
    }

    override suspend fun updateProfileFields(userId: String, updates: Map<String, Any>): Result<Unit> {
        val current = profileFlow.value ?: UserProfile(id = userId, userId = userId, soulShards = 120L)
        val next = current.copy(
            displayName = (updates["displayName"] as? String)?.trim()?.take(30)?.ifBlank { current.displayName }
                ?: current.displayName,
            soulShards = updates["soulShards"].asLongOr(current.soulShards),
            selectedHeroId = (updates["selectedHeroId"] as? String) ?: current.selectedHeroId,
            selectedSkinId = (updates["selectedSkinId"] as? String) ?: current.selectedSkinId,
            selectedPetId = (updates["selectedPetId"] as? String) ?: current.selectedPetId,
            atkLevel = updates["atkLevel"].asLongOr(current.atkLevel),
            hpLevel = updates["hpLevel"].asLongOr(current.hpLevel),
            critLevel = updates["critLevel"].asLongOr(current.critLevel),
            energyLevel = updates["energyLevel"].asLongOr(current.energyLevel),
            greedLevel = updates["greedLevel"].asLongOr(current.greedLevel),
            unlockedHeroIds = updates["unlockedHeroIds"].asStringListOr(current.unlockedHeroIds),
            unlockedSkinIds = updates["unlockedSkinIds"].asStringListOr(current.unlockedSkinIds),
            unlockedPetIds = updates["unlockedPetIds"].asStringListOr(current.unlockedPetIds),
            unlockedAchievementIds = updates["unlockedAchievementIds"].asStringListOr(current.unlockedAchievementIds),
            bestEndlessFloor = updates["bestEndlessFloor"].asLongOr(current.bestEndlessFloor),
            bestScore = updates["bestScore"].asLongOr(current.bestScore),
            totalKills = updates["totalKills"].asLongOr(current.totalKills),
            totalRuns = updates["totalRuns"].asLongOr(current.totalRuns),
            totalSyntheses = updates["totalSyntheses"].asLongOr(current.totalSyntheses),
            targetFps = updates["targetFps"].asLongOr(current.targetFps)
        )
        saveProfile(next)
        profileFlow.value = next
        return Result.success(Unit)
    }

    override fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = leaderboardFlow.asStateFlow()

    override suspend fun submitLeaderboardRecord(
        playerName: String,
        heroId: String,
        skinId: String,
        mode: String,
        endlessFloor: Long,
        score: Long,
        kills: Long
    ): Result<Unit> {
        val safeName = playerName.trim().take(30).ifBlank { "尖塔指挥官" }
        val entry = LeaderboardEntry(
            id = "local_${System.currentTimeMillis()}",
            userId = profileFlow.value?.userId ?: "local_commander",
            playerName = safeName,
            heroId = heroId,
            skinId = skinId,
            mode = mode,
            endlessFloor = endlessFloor.coerceIn(1L, 9999L),
            score = score.coerceAtLeast(0L),
            kills = kills.coerceAtLeast(0L)
        )
        val merged = (leaderboardFlow.value + entry)
            .sortedWith(compareByDescending<LeaderboardEntry> { it.score }.thenByDescending { it.endlessFloor })
            .take(30)
        saveLeaderboard(merged)
        leaderboardFlow.value = merged
        return Result.success(Unit)
    }

    override fun observeOpenRooms(): Flow<List<CoopRoom>> = flowOf(emptyList())

    override fun observeRoom(roomId: String): Flow<CoopRoom?> = flowOf(null)

    override fun observeTeammateState(roomId: String, teammateUid: String): Flow<CoopPlayerState?> =
        flowOf(null)

    override suspend fun createCoopRoom(hostName: String, mode: String): Result<CoopRoom> =
        Result.failure(IllegalStateException(OFFLINE_COOP_MESSAGE))

    override suspend fun joinCoopRoom(room: CoopRoom): Result<Unit> =
        Result.failure(IllegalStateException(OFFLINE_COOP_MESSAGE))

    override suspend fun leaveCoopRoom(room: CoopRoom): Result<Unit> = Result.success(Unit)

    override suspend fun updateRoomState(roomId: String, status: String, floor: Long, seed: Long): Result<Unit> =
        Result.success(Unit)

    override suspend fun upsertPlayerState(roomId: String, state: CoopPlayerState, isFirstWrite: Boolean): Result<Unit> =
        Result.success(Unit)

    private fun saveProfile(p: UserProfile) {
        val obj = JSONObject().apply {
            put("id", p.id)
            put("userId", p.userId)
            put("displayName", p.displayName)
            put("soulShards", p.soulShards)
            put("selectedHeroId", p.selectedHeroId)
            put("selectedSkinId", p.selectedSkinId)
            put("selectedPetId", p.selectedPetId)
            put("atkLevel", p.atkLevel)
            put("hpLevel", p.hpLevel)
            put("critLevel", p.critLevel)
            put("energyLevel", p.energyLevel)
            put("greedLevel", p.greedLevel)
            put("unlockedHeroIds", JSONArray(p.unlockedHeroIds))
            put("unlockedSkinIds", JSONArray(p.unlockedSkinIds))
            put("unlockedPetIds", JSONArray(p.unlockedPetIds))
            put("unlockedAchievementIds", JSONArray(p.unlockedAchievementIds))
            put("bestEndlessFloor", p.bestEndlessFloor)
            put("bestScore", p.bestScore)
            put("totalKills", p.totalKills)
            put("totalRuns", p.totalRuns)
            put("totalSyntheses", p.totalSyntheses)
            put("targetFps", p.targetFps)
        }
        prefs.edit().putString(KEY_PROFILE, obj.toString()).apply()
    }

    private fun loadProfile(): UserProfile? {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            UserProfile(
                id = obj.optString("id", "local_commander"),
                userId = obj.optString("userId", "local_commander"),
                displayName = obj.optString("displayName", "尖塔指挥官"),
                soulShards = obj.optLong("soulShards", 120L),
                selectedHeroId = obj.optString("selectedHeroId", "iceya"),
                selectedSkinId = obj.optString("selectedSkinId", "iceya_default"),
                selectedPetId = obj.optString("selectedPetId", "pet_wisp"),
                atkLevel = obj.optLong("atkLevel", 0L),
                hpLevel = obj.optLong("hpLevel", 0L),
                critLevel = obj.optLong("critLevel", 0L),
                energyLevel = obj.optLong("energyLevel", 0L),
                greedLevel = obj.optLong("greedLevel", 0L),
                unlockedHeroIds = obj.optJSONArray("unlockedHeroIds").toStringList(listOf("iceya")),
                unlockedSkinIds = obj.optJSONArray("unlockedSkinIds").toStringList(listOf("iceya_default")),
                unlockedPetIds = obj.optJSONArray("unlockedPetIds").toStringList(listOf("pet_wisp")),
                unlockedAchievementIds = obj.optJSONArray("unlockedAchievementIds").toStringList(emptyList()),
                bestEndlessFloor = obj.optLong("bestEndlessFloor", 0L),
                bestScore = obj.optLong("bestScore", 0L),
                totalKills = obj.optLong("totalKills", 0L),
                totalRuns = obj.optLong("totalRuns", 0L),
                totalSyntheses = obj.optLong("totalSyntheses", 0L),
                targetFps = obj.optLong("targetFps", 120L)
            )
        }.getOrNull()
    }

    private fun saveLeaderboard(entries: List<LeaderboardEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("userId", e.userId)
                    put("playerName", e.playerName)
                    put("heroId", e.heroId)
                    put("skinId", e.skinId)
                    put("mode", e.mode)
                    put("endlessFloor", e.endlessFloor)
                    put("score", e.score)
                    put("kills", e.kills)
                }
            )
        }
        prefs.edit().putString(KEY_LEADERBOARD, arr.toString()).apply()
    }

    private fun loadLeaderboard(): List<LeaderboardEntry> {
        val raw = prefs.getString(KEY_LEADERBOARD, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    runCatching {
                        LeaderboardEntry(
                            id = obj.optString("id", "local_$i"),
                            userId = obj.optString("userId", "local_commander"),
                            playerName = obj.optString("playerName", "尖塔指挥官"),
                            heroId = obj.optString("heroId", "iceya"),
                            skinId = obj.optString("skinId", "iceya_default"),
                            mode = obj.optString("mode", "ENDLESS"),
                            endlessFloor = obj.optLong("endlessFloor", 1L),
                            score = obj.optLong("score", 0L),
                            kills = obj.optLong("kills", 0L)
                        )
                    }.getOrNull()?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun Any?.asLongOr(fallback: Long): Long = when (this) {
        is Number -> toLong()
        else -> fallback
    }

    private fun Any?.asStringListOr(fallback: List<String>): List<String> = when (this) {
        is List<*> -> mapNotNull { it as? String }
        else -> fallback
    }

    private fun JSONArray?.toStringList(fallback: List<String>): List<String> {
        if (this == null) return fallback
        return buildList {
            for (i in 0 until length()) {
                val value = optString(i)
                if (value.isNotEmpty()) add(value)
            }
        }.ifEmpty { fallback }
    }

    companion object {
        private const val PREFS_NAME = "spireblade_local_save"
        private const val KEY_PROFILE = "profile_json"
        private const val KEY_LEADERBOARD = "leaderboard_json"
        private const val OFFLINE_COOP_MESSAGE =
            "当前为本地存档模式，请直接使用下方局域网联机（Wi-Fi 热点/同路由均可）"
    }
}
