package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "尖塔行者",
    val soulShards: Long = 120L,
    val selectedHeroId: String = "iceya",
    val selectedSkinId: String = "iceya_default",
    val selectedPetId: String = "pet_wisp",
    val atkLevel: Long = 0L,
    val hpLevel: Long = 0L,
    val critLevel: Long = 0L,
    val energyLevel: Long = 0L,
    val greedLevel: Long = 0L,
    val unlockedHeroIds: List<String> = listOf("iceya"),
    val unlockedSkinIds: List<String> = listOf("iceya_default"),
    val unlockedPetIds: List<String> = listOf("pet_wisp"),
    val unlockedAchievementIds: List<String> = emptyList(),
    val bestEndlessFloor: Long = 0L,
    val bestScore: Long = 0L,
    val totalKills: Long = 0L,
    val totalRuns: Long = 0L,
    val totalSyntheses: Long = 0L,
    val targetFps: Long = 120L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerName: String = "尖塔行者",
    val heroId: String = "iceya",
    val skinId: String = "iceya_default",
    val mode: String = "ENDLESS",
    val endlessFloor: Long = 1L,
    val score: Long = 0L,
    val kills: Long = 0L,
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoopRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val roomCode: String = "",
    val status: String = "WAITING",
    val mode: String = "ENDLESS",
    val floor: Long = 1L,
    val seed: Long = 1000L,
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Long = 4L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoopPlayerState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val playerName: String = "",
    val heroId: String = "iceya",
    val skinId: String = "iceya_default",
    val x: Double = 0.0,
    val y: Double = 0.0,
    val aimAngle: Double = 0.0,
    val hp: Long = 100L,
    val maxHp: Long = 100L,
    val weaponName: String = "苍蓝脉冲刃",
    val firing: Boolean = false,
    val skillActive: Boolean = false,
    val kills: Long = 0L,
    val alive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
