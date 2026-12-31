package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.EquipmentStorageState
import com.example.data.PetProgressState
import com.example.data.SavedRunState
import com.example.data.UserProfile
import com.example.game.audio.CombatFeedbackManager
import com.example.game.catalog.EquipmentCatalog
import com.example.game.catalog.EventAndAchievementCatalog
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.SkinFxStyle
import com.example.game.catalog.WeaponCatalog
import com.example.game.engine.GameMode
import com.example.game.render.DisplayRefreshInfo
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.CrimsonMoon
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireBorder
import com.example.ui.theme.SpireSurface
import com.example.ui.theme.SpireSurfaceElevated
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

enum class LobbyTab(val label: String, val icon: ImageVector) {
    HEROES("角色", Icons.Default.Face),
    EQUIPMENT("装备", Icons.Default.Shield),
    TALENTS("天赋", Icons.Default.AutoAwesome),
    PETS("伙伴", Icons.Default.Pets),
    COOP("联机", Icons.Default.Groups),
    RANKING("榜单", Icons.Default.EmojiEvents),
    SETTINGS("设置", Icons.Default.Settings)
}

private val CampDockTabs = listOf(
    LobbyTab.HEROES,
    LobbyTab.EQUIPMENT,
    LobbyTab.TALENTS,
    LobbyTab.PETS,
    LobbyTab.COOP,
    LobbyTab.RANKING
)

