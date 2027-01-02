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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material.icons.filled.AutoStories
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
import com.example.data.SkillProgressState
import com.example.data.TalentProgressState
import com.example.data.UserProfile
import com.example.game.engine.MetaBonuses
import com.example.game.audio.BgmMode
import com.example.game.audio.BossBgmPlayer
import com.example.game.audio.CombatFeedbackManager
import com.example.game.catalog.EquipmentCatalog
import com.example.game.catalog.EventAndAchievementCatalog
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.PetAbilityType
import com.example.game.catalog.SkinFxStyle
import com.example.game.catalog.WeaponCatalog
import java.util.Locale
import com.example.game.engine.GameDifficulty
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
    CODEX("图鉴", Icons.Default.AutoStories),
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
    LobbyTab.CODEX,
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
    val talentProgressState by viewModel.talentProgressState.collectAsStateWithLifecycle()
    val codexProgressState by viewModel.codexProgressState.collectAsStateWithLifecycle()
    val heroSkinPrefs by viewModel.heroSkinPrefs.collectAsStateWithLifecycle()
    val redeemedCodes by viewModel.redeemedCodes.collectAsStateWithLifecycle()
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
    var showDiscardSaveConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(savedRun) {
        if (savedRun == null) showDiscardSaveConfirm = false
    }

    BackHandler(enabled = showDiscardSaveConfirm || showKeybindEditor || openPanel != null) {
        when {
            showDiscardSaveConfirm -> showDiscardSaveConfirm = false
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

        // Subtle animated pixel starlight & ember dust across Camp Home (skipped in power save mode)
        if (!controlSettings.powerSaveMode && openPanel == null) {
            val ambientTransition = rememberInfiniteTransition(label = "camp_ambient_dust")
            val dustPhase by ambientTransition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(9000, easing = androidx.compose.animation.core.LinearEasing), RepeatMode.Restart),
                label = "dust_phase"
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                for (i in 0 until 18) {
                    val fx = (((i * 0.173f) + sin((dustPhase + i * 0.11f) * 2f * PI.toFloat()) * 0.025f) % 1f + 1f) % 1f
                    val fy = ((1f - ((dustPhase * (0.6f + (i % 3) * 0.25f) + i * 0.29f) % 1f)))
                    val sz = if (i % 3 == 0) 6f else 4f
                    val col = when (i % 4) {
                        0 -> Color(0xFFFFD166)
                        1 -> Color(0xFF67E8F9)
                        2 -> Color(0xFFC084FC)
                        else -> Color(0xFFFF9F43)
                    }.copy(alpha = 0.28f + 0.35f * sin((dustPhase * 2f + i * 0.37f) * PI.toFloat()).let { kotlin.math.abs(it) })
                    drawRect(col, Offset(fx * size.width, fy * size.height), androidx.compose.ui.geometry.Size(sz, sz))
                }
            }
        }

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
                        metaBonuses = viewModel.computeMetaBonuses(profile),
                        petProgressState = petProgressState,
                        skillProgressState = skillProgressState,
                        selectedMode = selectedMode,
                        selectedDifficulty = GameDifficulty.entries.firstOrNull { it.name == controlSettings.selectedDifficultyName } ?: GameDifficulty.NORMAL,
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
                        onSelectDifficulty = {
                            lobbyAudio.onUiClick("tab")
                            viewModel.selectDifficulty(it)
                        },
                        onLaunch = { onStartGame(selectedMode, System.currentTimeMillis()) },
                        onResumeRun = { saved -> onResumeGame(saved) },
                        onDiscardSave = {
                            lobbyAudio.onUiClick("tab")
                            showDiscardSaveConfirm = true
                        }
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
                                heroSkinPrefs = heroSkinPrefs,
                                onSelectHero = { viewModel.selectOrUnlockHero(it) },
                                onSelectSkin = { viewModel.selectOrUnlockSkin(it) }
                            )
                            LobbyTab.SKILLS -> SkillLoadoutPanel(
                                profile = profile,
                                skillProgress = skillProgressState,
                                onEquipSkill = { heroId, skillId -> viewModel.equipHeroSkill(heroId, skillId) },
                                heroSkinPrefs = heroSkinPrefs
                            )
                            LobbyTab.EQUIPMENT -> EquipmentPanel(
                                profile = profile,
                                equipmentState = equipmentState,
                                viewModel = viewModel
                            )
                            LobbyTab.TALENTS -> TalentPanel(
                                profile = profile,
                                controlSettings = controlSettings,
                                talentProgress = talentProgressState,
                                viewModel = viewModel
                            )
                            LobbyTab.PETS -> PetSanctuaryPanel(
                                profile = profile,
                                petProgress = petProgressState,
                                onSelectPet = { viewModel.selectOrUnlockPet(it) },
                                onUpgradePet = { viewModel.upgradePet(it) },
                                onSelectPetSkin = { viewModel.selectOrUnlockPetSkin(it) }
                            )
                            LobbyTab.CODEX -> CodexPanel(codexProgress = codexProgressState)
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
                                redeemedCodes = redeemedCodes,
                                onRedeemGiftCode = { viewModel.redeemGiftCode(it) },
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

        val pendingDiscardSave = savedRun
        if (showDiscardSaveConfirm && pendingDiscardSave != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC06040D))
                    .consumeAllPointerEvents(),
                contentAlignment = Alignment.Center
            ) {
                PixelRpgFrame(
                    tier = RpgTier.CANVAS,
                    borderColor = CrimsonMoon,
                    accentStripeColor = CrimsonMoon,
                    backgroundColor = Color(0xF6140D20),
                    cutSize = 6.dp,
                    showRivets = true,
                    modifier = Modifier.widthIn(min = 300.dp, max = 440.dp).padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "⚠ 确认删除冒险存档？",
                            style = MaterialTheme.typography.titleMedium,
                            color = CrimsonMoon,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "当前存档：第 ${pendingDiscardSave.floor} 层 · ${pendingDiscardSave.gameMode.label}（${pendingDiscardSave.weapons.size} 把武器 / ${pendingDiscardSave.ownedRelicIds.size} 项增益）",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "删除后无法找回当前局内进度，下次将重新从第 1 层开始挑战。",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RpgGameButton(
                                onClick = {
                                    lobbyAudio.onUiClick("tab")
                                    showDiscardSaveConfirm = false
                                },
                                containerColor = Color(0xFF231D38),
                                contentColor = TextPrimary,
                                modifier = Modifier.weight(1f).height(44.dp).testTag("cancel_discard_save_button")
                            ) {
                                Text("取消", fontWeight = FontWeight.Bold)
                            }
                            RpgGameButton(
                                onClick = {
                                    lobbyAudio.onUiClick("tab")
                                    showDiscardSaveConfirm = false
                                    viewModel.clearSavedRun()
                                },
                                containerColor = CrimsonMoon,
                                contentColor = Color.White,
                                modifier = Modifier.weight(1f).height(44.dp).testTag("confirm_discard_save_button")
                            ) {
                                Text("确认删除", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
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
    metaBonuses: MetaBonuses,
    petProgressState: PetProgressState,
    skillProgressState: SkillProgressState,
    selectedMode: GameMode,
    selectedDifficulty: GameDifficulty,
    savedRun: SavedRunState?,
    claimableAchCount: Int,
    bgmTitle: String = "星夜营火",
    onCycleBgm: () -> Unit = {},
    onCycleHero: (Int) -> Unit,
    onOpenPanel: (LobbyTab) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectDifficulty: (GameDifficulty) -> Unit,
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
    val equippedSkill1 = skillProgressState.equippedSkill1For(hero.id)
    val equippedSkill2 = skillProgressState.equippedSkill2For(hero.id)
    val signatureWeapon = remember(hero.startingWeaponId) { WeaponCatalog.templateById(hero.startingWeaponId) }

    val heroBitmap = remember(hero.id, skin.id) { PixelSpriteAtlas.heroineSprite(hero.id, skin.id) }
    val petBitmap = remember(pet.id, petSkinId) { PixelSpriteAtlas.petSprite(pet, petSkinId) }
    val sigWeaponBitmap = remember(signatureWeapon.id) { PixelSpriteAtlas.weaponSprite(signatureWeapon) }
    val shardIcon = remember { PixelSpriteAtlas.hudIcon("shard") }
    val heartIcon = remember { PixelSpriteAtlas.hudIcon("heart") }
    val shieldIcon = remember { PixelSpriteAtlas.hudIcon("shield") }
    val lockIcon = remember { PixelSpriteAtlas.hudIcon("lock") }
    val skill1Icon = remember { PixelSpriteAtlas.hudIcon("btn_skill1") }
    val skill2Icon = remember { PixelSpriteAtlas.hudIcon("btn_skill2") }

    val petBonusShield = when {
        pet.abilityType == PetAbilityType.HOLY_HEAL_HYMN -> 12 + (petLevel - 1) * 2
        pet.abilityType == PetAbilityType.INTERCEPT_LASER && petLevel > 1 -> (petLevel - 1) * 3
        else -> 0
    }
    val petBonusCrit = if (pet.abilityType == PetAbilityType.SHADOW_CLAW) 0.08f + (petLevel - 1) * 0.007f else 0f
    val petBonusAtkPct = if (pet.abilityType == PetAbilityType.CRIMSON_BREATH) 12f + (petLevel - 1) * 1.1f else 0f
    val petCdrPct = if (pet.abilityType == PetAbilityType.FROST_FOXFIRE) 8f + (petLevel - 1) * 0.8f else 0f
    val petEnergyRegenPct = if (pet.abilityType == PetAbilityType.HOLY_HEAL_HYMN) 18f + (petLevel - 1) * 1.5f else 0f
    val totalHp = hero.baseHp + metaBonuses.bonusMaxHp
    val totalShield = hero.baseShield + metaBonuses.bonusMaxShield + petBonusShield
    val totalAtkPct = (metaBonuses.atkMultiplier * 100f + petBonusAtkPct).toInt()
    val totalSpeed = (hero.moveSpeed * metaBonuses.moveSpeedMult).toInt()
    val totalCrit = ((hero.baseCritRate + metaBonuses.bonusCritRate + petBonusCrit) * 100f).toInt()
    val totalCritDmg = ((1.72f + metaBonuses.bonusCritDamage) * 100f).toInt()
    val totalCdrDisplay = (((1f - metaBonuses.skillCdrMult * (1f - petCdrPct / 100f)) * 100f).coerceIn(0f, 70f)).toInt()
    val totalEnergyRegenDisplay = (metaBonuses.energyRegenMult * (1f + petEnergyRegenPct / 100f) * 100f).toInt()
    val unlockedHeroCount = profile.unlockedHeroIds.size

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
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        val compactStage = maxHeight < 360.dp || maxWidth < 740.dp
        val stageW = if (compactStage) 168.dp else 212.dp
        val stageH = if (compactStage) 180.dp else 230.dp
        val heroImgSize = if (compactStage) 162.dp else 214.dp
        val petImgSize = if (compactStage) 48.dp else 60.dp
        val rightColW = if (compactStage) 248.dp else 284.dp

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
                    modifier = Modifier.size(40.dp)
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

        // 2. TOP-RIGHT: Active Companion Card + BGM Pill + Achievement Shortcut + Soul Shards + Settings
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (!compactStage) {
                PixelRpgFrame(
                    onClick = { onOpenPanel(LobbyTab.PETS) },
                    tier = RpgTier.SECTION,
                    borderColor = CyberCyan.copy(alpha = 0.78f),
                    backgroundColor = Color(0xDC0E1526),
                    cutSize = 4.dp,
                    showRivets = false,
                    modifier = Modifier.height(48.dp).testTag("camp_pet_quick_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxHeight().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Image(
                            bitmap = petBitmap,
                            contentDescription = pet.name,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(32.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${pet.name} Lv.$petLevel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyberCyan,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1
                                )
                                Text(
                                    text = "★ 出战中",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 8.sp,
                                    color = EmeraldVital,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = HeroCatalog.petPassiveSummary(pet, petLevel),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.5.sp,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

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
                        modifier = Modifier.fillMaxHeight().padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "待领成就",
                            tint = AmberGold,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "成就+$claimableAchCount",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGold,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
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
                    modifier = Modifier.fillMaxHeight().padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Image(
                        bitmap = shardIcon,
                        contentDescription = "魂晶",
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "${profile.soulShards}",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFFE4C6FF),
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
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

        // 3. CENTER-LEFT: Unboxed Heroine + Floating Pet + Hero Identity & Complete 2x2 Stats
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 2.dp, bottom = 18.dp, end = rightColW + 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (unlockedHeroCount > 1) {
                Surface(
                    color = Color(0x99120F24),
                    border = BorderStroke(1.dp, SpireBorder),
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    IconButton(
                        onClick = { onCycleHero(-1) },
                        modifier = Modifier.testTag("camp_prev_hero_button")
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "上一位角色", tint = TextPrimary)
                    }
                }
            }

            Box(
                modifier = Modifier.size(width = stageW, height = stageH),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp)
                        .size(width = stageW * 0.78f, height = 34.dp)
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
                            val pcx = size.width - 34.dp.toPx()
                            val pcy = 48.dp.toPx() + petBob.dp.toPx()
                            val pCol = if (petSkin.fxStyle != SkinFxStyle.NONE) petSkin.accentColor else pet.accentColor
                            drawCircle(
                                color = pCol.copy(alpha = 0.42f),
                                radius = 30.dp.toPx(),
                                center = Offset(pcx, pcy),
                                style = Stroke(width = 2f)
                            )
                        }
                    }
                }

                Image(
                    bitmap = heroBitmap,
                    contentDescription = hero.name,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .size(heroImgSize)
                        .offset { IntOffset((-10).dp.roundToPx(), heroBob.dp.roundToPx()) }
                )

                Image(
                    bitmap = petBitmap,
                    contentDescription = pet.name,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 14.dp, end = 2.dp)
                        .size(petImgSize)
                        .offset { IntOffset(0, petBob.dp.roundToPx()) }
                )
            }

            if (unlockedHeroCount > 1) {
                Surface(
                    color = Color(0x99120F24),
                    border = BorderStroke(1.dp, SpireBorder),
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    IconButton(
                        onClick = { onCycleHero(1) },
                        modifier = Modifier.testTag("camp_next_hero_button")
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "下一位角色", tint = TextPrimary)
                    }
                }
            }

            // Hero Identity, Signature Weapon & Complete Non-Abbreviated 2x2 Stats
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f, fill = false).padding(start = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = hero.name,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            shadow = Shadow(color = Color.Black, offset = Offset(2f, 2f), blurRadius = 8f)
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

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
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Image(
                            bitmap = sigWeaponBitmap,
                            contentDescription = signatureWeapon.name,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(24.dp)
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

                // 3x2 Complete Non-Abbreviated Stat Pills
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        CampStatPill(iconBitmap = heartIcon, prefix = "血量", label = "$totalHp", color = CrimsonMoon)
                        CampStatPill(iconBitmap = shieldIcon, prefix = "护盾", label = "$totalShield", color = AmberGold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        CampTextStatPill("攻击力", "$totalAtkPct%", Color(0xFFFF7A90))
                        CampTextStatPill("暴击率", "$totalCrit%", CyberCyan)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        CampTextStatPill("暴击伤害", "$totalCritDmg%", Color(0xFFFFB830))
                        CampTextStatPill("移动速度", "$totalSpeed", EmeraldVital)
                    }
                    if (petCdrPct > 0f || petEnergyRegenPct > 0f) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            CampTextStatPill("冷却缩减", "$totalCdrDisplay%", ArcaneViolet)
                            CampTextStatPill("蓝量恢复", "$totalEnergyRegenDisplay%", CyberCyan)
                        }
                    }
                }

                Text(
                    text = "伙伴 ${pet.name} Lv.$petLevel  ${HeroCatalog.petPassiveSummary(pet, petLevel)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        shadow = Shadow(color = Color.Black, offset = Offset(1f, 1f), blurRadius = 4f)
                    ),
                    color = Color(0xFFD6F7E7),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 4. BOTTOM-LEFT: Commercial Game Function Dock
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(end = rightColW + 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                        .height(52.dp)
                        .testTag("lobby_tab_${tab.name.lowercase()}")
                ) {
                    Box(modifier = Modifier.fillMaxHeight().padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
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

        // 5. RIGHT TACTICAL COLUMN (Image 1 Layout): Skill 1 Card + Ultimate Card + Mode Switch + Resume/Launch
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .width(rightColW)
                .padding(bottom = 0.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Skill Slot 1 Card
            CampSkillPreviewCard(
                slotLabel = "技能槽 1 · 主动",
                skillName = equippedSkill1.name,
                skillDesc = equippedSkill1.desc,
                tagLabel = if (equippedSkill1.isBookExclusive) "秘籍" else "本命",
                cooldownSec = equippedSkill1.cooldown,
                energyCost = equippedSkill1.energyCost,
                accent = CyberCyan,
                iconBmp = skill1Icon,
                onClick = { onOpenPanel(LobbyTab.SKILLS) },
                modifier = Modifier.fillMaxWidth().testTag("camp_skill1_card")
            )

            // Ultimate Slot 2 Card
            CampSkillPreviewCard(
                slotLabel = "奥义槽 2 · 终极",
                skillName = equippedSkill2.name,
                skillDesc = equippedSkill2.desc,
                tagLabel = if (equippedSkill2.isBookExclusive) "秘籍" else "本命",
                cooldownSec = equippedSkill2.cooldown,
                energyCost = equippedSkill2.energyCost,
                accent = AmberGold,
                iconBmp = skill2Icon,
                onClick = { onOpenPanel(LobbyTab.SKILLS) },
                modifier = Modifier.fillMaxWidth().testTag("camp_skill2_card")
            )

            // Difficulty Selector Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                GameDifficulty.entries.forEach { diff ->
                    val active = diff == selectedDifficulty
                    val accent = Color(diff.accentHex)
                    PixelRpgFrame(
                        onClick = { onSelectDifficulty(diff) },
                        tier = RpgTier.CANVAS,
                        borderColor = if (active) accent else Color(0xFF473D6B),
                        backgroundColor = if (active) accent.copy(alpha = 0.24f) else Color(0xCC110E22),
                        cutSize = 3.dp,
                        showRivets = false,
                        modifier = Modifier.weight(1f).height(28.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = diff.label,
                                fontSize = 10.sp,
                                color = if (active) accent else TextSecondary,
                                fontWeight = if (active) FontWeight.Black else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Mode Switch Row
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
                    modifier = Modifier.weight(1f).height(40.dp)
                )
                ModeChip(
                    label = "尖塔闯关",
                    selected = selectedMode == GameMode.CAMPAIGN,
                    accent = CyberCyan,
                    tag = "mode_campaign",
                    onClick = { onSelectMode(GameMode.CAMPAIGN) },
                    modifier = Modifier.weight(1f).height(40.dp)
                )
            }

            // Resume / Launch Row
            if (savedRun != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xDC1C0F1C),
                        border = BorderStroke(1.2.dp, CrimsonMoon.copy(alpha = 0.85f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = onDiscardSave,
                            modifier = Modifier.fillMaxSize().testTag("discard_saved_run_button")
                        ) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "删除存档",
                                tint = CrimsonMoon
                            )
                        }
                    }
                    RpgGameButton(
                        onClick = { onResumeRun(savedRun) },
                        containerColor = EmeraldVital,
                        contentColor = SpireVoid,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("resume_saved_run_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = "继续存档", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "继续 F${savedRun.floor} (${savedRun.ownedRelicIds.size}增益)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                RpgGameButton(
                    onClick = onLaunch,
                    containerColor = CrimsonMoon,
                    contentColor = Color.White,
                    borderColor = Color(0xFFFFA8BE),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_game_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "出发", modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (selectedMode == GameMode.ENDLESS) "进入深渊" else "出发闯关",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CampSkillPreviewCard(
    slotLabel: String,
    skillName: String,
    skillDesc: String,
    tagLabel: String,
    cooldownSec: Float,
    energyCost: Int,
    accent: Color,
    iconBmp: androidx.compose.ui.graphics.ImageBitmap,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PixelRpgFrame(
        onClick = onClick,
        tier = RpgTier.SECTION,
        borderColor = accent.copy(alpha = 0.85f),
        accentStripeColor = accent,
        backgroundColor = Color(0xE0110F24),
        cutSize = 5.dp,
        showRivets = false,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Image(
                        bitmap = iconBmp,
                        contentDescription = slotLabel,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = slotLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Black
                    )
                }
                Text(
                    text = "冷却 ${String.format(Locale.US, "%.1f", cooldownSec)}s · 蓝量 $energyCost",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = TextSecondary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = skillName,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = accent.copy(alpha = 0.20f),
                    border = BorderStroke(0.8.dp, accent.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = tagLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.5.sp,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 0.5.dp)
                    )
                }
            }
            Text(
                text = skillDesc,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                lineHeight = 13.sp,
                color = TextPrimary.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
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
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            softWrap = false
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
    prefix: String = "",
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
                contentDescription = if (prefix.isNotEmpty()) prefix else label,
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(13.dp)
            )
            if (prefix.isNotEmpty()) {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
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
