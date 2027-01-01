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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.EquipmentStorageState
import com.example.data.PetProgressState
import com.example.data.SavedRunState
import com.example.data.UserProfile
import com.example.game.audio.BgmMode
import com.example.game.audio.BossBgmPlayer
import com.example.game.audio.CombatFeedbackManager
import com.example.game.catalog.EquipmentCatalog
import com.example.game.catalog.EventAndAchievementCatalog
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.PetAbilityType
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
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

enum class LobbyTab(val label: String, val icon: ImageVector) {
    HEROES("角色", Icons.Default.Face),
    SKILLS("技能", Icons.AutoMirrored.Filled.MenuBook),
    EQUIPMENT("装备", Icons.Default.Shield),
    TALENTS("天赋", Icons.Default.AutoAwesome),
    PETS("伙伴", Icons.Default.Pets),
    COOP("联机", Icons.Default.Groups),
    RANKING("榜单", Icons.Default.EmojiEvents),
    SETTINGS("设置", Icons.Default.Settings)
}

private val CampDockTabs = listOf(
    LobbyTab.HEROES,
    LobbyTab.SKILLS,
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
    val skillProgressState by viewModel.skillProgressState.collectAsStateWithLifecycle()
    val celebrationEvent by viewModel.celebrationEvent.collectAsStateWithLifecycle()
    val claimedAchievementIds by viewModel.claimedAchievementIds.collectAsStateWithLifecycle()

    val lobbyContext = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    remember(lobbyContext) { PixelSpriteAtlas.init(lobbyContext) }
    val lobbyAudio = remember(lobbyContext) { CombatFeedbackManager(lobbyContext) }
    val lobbyBgm = remember(lobbyContext) { BossBgmPlayer(lobbyContext) }
    var lobbyBgmTitle by remember { mutableStateOf("星夜营火") }
    DisposableEffect(lifecycleOwner, lobbyAudio, lobbyBgm) {
        lobbyBgm.playMode(BgmMode.LOBBY_CASUAL)
        lobbyBgmTitle = lobbyBgm.currentTrackTitle ?: "星夜营火"
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                lobbyBgm.pauseBgm()
                lobbyAudio.stopAll()
            } else if (event == Lifecycle.Event.ON_RESUME) {
                lobbyAudio.resumeAudio()
                lobbyBgm.resumeBgm()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            lobbyBgm.release()
            lobbyAudio.release()
        }
    }
    LaunchedEffect(controlSettings.masterVolume, controlSettings.sfxVolume, controlSettings.bgmVolume, controlSettings.hapticsEnabled) {
        lobbyAudio.masterVolume = controlSettings.masterVolume
        lobbyAudio.sfxVolume = controlSettings.sfxVolume
        lobbyAudio.sfxEnabled = controlSettings.masterVolume > 0.01f && controlSettings.sfxVolume > 0.01f
        lobbyAudio.hapticsEnabled = controlSettings.hapticsEnabled
        lobbyBgm.updateVolume(controlSettings.masterVolume, controlSettings.bgmVolume)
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

    CompositionLocalProvider(LocalUiFeedback provides lobbyAudio) {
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
                LaunchedEffect(profile.targetFps, controlSettings.powerSaveMode) {
                    onApplyFps(if (controlSettings.powerSaveMode) 60 else profile.targetFps.toInt())
                }

                val claimableAchCount = remember(profile, claimedAchievementIds, controlSettings.bagLevel, equipmentState.stash.size) {
                    EventAndAchievementCatalog.achievements.count { ach ->
                        ach.id !in claimedAchievementIds &&
                            (ach.id in profile.unlockedAchievementIds || viewModel.isAchievementConditionMet(profile, ach))
                    }
                }

                val currentPanel = openPanel
                if (currentPanel == null) {
                    // Scenic Full-Bleed Camp Home View (unmounted while an overlay is open to eliminate hidden recomposition & touch-through)
                    CampHomeScene(
                        profile = profile,
                        equipmentState = equipmentState,
                        petProgressState = petProgressState,
                        selectedMode = selectedMode,
                        savedRun = savedRun,
                        claimableAchCount = claimableAchCount,
                        bgmTitle = lobbyBgmTitle,
                        onCycleBgm = {
                            lobbyAudio.onUiClick("tab")
                            lobbyBgm.nextTrack()
                            lobbyBgmTitle = lobbyBgm.currentTrackTitle ?: "星夜营火"
                        },
                        onCycleHero = { delta ->
                            val unlocked = HeroCatalog.heroes.filter { it.id in profile.unlockedHeroIds }
                            if (unlocked.size > 1) {
                                val curIdx = unlocked.indexOfFirst { it.id == profile.selectedHeroId }.coerceAtLeast(0)
                                val nextHero = unlocked[(curIdx + delta + unlocked.size) % unlocked.size]
                                viewModel.selectOrUnlockHero(nextHero.id)
                            }
                        },
                        onOpenPanel = { tab ->
                            lobbyAudio.onUiClick("tab")
                            openPanel = tab
                        },
                        onSelectMode = {
                            lobbyAudio.onUiClick("tab")
                            selectedMode = it
                        },
                        onLaunch = { onStartGame(selectedMode, System.currentTimeMillis()) },
                        onResumeRun = { saved -> onResumeGame(saved) },
                        onDiscardSave = { viewModel.clearSavedRun() }
                    )
                } else {
                    // Full-Width Sub-Screen Overlay when inspecting Camp Modules
                    CampSubScreenOverlay(
                        profile = profile,
                        activeTab = currentPanel,
                        claimableAchCount = claimableAchCount,
                        onSelectTab = {
                            lobbyAudio.onUiClick("tab")
                            openPanel = it
                        },
                        onClose = { openPanel = null }
                    ) {
                        when (currentPanel) {
                            LobbyTab.HEROES -> HeroAndSkinPanel(
                                profile = profile,
                                onSelectHero = { viewModel.selectOrUnlockHero(it) },
                                onSelectSkin = { viewModel.selectOrUnlockSkin(it) }
                            )
                            LobbyTab.SKILLS -> SkillLoadoutPanel(
                                profile = profile,
                                skillProgress = skillProgressState,
                                onEquipSkill = { heroId, skillId -> viewModel.equipHeroSkill(heroId, skillId) }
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
                                    val mappedMode = if (room.mode == GameMode.CAMPAIGN.cloudValue) GameMode.CAMPAIGN else GameMode.COOP
                                    onStartGame(mappedMode, room.seed)
                                },
                                onLeaveOnline = { viewModel.leaveOnlineRoom() },
                                onHostLan = { viewModel.hostLanRoom(it) },
                                onJoinLan = { ip, knownSeed, knownMode ->
                                    viewModel.joinLanRoom(ip, knownSeed, knownMode) { resolvedSeed ->
                                        val mappedMode = if (knownMode == GameMode.CAMPAIGN.cloudValue) GameMode.CAMPAIGN else GameMode.COOP
                                        onStartGame(mappedMode, resolvedSeed)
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
}

@Composable
private fun CampHomeScene(
    profile: UserProfile,
    equipmentState: EquipmentStorageState,
    petProgressState: PetProgressState,
    selectedMode: GameMode,
    savedRun: SavedRunState?,
    claimableAchCount: Int,
    bgmTitle: String = "星夜营火",
    onCycleBgm: () -> Unit = {},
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
    val petBonusShield = if (pet.abilityType == PetAbilityType.INTERCEPT_LASER && petLevel > 1) (petLevel - 1) * 3 else 0
    val petBonusCrit = if (pet.abilityType == PetAbilityType.SHADOW_CLAW) 0.08f + (petLevel - 1) * 0.007f else 0f
    val totalHp = hero.baseHp + (profile.hpLevel * 15).toInt() + gearTotals.bonusHp
    val totalShield = hero.baseShield + (profile.hpLevel * 8).toInt() + gearTotals.bonusShield + petBonusShield
    val totalSpeed = (hero.moveSpeed * (1f + profile.critLevel * 0.02f + gearTotals.moveSpeedPct / 100f)).toInt()
    val totalCrit = ((hero.baseCritRate + profile.critLevel * 0.025f + gearTotals.critRatePct / 100f + petBonusCrit) * 100f).toInt()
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        val compactStage = maxHeight < 360.dp || maxWidth < 740.dp
        val stageW = if (compactStage) 196.dp else 248.dp
        val stageH = if (compactStage) 188.dp else 244.dp
        val heroImgSize = if (compactStage) 178.dp else 232.dp
        val petImgSize = if (compactStage) 54.dp else 66.dp
        // 1. TOP-LEFT: Clean Player Crest (Bust Face Portrait + Name + Best Record)
        PixelRpgFrame(
            onClick = { onOpenPanel(LobbyTab.HEROES) },
            tier = RpgTier.SECTION,
            borderColor = skin.accentColor.copy(alpha = 0.85f),
            backgroundColor = Color(0xDC120F24),
            cutSize = 5.dp,
            showRivets = false,
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                HeroBustPortrait(
                    bitmap = heroBitmap,
                    contentDescription = hero.name,
                    accentColor = skin.accentColor,
                    modifier = Modifier.size(42.dp)
                )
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

        // 2. TOP-RIGHT: Compact Casual BGM Pill + Currency Strip + Claimable Achievement shortcut + Settings
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelRpgFrame(
                onClick = onCycleBgm,
                tier = RpgTier.CANVAS,
                borderColor = CyberCyan.copy(alpha = 0.65f),
                backgroundColor = Color(0xDC0E1122),
                cutSize = 4.dp,
                showRivets = false,
                modifier = Modifier.height(48.dp).testTag("lobby_bgm_cycle_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxHeight().padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = "切换营地音乐",
                        tint = CyberCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = bgmTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            if (claimableAchCount > 0) {
                PixelRpgFrame(
                    onClick = { onOpenPanel(LobbyTab.RANKING) },
                    tier = RpgTier.SECTION,
                    borderColor = AmberGold,
                    backgroundColor = Color(0xDC2A1E0A),
                    cutSize = 4.dp,
                    showRivets = false,
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight().padding(horizontal = 10.dp),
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

            PixelRpgFrame(
                tier = RpgTier.CANVAS,
                borderColor = ArcaneViolet.copy(alpha = 0.88f),
                backgroundColor = Color(0xDC15102B),
                cutSize = 4.dp,
                showRivets = false,
                modifier = Modifier.height(48.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxHeight().padding(horizontal = 12.dp),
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

            PixelRpgFrame(
                tier = RpgTier.SECTION,
                borderColor = Color(0xFF6B5E94),
                backgroundColor = Color(0xDC120F24),
                cutSize = 4.dp,
                showRivets = false,
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(
                    onClick = { onOpenPanel(LobbyTab.SETTINGS) },
                    modifier = Modifier.fillMaxSize().testTag("lobby_tab_settings")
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
                modifier = Modifier.size(width = stageW, height = stageH),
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
                        val hcy = size.height * 0.48f + heroBob.dp.toPx()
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
                            val pcy = 53.dp.toPx() + petBob.dp.toPx()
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
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .size(heroImgSize)
                        .offset { IntOffset((-12).dp.roundToPx(), heroBob.dp.roundToPx()) }
                )

                // Hovering anime-girl companion pet
                Image(
                    bitmap = petBitmap,
                    contentDescription = pet.name,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 20.dp, end = 4.dp)
                        .size(petImgSize)
                        .offset { IntOffset(0, petBob.dp.roundToPx()) }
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
                PixelRpgFrame(
                    onClick = { onOpenPanel(LobbyTab.HEROES) },
                    tier = RpgTier.SECTION,
                    borderColor = AmberGold.copy(alpha = 0.78f),
                    accentStripeColor = AmberGold,
                    backgroundColor = Color(0xCC16112A),
                    cutSize = 4.dp,
                    showRivets = false
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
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

        // 4. BOTTOM-LEFT: Commercial Game Function Dock (scrollable on narrow landscape widths)
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampDockTabs.forEach { tab ->
                val showDot = tab == LobbyTab.RANKING && claimableAchCount > 0
                PixelRpgFrame(
                    onClick = { onOpenPanel(tab) },
                    tier = RpgTier.SECTION,
                    borderColor = if (showDot) AmberGold else Color(0xFF5D5088),
                    backgroundColor = if (showDot) Color(0xE0261C12) else Color(0xDC141028),
                    cutSize = 5.dp,
                    showRivets = false,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("lobby_tab_${tab.name.lowercase()}")
                ) {
                    Box(modifier = Modifier.fillMaxHeight().padding(horizontal = 13.dp), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (showDot) AmberGold else Color(0xFFEBE4FF),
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
                                    .offset(x = 6.dp, y = 4.dp)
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
                    RpgGameButton(
                        onClick = { onResumeRun(savedRun) },
                        containerColor = EmeraldVital,
                        contentColor = SpireVoid,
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

            RpgGameButton(
                onClick = onLaunch,
                containerColor = CrimsonMoon,
                contentColor = Color.White,
                borderColor = Color(0xFFFFA8BE),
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
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFC0C091B), Color(0xFE070510))
                )
            )
            .consumeAllPointerEvents()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Clean Full-Width Header with Back-to-Camp + Spacious Scrollable RPG Tabs + Soul Shard Balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RpgGameButton(
                    onClick = onClose,
                    containerColor = RpgTier.SLOT.bg,
                    contentColor = AmberGold,
                    borderColor = AmberGold.copy(alpha = 0.85f),
                    modifier = Modifier.height(48.dp).testTag("lobby_back_to_camp")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回营地",
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "营地",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberGold,
                        fontWeight = FontWeight.Black
                    )
                }

                LazyRow(
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(LobbyTab.entries, key = { it.name }) { tab ->
                        val selected = tab == activeTab
                        val showDot = tab == LobbyTab.RANKING && claimableAchCount > 0 && !selected
                        RpgGameButton(
                            onClick = { onSelectTab(tab) },
                            containerColor = if (selected) AmberGold else RpgTier.SECTION.bg,
                            contentColor = if (selected) SpireVoid else if (showDot) AmberGold else TextPrimary,
                            borderColor = if (selected) Color(0xFFFFE58F) else SpireBorder,
                            modifier = Modifier.height(48.dp).testTag("overlay_tab_${tab.name.lowercase()}")
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) SpireVoid else if (showDot) AmberGold else TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) SpireVoid else TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                PixelRpgFrame(
                    tier = RpgTier.CANVAS,
                    borderColor = ArcaneViolet.copy(alpha = 0.85f),
                    cutSize = 4.dp,
                    showRivets = false,
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight().padding(horizontal = 11.dp),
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

            // Full-Width 3-Tier Beveled RPG Panel Container (inner SLOT cards clearly pop above SECTION!)
            PixelRpgFrame(
                tier = RpgTier.SECTION,
                borderColor = Color(0xFF53487C),
                cutSize = 6.dp,
                showRivets = true,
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
    PixelRpgFrame(
        tier = RpgTier.CANVAS,
        borderColor = color.copy(alpha = 0.65f),
        backgroundColor = Color(0xCE120F24),
        cutSize = 3.dp,
        showRivets = false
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
    PixelRpgFrame(
        tier = RpgTier.CANVAS,
        borderColor = color.copy(alpha = 0.58f),
        backgroundColor = Color(0xCE120F24),
        cutSize = 3.dp,
        showRivets = false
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
    PixelRpgFrame(
        onClick = onClick,
        tier = RpgTier.SECTION,
        backgroundColor = if (selected) accent.copy(alpha = 0.28f) else Color(0xD8120F24),
        borderColor = if (selected) accent else Color(0xFF4F4375),
        accentStripeColor = if (selected) accent else null,
        cutSize = 4.dp,
        showRivets = false,
        modifier = modifier.height(48.dp).testTag(tag)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) accent else TextSecondary,
                fontWeight = if (selected) FontWeight.Black else FontWeight.Medium
            )
        }
    }
}