@Composable
fun LobbyScreen(
    viewModel: MainViewModel,
    displayInfo: DisplayRefreshInfo,
    onApplyFps: (Int) -> Unit,
    onStartGame: (mode: GameMode, seed: Long) -> Unit,
    onResumeGame: (SavedRunState) -> Unit,
    onSignOut: (() -> Unit)? = null
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val openRoomsState by viewModel.openRoomsState.collectAsStateWithLifecycle()
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val lanRooms by viewModel.lanRooms.collectAsStateWithLifecycle()
    val lanStatus by viewModel.lanStatus.collectAsStateWithLifecycle()
    val isLanActive by viewModel.isLanActive.collectAsStateWithLifecycle()
    val localIp by viewModel.localIp.collectAsStateWithLifecycle()
    val toast by viewModel.statusToast.collectAsStateWithLifecycle()
    val controlSettings by viewModel.controlSettings.collectAsStateWithLifecycle()
    val savedRun by viewModel.savedRun.collectAsStateWithLifecycle()
    val equipmentState by viewModel.equipmentState.collectAsStateWithLifecycle()
    val petProgressState by viewModel.petProgressState.collectAsStateWithLifecycle()
    val celebrationEvent by viewModel.celebrationEvent.collectAsStateWithLifecycle()
    val claimedAchievementIds by viewModel.claimedAchievementIds.collectAsStateWithLifecycle()

    val lobbyContext = LocalContext.current
    remember(lobbyContext) { PixelSpriteAtlas.init(lobbyContext) }
    val lobbyAudio = remember(lobbyContext) { CombatFeedbackManager(lobbyContext) }
    DisposableEffect(lobbyAudio) {
        onDispose { lobbyAudio.release() }
    }
    LaunchedEffect(controlSettings.masterVolume, controlSettings.sfxVolume, controlSettings.hapticsEnabled) {
        lobbyAudio.masterVolume = controlSettings.masterVolume
        lobbyAudio.sfxVolume = controlSettings.sfxVolume
        lobbyAudio.sfxEnabled = controlSettings.masterVolume > 0.01f && controlSettings.sfxVolume > 0.01f
        lobbyAudio.hapticsEnabled = controlSettings.hapticsEnabled
    }
    LaunchedEffect(celebrationEvent?.id) {
        val ev = celebrationEvent ?: return@LaunchedEffect
        when (ev.kind) {
            CelebrationKind.UPGRADE -> lobbyAudio.onUpgradeSuccess()
            CelebrationKind.FORGE_SUCCESS -> lobbyAudio.onForgeSuccess(isMythic = false)
            CelebrationKind.FORGE_MYTHIC -> lobbyAudio.onForgeSuccess(isMythic = true)
            CelebrationKind.FORGE_FAIL -> lobbyAudio.onForgeFail()
            CelebrationKind.REROLL -> lobbyAudio.onAffixReroll(hasGodRoll = false)
            CelebrationKind.REROLL_GODROLL -> lobbyAudio.onAffixReroll(hasGodRoll = true)
            CelebrationKind.UNLOCK_OR_BUY -> lobbyAudio.onUnlockOrPurchase(isHighRarity = true)
        }
    }

    // null = full-bleed scenic Camp Home; non-null = full-width Camp Sub-Screen overlay
    var openPanel by remember { mutableStateOf<LobbyTab?>(null) }
    var selectedMode by remember { mutableStateOf(GameMode.ENDLESS) }
    var showKeybindEditor by remember { mutableStateOf(false) }

    BackHandler(enabled = showKeybindEditor || openPanel != null) {
        when {
            showKeybindEditor -> showKeybindEditor = false
            openPanel != null -> openPanel = null
        }
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2600L)
            viewModel.clearToast()
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_lobby_spire_bg_1798641223593)
    } else null

    Box(modifier = Modifier.fillMaxSize().background(SpireVoid)) {
        // Full-bleed atmospheric Spire Camp painting
        AsyncImage(
            model = R.drawable.img_lobby_spire_bg_1798641223593,
            contentDescription = "尖塔营地背景",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Edge vignette keeping the camp center luminous and edges readable
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xBB090714),
                        0.28f to Color(0x450B091A),
                        0.68f to Color(0x550B091A),
                        1.0f to Color(0xE8070510)
                    )
                )
        )

        when (val st = profileState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = AmberGold)
                        Text("正在读取存档…", color = TextSecondary)
                    }
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(st.message, color = CrimsonMoon, style = MaterialTheme.typography.titleMedium)
                }
            }
            is UiState.Success -> {
                val profile = st.data
                LaunchedEffect(profile.targetFps) {
                    onApplyFps(profile.targetFps.toInt())
                }

                val claimableAchCount = remember(profile, claimedAchievementIds) {
                    EventAndAchievementCatalog.achievements.count { ach ->
                        ach.id !in claimedAchievementIds && viewModel.isAchievementConditionMet(profile, ach)
                    }
                }

                // Scenic Full-Bleed Camp Home View
                CampHomeScene(
                    profile = profile,
                    equipmentState = equipmentState,
                    petProgressState = petProgressState,
                    selectedMode = selectedMode,
                    savedRun = savedRun,
                    claimableAchCount = claimableAchCount,
                    onCycleHero = { delta ->
                        val unlocked = HeroCatalog.heroes.filter { it.id in profile.unlockedHeroIds }
                        if (unlocked.size > 1) {
                            val curIdx = unlocked.indexOfFirst { it.id == profile.selectedHeroId }.coerceAtLeast(0)
                            val nextHero = unlocked[(curIdx + delta + unlocked.size) % unlocked.size]
                            viewModel.selectOrUnlockHero(nextHero.id)
                        }
                    },
                    onOpenPanel = { tab -> openPanel = tab },
                    onSelectMode = { selectedMode = it },
                    onLaunch = { onStartGame(selectedMode, System.currentTimeMillis()) },
                    onResumeRun = { saved -> onResumeGame(saved) },
                    onDiscardSave = { viewModel.clearSavedRun() }
                )

                // Full-Width Sub-Screen Overlay when inspecting Camp Modules
                val currentPanel = openPanel
                if (currentPanel != null) {
                    CampSubScreenOverlay(
                        profile = profile,
                        activeTab = currentPanel,
                        claimableAchCount = claimableAchCount,
                        onSelectTab = { openPanel = it },
                        onClose = { openPanel = null }
                    ) {
                        when (currentPanel) {
                            LobbyTab.HEROES -> HeroAndSkinPanel(
                                profile = profile,
                                onSelectHero = { viewModel.selectOrUnlockHero(it) },
                                onSelectSkin = { viewModel.selectOrUnlockSkin(it) }
                            )
                            LobbyTab.EQUIPMENT -> EquipmentPanel(
                                profile = profile,
                                equipmentState = equipmentState,
                                viewModel = viewModel
                            )
                            LobbyTab.TALENTS -> MetaTalentPanel(
                                profile = profile,
                                controlSettings = controlSettings,
                                viewModel = viewModel
                            )
                            LobbyTab.PETS -> PetSanctuaryPanel(
                                profile = profile,
                                petProgress = petProgressState,
                                onSelectPet = { viewModel.selectOrUnlockPet(it) },
                                onUpgradePet = { viewModel.upgradePet(it) },
                                onSelectPetSkin = { viewModel.selectOrUnlockPetSkin(it) }
                            )
                            LobbyTab.COOP -> CoopHubPanel(
                                currentUid = viewModel.currentUserId,
                                activeRoom = activeRoom,
                                openRoomsState = openRoomsState,
                                lanRooms = lanRooms,
                                lanStatus = lanStatus,
                                isLanActive = isLanActive,
                                localIp = localIp,
                                onCreateOnline = { viewModel.createOnlineRoom(it) },
                                onJoinOnline = { viewModel.joinOnlineRoom(it) },
                                onStartOnline = { room ->
                                    if (room.hostUid == viewModel.currentUserId) {
                                        viewModel.startOnlineRoomMatch()
                                    }
                                    onStartGame(GameMode.COOP, room.seed)
                                },
                                onLeaveOnline = { viewModel.leaveOnlineRoom() },
                                onHostLan = { viewModel.hostLanRoom(it) },
                                onJoinLan = { ip, knownSeed, knownMode ->
                                    viewModel.joinLanRoom(ip, knownSeed, knownMode) { resolvedSeed ->
                                        onStartGame(GameMode.COOP, resolvedSeed)
                                    }
                                },
                                onStopLan = { viewModel.stopLanSession() },
                                onLaunchLanMatch = {
                                    onStartGame(GameMode.COOP, viewModel.currentLanSeed())
                                }
                            )
                            LobbyTab.RANKING -> AchievementAndLeaderboardPanel(
                                profile = profile,
                                leaderboardState = leaderboardState,
                                claimedAchievementIds = claimedAchievementIds,
                                isConditionMet = { ach -> viewModel.isAchievementConditionMet(profile, ach) },
                                onClaimAchievement = { viewModel.claimAchievementReward(it) },
                                onClaimAllAchievements = { viewModel.claimAllAchievementRewards() }
                            )
                            LobbyTab.SETTINGS -> SettingsPanel(
                                profile = profile,
                                displayInfo = displayInfo,
                                controlSettings = controlSettings,
                                onSelectTargetFps = { fps ->
                                    onApplyFps(fps)
                                    viewModel.updateTargetFps(fps)
                                },
                                onUpdateControlSettings = { viewModel.updateControlSettings(it) },
                                onOpenKeybindEditor = { showKeybindEditor = true },
                                onImportCustomBossBgm = { viewModel.addCustomBossBgmTracks(it) },
                                onRemoveCustomBossBgm = { viewModel.removeCustomBossBgmTrack(it) },
                                onUpdateDisplayName = { viewModel.updateDisplayName(it) },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }

        if (showKeybindEditor) {
            KeybindEditorModal(
                settings = controlSettings,
                onUpdateSettings = { viewModel.updateControlSettings(it) },
                onResetKeybinds = { viewModel.resetKeybinds() },
                onDismiss = { showKeybindEditor = false }
            )
        }

        if (toast != null) {
            Surface(
                color = Color(0xF0151128),
                border = BorderStroke(1.5.dp, AmberGold),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = toast ?: "",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberGold,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        UiCelebrationOverlay(
            event = celebrationEvent,
            onFinished = { viewModel.clearCelebrationEvent() }
        )
    }
}

@Composable
private fun CampHomeScene(
    profile: UserProfile,
    equipmentState: EquipmentStorageState,
    petProgressState: PetProgressState,
    selectedMode: GameMode,
    savedRun: SavedRunState?,
    claimableAchCount: Int,
    onCycleHero: (Int) -> Unit,
    onOpenPanel: (LobbyTab) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onLaunch: () -> Unit,
    onResumeRun: (SavedRunState) -> Unit,
    onDiscardSave: () -> Unit
) {
    val hero = HeroCatalog.heroById(profile.selectedHeroId)
    val skin = HeroCatalog.skinById(profile.selectedSkinId)
    val pet = HeroCatalog.petById(profile.selectedPetId)
    val petLevel = petProgressState.levelOf(pet.id)
    val petSkinId = petProgressState.equippedSkinIdFor(pet.id)
    val petSkin = HeroCatalog.petSkinById(petSkinId)
    val signatureWeapon = remember(hero.startingWeaponId) { WeaponCatalog.templateById(hero.startingWeaponId) }

    val heroBitmap = remember(hero.id, skin.id) { PixelSpriteAtlas.heroineSprite(hero.id, skin.id) }
    val petBitmap = remember(pet.id, petSkinId) { PixelSpriteAtlas.petSprite(pet, petSkinId) }
    val sigWeaponBitmap = remember(signatureWeapon.id) { PixelSpriteAtlas.weaponSprite(signatureWeapon) }
    val shardIcon = remember { PixelSpriteAtlas.hudIcon("shard") }
    val heartIcon = remember { PixelSpriteAtlas.hudIcon("heart") }
    val shieldIcon = remember { PixelSpriteAtlas.hudIcon("shield") }
    val lockIcon = remember { PixelSpriteAtlas.hudIcon("lock") }

    val gearTotals = remember(equipmentState.equippedBySlot, equipmentState.stash) {
        EquipmentCatalog.aggregateTotals(equipmentState.equippedItems())
    }
    val totalHp = hero.baseHp + (profile.hpLevel * 15).toInt() + gearTotals.bonusHp
    val totalShield = hero.baseShield + (profile.hpLevel * 8).toInt() + gearTotals.bonusShield
    val totalSpeed = (hero.moveSpeed * (1f + profile.critLevel * 0.02f + gearTotals.moveSpeedPct / 100f)).toInt()
    val totalCrit = ((hero.baseCritRate + profile.critLevel * 0.025f + gearTotals.critRatePct / 100f) * 100f).toInt()
    val unlockedHeroCount = profile.unlockedHeroIds.size

    // Subtle camp idle bobbing animation for Heroine & floating Pet
    val idleTransition = rememberInfiniteTransition(label = "camp_idle")
    val heroBob by idleTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hero_bob"
    )
    val petBob by idleTransition.animateFloat(
        initialValue = 5f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pet_bob"
    )
    val fxOrbit by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fx_orbit"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // 1. TOP-LEFT: Clean Player Crest (Avatar + Name + Best Record)
        Surface(
            onClick = { onOpenPanel(LobbyTab.HEROES) },
            color = Color(0xC8120F24),
            border = BorderStroke(1.3.dp, skin.accentColor.copy(alpha = 0.72f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.radialGradient(listOf(skin.accentColor.copy(alpha = 0.35f), SpireVoid))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = heroBitmap,
                        contentDescription = hero.name,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.Medium,
                        modifier = Modifier.fillMaxSize().padding(1.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = profile.displayName.ifBlank { "尖塔勇者" },
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "最高 F${profile.bestEndlessFloor}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. TOP-RIGHT: Minimal Currency Strip (Pixel Shard + Claimable Achievement shortcut + Settings)
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (claimableAchCount > 0) {
                Surface(
                    onClick = { onOpenPanel(LobbyTab.RANKING) },
                    color = AmberGold.copy(alpha = 0.22f),
                    border = BorderStroke(1.3.dp, AmberGold),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "待领成就",
                            tint = AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "成就+$claimableAchCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGold,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            Surface(
                color = Color(0xCC15102B),
                border = BorderStroke(1.2.dp, ArcaneViolet.copy(alpha = 0.78f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Image(
                        bitmap = shardIcon,
                        contentDescription = "魂晶",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${profile.soulShards}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFFE4C6FF),
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Surface(
                color = Color(0xCC120F24),
                border = BorderStroke(1.2.dp, SpireBorder),
                shape = RoundedCornerShape(10.dp)
            ) {
                IconButton(
                    onClick = { onOpenPanel(LobbyTab.SETTINGS) },
                    modifier = Modifier.testTag("lobby_tab_settings")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "设置",
                        tint = TextPrimary
                    )
                }
            }
        }

        // 3. CENTER-LEFT UNBOXED HEROINE + PET CAMP SHOWCASE (floating cleanly over the camp floor!)
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp, bottom = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Left Hero Cycle Arrow
            if (unlockedHeroCount > 1) {
                Surface(
                    color = Color(0x99120F24),
                    border = BorderStroke(1.dp, SpireBorder),
                    shape = CircleShape
                ) {
                    IconButton(
                        onClick = { onCycleHero(-1) },
                        modifier = Modifier.testTag("camp_prev_hero_button")
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "上一位角色", tint = TextPrimary)
                    }
                }
            }

            // Heroine + Hovering Pet Pedestal Stage
            Box(
                modifier = Modifier.size(width = 248.dp, height = 244.dp),
                contentAlignment = Alignment.Center
            ) {
                // Glowing runic ground shadow disc
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                        .size(width = 186.dp, height = 38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    skin.accentColor.copy(alpha = 0.52f),
                                    skin.accentColor.copy(alpha = 0.16f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Live ambient FX ring/particles for [传说]/[神话] hero skins & evolved pets on Camp Showcase
                if (skin.fxStyle != SkinFxStyle.NONE || petSkin.fxStyle != SkinFxStyle.NONE || petLevel >= 5) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val hcx = size.width * 0.44f
                        val hcy = size.height * 0.48f + heroBob
                        if (skin.fxStyle != SkinFxStyle.NONE) {
                            drawCircle(
                                color = skin.accentColor.copy(alpha = 0.36f),
                                radius = size.minDimension * 0.36f,
                                center = Offset(hcx, hcy - 10f),
                                style = Stroke(width = 2.5f)
                            )
                            for (i in 0 until 6) {
                                val ang = fxOrbit + i * (PI.toFloat() / 3f)
                                val rx = cos(ang) * size.minDimension * 0.40f
                                val ry = sin(ang) * size.minDimension * 0.24f
                                drawCircle(
                                    color = skin.accentColor.copy(alpha = 0.85f),
                                    radius = if (i % 2 == 0) 4.2f else 2.8f,
                                    center = Offset(hcx + rx, hcy + ry)
                                )
                            }
                        }
                        if (petSkin.fxStyle != SkinFxStyle.NONE || petLevel >= 5) {
                            val pcx = size.width - 37.dp.toPx()
                            val pcy = 53.dp.toPx() + petBob
                            val pCol = if (petSkin.fxStyle != SkinFxStyle.NONE) petSkin.accentColor else pet.accentColor
                            drawCircle(
                                color = pCol.copy(alpha = 0.42f),
                                radius = 34.dp.toPx(),
                                center = Offset(pcx, pcy),
                                style = Stroke(width = 2f)
                            )
                        }
                    }
                }

                // Large unboxed Soul-Knight-grade high-res anime heroine showcase
                Image(
                    bitmap = heroBitmap,
                    contentDescription = hero.name,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier
                        .size(232.dp)
                        .offset(x = (-12).dp, y = heroBob.dp)
                )

                // Hovering anime-girl companion pet
                Image(
                    bitmap = petBitmap,
                    contentDescription = pet.name,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 20.dp, end = 4.dp)
                        .size(66.dp)
                        .offset(y = petBob.dp)
                )
            }

            // Right Hero Cycle Arrow
            if (unlockedHeroCount > 1) {
                Surface(
                    color = Color(0x99120F24),
                    border = BorderStroke(1.dp, SpireBorder),
                    shape = CircleShape
                ) {
                    IconButton(
                        onClick = { onCycleHero(1) },
                        modifier = Modifier.testTag("camp_next_hero_button")
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "下一位角色", tint = TextPrimary)
                    }
                }
            }

            // Floating Hero Identity, Exclusive Signature Weapon Badge & Compact Pixel Stats (no boxy card!)
            Column(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.width(238.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = hero.name,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            shadow = Shadow(
                                color = Color.Black,
                                offset = Offset(2f, 2f),
                                blurRadius = 8f
                            )
                        ),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                    Surface(
                        color = skin.accentColor.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, skin.accentColor.copy(alpha = 0.8f)),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = skin.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = skin.accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                // Signature weapon showcase pill
                Surface(
                    onClick = { onOpenPanel(LobbyTab.HEROES) },
                    color = Color(0xB8141026),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(9.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Image(
                            bitmap = sigWeaponBitmap,
                            contentDescription = signatureWeapon.name,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(26.dp)
                        )
                        Image(
                            bitmap = lockIcon,
                            contentDescription = "专属",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "专属 ${signatureWeapon.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Crisp 4-stat compact translucent pills with pixel icons
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CampStatPill(
                        iconBitmap = heartIcon,
                        label = "$totalHp",
                        color = CrimsonMoon
                    )
                    CampStatPill(
                        iconBitmap = shieldIcon,
                        label = "$totalShield",
                        color = AmberGold
                    )
                    CampTextStatPill("速", "$totalSpeed", EmeraldVital)
                    CampTextStatPill("暴", "$totalCrit%", CyberCyan)
                }

                // Companion subtle caption
                Text(
                    text = "伙伴 ${pet.name} Lv.$petLevel  ${HeroCatalog.petPassiveSummary(pet, petLevel)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        shadow = Shadow(color = Color.Black, offset = Offset(1f, 1f), blurRadius = 4f)
                    ),
                    color = Color(0xFFD6F7E7),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 4. BOTTOM-LEFT: Commercial Game Function Dock (opens full-width panels)
        Row(
            modifier = Modifier.align(Alignment.BottomStart),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampDockTabs.forEach { tab ->
                val showDot = tab == LobbyTab.RANKING && claimableAchCount > 0
                Surface(
                    onClick = { onOpenPanel(tab) },
                    color = Color(0xD4141028),
                    border = BorderStroke(
                        width = 1.2.dp,
                        color = if (showDot) AmberGold else Color(0xFF473C6B)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("lobby_tab_${tab.name.lowercase()}")
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (showDot) AmberGold else Color(0xFFE6E0F8),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showDot) AmberGold else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (showDot) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 6.dp, y = (-2).dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(CrimsonMoon)
                            )
                        }
                    }
                }
            }
        }

        // 5. BOTTOM-RIGHT: Mode Switch + Optional Resume Run + Bold Primary Play Button
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(256.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (savedRun != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onResumeRun(savedRun) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldVital, contentColor = SpireVoid),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("resume_saved_run_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = "继续存档", modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "继续 F${savedRun.floor} (${savedRun.ownedRelicIds.size}增益)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = Color(0xDC120F22),
                        border = BorderStroke(1.2.dp, CrimsonMoon.copy(alpha = 0.75f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        IconButton(
                            onClick = onDiscardSave,
                            modifier = Modifier.testTag("discard_saved_run_button")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "删除存档",
                                tint = CrimsonMoon
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ModeChip(
                    label = "无尽深渊",
                    selected = selectedMode == GameMode.ENDLESS,
                    accent = CrimsonMoon,
                    tag = "mode_endless",
                    onClick = { onSelectMode(GameMode.ENDLESS) },
                    modifier = Modifier.weight(1f)
                )
                ModeChip(
                    label = "尖塔闯关",
                    selected = selectedMode == GameMode.CAMPAIGN,
                    accent = CyberCyan,
                    tag = "mode_campaign",
                    onClick = { onSelectMode(GameMode.CAMPAIGN) },
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = onLaunch,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonMoon, contentColor = Color.White),
                border = BorderStroke(1.8.dp, Color(0xFFFFA8BE)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_game_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "出发", modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (selectedMode == GameMode.ENDLESS) "进入深渊" else "出发闯关",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
private fun CampSubScreenOverlay(
    profile: UserProfile,
    activeTab: LobbyTab,
    claimableAchCount: Int,
    onSelectTab: (LobbyTab) -> Unit,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    val shardIcon = remember { PixelSpriteAtlas.hudIcon("shard") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE8080612))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Clean Full-Width Header with Back-to-Camp + Tab Strip + Soul Shard Balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onClose,
                    color = SpireSurfaceElevated,
                    border = BorderStroke(1.2.dp, AmberGold.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("lobby_back_to_camp")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回营地",
                            tint = AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "营地",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberGold,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LobbyTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        val showDot = tab == LobbyTab.RANKING && claimableAchCount > 0 && !selected
                        Surface(
                            onClick = { onSelectTab(tab) },
                            color = if (selected) AmberGold else SpireSurface.copy(alpha = 0.92f),
                            border = BorderStroke(1.3.dp, if (selected) Color(0xFFFFE58F) else SpireBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("overlay_tab_${tab.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) SpireVoid else if (showDot) AmberGold else TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) SpireVoid else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = Color(0xCC1A1335),
                    border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Image(
                            bitmap = shardIcon,
                            contentDescription = "魂晶",
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${profile.soulShards}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFE4C6FF),
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            // Full-Width Panel Container (zero cramped side-by-side squeezing!)
            Surface(
                color = SpireSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.4.dp, Color(0xFF3E3360)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun CampStatPill(
    iconBitmap: androidx.compose.ui.graphics.ImageBitmap,
    label: String,
    color: Color
) {
    Surface(
        color = Color(0xBE120F24),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(7.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Image(
                bitmap = iconBitmap,
                contentDescription = label,
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun CampTextStatPill(prefix: String, value: String, color: Color) {
    Surface(
        color = Color(0xBE120F24),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(7.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = prefix,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) accent.copy(alpha = 0.26f) else Color(0xCC120F24),
        border = BorderStroke(1.4.dp, if (selected) accent else SpireBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.height(48.dp).testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) accent else TextSecondary,
                fontWeight = if (selected) FontWeight.Black else FontWeight.Medium
            )
        }
    }
}
