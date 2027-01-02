package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : GameStore {

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("请先使用 Google 账号登录")
    }

    private fun sanitizeName(raw: String): String {
        val trimmed = raw.trim().take(30)
        return if (trimmed.isEmpty()) "尖塔行者" else trimmed
    }

    override fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureProfileExists(userId: String, initialName: String): Result<UserProfile> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "账号状态已变更，拒绝跨用户写入" }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, userId = uid)
                return Result.success(existing)
            }
            val safeName = sanitizeName(initialName)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "soulShards" to 120L,
                "selectedHeroId" to "iceya",
                "selectedSkinId" to "iceya_default",
                "selectedPetId" to "pet_wisp",
                "atkLevel" to 0L,
                "hpLevel" to 0L,
                "critLevel" to 0L,
                "energyLevel" to 0L,
                "greedLevel" to 0L,
                "unlockedHeroIds" to listOf("iceya"),
                "unlockedSkinIds" to listOf("iceya_default"),
                "unlockedPetIds" to listOf("pet_wisp"),
                "unlockedAchievementIds" to emptyList<String>(),
                "bestEndlessFloor" to 0L,
                "bestScore" to 0L,
                "totalKills" to 0L,
                "totalRuns" to 0L,
                "totalSyntheses" to 0L,
                "targetFps" to 120L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(UserProfile(id = uid, userId = uid, displayName = safeName, soulShards = 120L))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfileFields(userId: String, updates: Map<String, Any>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "账号状态已变更" }
            val payload = updates.toMutableMap().apply {
                val heroVal = this["selectedHeroId"]
                if (heroVal is String && heroVal !in listOf("iceya", "lumina", "nova", "lilith")) {
                    remove("selectedHeroId")
                }
                val skinsVal = this["unlockedSkinIds"]
                if (skinsVal is List<*>) {
                    this["unlockedSkinIds"] = skinsVal.take(30)
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("visibility", "public")
                .limit(200)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<LeaderboardEntry> { it.score }.thenByDescending { it.endlessFloor })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun submitLeaderboardRecord(
        playerName: String,
        heroId: String,
        skinId: String,
        mode: String,
        endlessFloor: Long,
        score: Long,
        kills: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("未登录"))
        val path = "leaderboard/$uid"
        return try {
            val docRef = db.collection("leaderboard").document(uid)
            val snap = docRef.get().await()
            val safeFloor = endlessFloor.coerceIn(1L, 9999L)
            val safeScore = score.coerceIn(0L, 1_000_000_000L)
            val safeKills = kills.coerceIn(0L, 10_000_000L)
            val safeName = sanitizeName(playerName)
            val safeMode = if (mode in listOf("CAMPAIGN", "ENDLESS", "COOP")) mode else "ENDLESS"
            val safeHero = if (heroId in listOf("iceya", "lumina", "nova", "lilith")) heroId else "iceya"

            if (snap.exists()) {
                val oldScore = snap.getLong("score") ?: 0L
                val oldFloor = snap.getLong("endlessFloor") ?: 0L
                if (safeScore >= oldScore || safeFloor > oldFloor) {
                    docRef.update(
                        mapOf(
                            "playerName" to safeName,
                            "heroId" to safeHero,
                            "skinId" to skinId.take(40).ifBlank { "${safeHero}_default" },
                            "mode" to safeMode,
                            "endlessFloor" to maxOf(safeFloor, oldFloor),
                            "score" to maxOf(safeScore, oldScore),
                            "kills" to safeKills,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "playerName" to safeName,
                        "heroId" to safeHero,
                        "skinId" to skinId.take(40).ifBlank { "${safeHero}_default" },
                        "mode" to safeMode,
                        "endlessFloor" to safeFloor,
                        "score" to safeScore,
                        "kills" to safeKills,
                        "visibility" to "public",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override fun observeOpenRooms(): Flow<List<CoopRoom>> = flow {
        val uid = requireUserId()
        val path = "coop_rooms"
        emitAll(
            db.collection("coop_rooms")
                .whereEqualTo("status", "WAITING")
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CoopRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeRoom(roomId: String): Flow<CoopRoom?> = flow {
        val uid = requireUserId()
        val path = "coop_rooms/$roomId"
        emitAll(
            db.collection("coop_rooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            CoopRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeTeammateState(roomId: String, teammateUid: String): Flow<CoopPlayerState?> = flow {
        val uid = requireUserId()
        val path = "coop_rooms/$roomId/players/$teammateUid"
        emitAll(
            db.collection("coop_rooms").document(roomId)
                .collection("players").document(teammateUid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            CoopPlayerState::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createCoopRoom(hostName: String, mode: String): Result<CoopRoom> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("未登录"))
        val codeChars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = buildString {
            append("SP")
            repeat(4) { append(codeChars[Random.nextInt(codeChars.length)]) }
        }
        val roomId = "room_${code}_${System.currentTimeMillis() % 100000}"
        val path = "coop_rooms/$roomId"
        return try {
            val safeMode = if (mode == "CAMPAIGN") "CAMPAIGN" else "ENDLESS"
            val seed = Random.nextInt(1000, 9999999).toLong()
            val payload = mapOf(
                "hostUid" to uid,
                "hostName" to sanitizeName(hostName),
                "roomCode" to code,
                "status" to "WAITING",
                "mode" to safeMode,
                "floor" to 1L,
                "seed" to seed,
                "memberUids" to listOf(uid),
                "maxPlayers" to 4L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("coop_rooms").document(roomId).set(payload).await()
            Result.success(
                CoopRoom(
                    id = roomId,
                    hostUid = uid,
                    hostName = sanitizeName(hostName),
                    roomCode = code,
                    status = "WAITING",
                    mode = safeMode,
                    floor = 1L,
                    seed = seed,
                    memberUids = listOf(uid),
                    maxPlayers = 4L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun joinCoopRoom(room: CoopRoom): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("未登录"))
        val path = "coop_rooms/${room.id}"
        return try {
            if (room.status != "WAITING") return Result.failure(IllegalStateException("房间已开始或已结束"))
            if (uid in room.memberUids) return Result.success(Unit)
            if (room.memberUids.size >= room.maxPlayers) return Result.failure(IllegalStateException("房间人数已满"))
            db.collection("coop_rooms").document(room.id)
                .update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun leaveCoopRoom(room: CoopRoom): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("未登录"))
        val path = "coop_rooms/${room.id}"
        return try {
            if (room.status == "FINISHED") return Result.success(Unit)
            val docRef = db.collection("coop_rooms").document(room.id)
            runCatching {
                docRef.collection("players").document(uid).delete().await()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                if (err is Exception) handleFirestoreError(err, OperationType.DELETE, "$path/players/$uid")
            }
            if (room.hostUid == uid) {
                docRef.update(
                    mapOf(
                        "status" to "FINISHED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (uid in room.memberUids) {
                docRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateRoomState(roomId: String, status: String, floor: Long, seed: Long): Result<Unit> {
        val path = "coop_rooms/$roomId"
        return try {
            requireUserId()
            db.collection("coop_rooms").document(roomId)
                .update(
                    mapOf(
                        "status" to status,
                        "floor" to floor.coerceIn(1L, 9999L),
                        "seed" to seed.coerceIn(0L, 2_147_483_647L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun upsertPlayerState(roomId: String, state: CoopPlayerState, isFirstWrite: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("未登录"))
        val path = "coop_rooms/$roomId/players/$uid"
        return try {
            val docRef = db.collection("coop_rooms").document(roomId)
                .collection("players").document(uid)
            val safeHero = if (state.heroId in listOf("iceya", "lumina", "nova", "lilith")) state.heroId else "iceya"
            val baseMap = mutableMapOf<String, Any>(
                "playerName" to sanitizeName(state.playerName),
                "heroId" to safeHero,
                "skinId" to state.skinId.take(40).ifBlank { "${safeHero}_default" },
                "x" to state.x.coerceIn(-10000.0, 10000.0),
                "y" to state.y.coerceIn(-10000.0, 10000.0),
                "aimAngle" to state.aimAngle.coerceIn(-10.0, 10.0),
                "hp" to state.hp.coerceIn(0L, 100000L),
                "maxHp" to state.maxHp.coerceIn(1L, 100000L),
                "weaponName" to state.weaponName.take(50).ifBlank { "苍蓝脉冲刃" },
                "firing" to state.firing,
                "skillActive" to state.skillActive,
                "kills" to state.kills.coerceIn(0L, 1_000_000L),
                "alive" to state.alive,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.update(baseMap).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    baseMap["userId"] = uid
                    baseMap["createdAt"] = FieldValue.serverTimestamp()
                    docRef.set(baseMap).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
