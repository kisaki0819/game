package com.example.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PlayerControlSettings
import com.example.data.SavedRunState
import com.example.data.UserProfile
import com.example.game.audio.BgmMode
import com.example.game.audio.BossBgmPlayer
import com.example.game.audio.CombatFeedbackManager
import com.example.game.catalog.ForgeOutcome
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.InRunShopOffer
import com.example.game.catalog.RoguelikeRelic
import com.example.game.catalog.SpireRandomEvent
import com.example.game.catalog.WeaponCatalog
import com.example.game.catalog.WeaponInstance
import com.example.game.catalog.WeaponTrajectory
import com.example.game.engine.FloorAffix
import com.example.game.engine.GameDifficulty
import com.example.game.engine.GameMode
import com.example.game.engine.HudSnapshot
import com.example.game.engine.MetaBonuses
import com.example.game.engine.RoguelikeEngine
import com.example.game.engine.RoomRouteKind
import com.example.game.engine.RunSummary
import com.example.game.render.GameCanvasRenderer
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.modals.BackpackModal
import com.example.ui.modals.InRunMerchantShopPane
import com.example.ui.modals.NearbyPickupInspectionOverlay
import com.example.ui.modals.SkillBookLearnModal
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.CrimsonMoon
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireBorder
import com.example.ui.theme.SpireSurfaceElevated
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun GameplayScreen(
    profile: UserProfile,
    metaBonuses: MetaBonuses,
    mode: GameMode,
    seed: Long,
    savedRun: SavedRunState? = null,
    viewModel: MainViewModel,
    onExitToLobby: () -> Unit,
    onRestartRun: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    remember(context) { PixelSpriteAtlas.init(context) }

    val controlSettings by viewModel.controlSettings.collectAsStateWithLifecycle()
    val feedbackManager = remember(context) { CombatFeedbackManager(context) }
    val bossBgmPlayer = remember(context) { BossBgmPlayer(context) }

    LaunchedEffect(controlSettings) {
        feedbackManager.masterVolume = controlSettings.masterVolume
        feedbackManager.sfxVolume = controlSettings.sfxVolume
        feedbackManager.sfxEnabled = controlSettings.masterVolume > 0.01f && controlSettings.sfxVolume > 0.01f
        feedbackManager.hapticsEnabled = controlSettings.hapticsEnabled
        bossBgmPlayer.customTrackUris = controlSettings.customBossBgmUris
        bossBgmPlayer.updateVolume(
            master = controlSettings.masterVolume,
            bgm = controlSettings.bgmVolume
        )
        if (!feedbackManager.sfxEnabled) {
            feedbackManager.stopAll()
        }
    }

    val teammates by viewModel.mergedTeammates.collectAsStateWithLifecycle()
    val petProgress by viewModel.petProgressState.collectAsStateWithLifecycle()
    val skillProgress by viewModel.skillProgressState.collectAsStateWithLifecycle()
    val effectiveHeroId = savedRun?.heroId ?: profile.selectedHeroId
    val effectiveSkinId = savedRun?.skinId ?: profile.selectedSkinId
    val effectivePetId = savedRun?.petId ?: profile.selectedPetId
    val effectivePetLevel = savedRun?.petLevel ?: petProgress.levelOf(effectivePetId)
    val effectivePetSkinId = savedRun?.petSkinId?.takeIf { it.isNotBlank() } ?: petProgress.equippedSkinIdFor(effectivePetId)
    val initialSkill1 = remember(effectiveHeroId, skillProgress) { skillProgress.equippedSkill1For(effectiveHeroId).id }
    val initialSkill2 = remember(effectiveHeroId, skillProgress) { skillProgress.equippedSkill2For(effectiveHeroId).id }
    val hero = remember(effectiveHeroId) { HeroCatalog.heroById(effectiveHeroId) }
    val pet = remember(effectivePetId) { HeroCatalog.petById(effectivePetId) }

    val selectedDifficulty = remember(controlSettings.selectedDifficultyName) {
        GameDifficulty.entries.firstOrNull { it.name == controlSettings.selectedDifficultyName } ?: GameDifficulty.NORMAL
    }
    val engine = remember(seed, hero.id, effectiveSkinId, pet.id, effectivePetLevel, effectivePetSkinId, mode, savedRun?.savedAtMillis, selectedDifficulty) {
        RoguelikeEngine(
            hero = hero,
            skinId = effectiveSkinId,
            petSpec = pet,
            mode = mode,
            meta = metaBonuses,
            seed = seed,
            feedback = feedbackManager,
            savedState = savedRun,
            onAutoSave = { state -> viewModel.saveMidRun(state) },
            onEquipmentDropped = { item -> viewModel.recordDroppedEquipment(item) },
            petLevel = effectivePetLevel,
            petSkinId = effectivePetSkinId,
            initialSkill1Id = initialSkill1,
            initialSkill2Id = initialSkill2,
            onSkillBookUnlocked = { skill -> viewModel.unlockSkillBook(skill.id) },
            difficulty = selectedDifficulty,
            onMonsterEncounter = { kind -> viewModel.recordMonsterEncounter(kind.name) },
            onMonsterKill = { kind -> viewModel.recordMonsterKill(kind.name) },
            onWeaponDiscovered = { weaponId -> viewModel.recordWeaponDiscovery(weaponId) }
        )
    }

    var frameTick by remember { mutableLongStateOf(0L) }
    var measuredFps by remember { mutableIntStateOf(profile.targetFps.toInt()) }
    var hud by remember { mutableStateOf(engine.snapshotHud(measuredFps)) }
    var showBagModal by remember { mutableStateOf(false) }
    var showForgeModal by remember { mutableStateOf(false) }
    var showMerchantModal by remember { mutableStateOf(false) }
    var showKeybindEditor by remember { mutableStateOf(false) }
    var showCombatGuide by remember { mutableStateOf(false) }
    var summarySubmitted by remember { mutableStateOf(false) }

    // Keep screen awake strictly during active combat screens (API 1+, clears on exit)
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Auto-save mid-run and pause/stop audio whenever app backgrounds or screen disposes!
    DisposableEffect(lifecycleOwner, engine, feedbackManager, bossBgmPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                feedbackManager.stopAll()
                bossBgmPlayer.pauseBgm()
                engine.clearActiveInputs()
                if (engine.runSummary == null) {
                    engine.isPaused = true
                    engine.triggerAutoSave()
                    hud = engine.snapshotHud(measuredFps)
                }
            } else if (event == Lifecycle.Event.ON_RESUME) {
                feedbackManager.resumeAudio()
                if (!engine.isPaused && hud.runSummary == null) {
                    bossBgmPlayer.resumeBgm()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (engine.runSummary == null) {
                engine.triggerAutoSave()
            }
            feedbackManager.release()
            bossBgmPlayer.release()
        }
    }

    LaunchedEffect(hud.bossName, hud.bossTier, hud.floor, hud.runSummary != null) {
        when {
            hud.runSummary != null -> bossBgmPlayer.stopBgm()
            hud.bossTier == com.example.game.engine.BossTier.OVERLORD_BOSS -> bossBgmPlayer.playMode(BgmMode.BOSS, if (hud.floor == 8) 3 else ((hud.floor / 10).coerceAtLeast(0)) % 4)
            hud.bossName != null -> bossBgmPlayer.playMode(BgmMode.BOSS, (hud.floor / 2).coerceAtLeast(0) % 3)
            else -> bossBgmPlayer.playMode(BgmMode.BATTLE_TENSE, (hud.floor - 1).coerceAtLeast(0) % 4)
        }
    }

    val hasMandatoryChoiceModal = hud.pendingSkillBook != null ||
        hud.pendingAwakeningOptions.isNotEmpty() ||
        hud.activeEvent != null ||
        hud.relicChoices.isNotEmpty()
    val hasBlockingModal = showBagModal || showForgeModal || showMerchantModal || showKeybindEditor || showCombatGuide ||
        hud.isPaused || hasMandatoryChoiceModal || hud.runSummary != null

    LaunchedEffect(
        hud.isPaused, showBagModal, showForgeModal, showMerchantModal,
        showKeybindEditor, hasMandatoryChoiceModal, hud.runSummary != null
    ) {
        if (hud.runSummary != null) {
            bossBgmPlayer.stopBgm()
        } else if (hud.isPaused || showBagModal || showForgeModal || showMerchantModal || showKeybindEditor || hasMandatoryChoiceModal) {
            bossBgmPlayer.pauseBgm()
        } else {
            bossBgmPlayer.resumeBgm()
        }
    }

    BackHandler {
        if (showKeybindEditor) {
            showKeybindEditor = false
        } else if (hasMandatoryChoiceModal) {
            // Keep Skill Book / Random Event / Relic Choice modal active until player makes a choice
        } else if (showBagModal) {
            showBagModal = false
            engine.isPaused = false
            hud = engine.snapshotHud(measuredFps)
        } else if (showForgeModal) {
            showForgeModal = false
            engine.isPaused = false
            hud = engine.snapshotHud(measuredFps)
        } else if (showMerchantModal) {
            showMerchantModal = false
            engine.isPaused = false
            hud = engine.snapshotHud(measuredFps)
        } else if (hud.runSummary != null) {
            onExitToLobby()
        } else {
            engine.isPaused = !engine.isPaused
            if (engine.isPaused) {
                feedbackManager.stopAll()
                engine.triggerAutoSave()
            }
            hud = engine.snapshotHud(measuredFps)
        }
    }

    LaunchedEffect(teammates) {
        engine.setRemoteTeammates(teammates)
    }

    LaunchedEffect(hud.runSummary) {
        val summary = hud.runSummary
        if (summary != null && !summarySubmitted) {
            summarySubmitted = true
            feedbackManager.stopAll()
            bossBgmPlayer.stopBossBgm()
            viewModel.clearSavedRun()
            viewModel.recordRunCompleted(summary)
        }
    }

    // Native display-rate game loop with power-saving idle sleep & optional 60Hz canvas throttle
    LaunchedEffect(engine) {
        var lastNanos = 0L
        var lastDrawNanos = 0L
        var fpsFrames = 0
        var fpsAccum = 0f
        var hudAccum = 0f
        var coopSyncAccum = 0f
        var wasModalOrPaused = false
        while (true) {
            val modalOrPaused = engine.isPaused ||
                showBagModal ||
                showForgeModal ||
                showMerchantModal ||
                showKeybindEditor ||
                showCombatGuide ||
                engine.pendingSkillBook != null ||
                engine.pendingAwakeningOptions.isNotEmpty() ||
                engine.activeEvent != null ||
                engine.relicChoices.isNotEmpty() ||
                engine.runSummary != null
            if (modalOrPaused) {
                if (!wasModalOrPaused) {
                    wasModalOrPaused = true
                    engine.clearActiveInputs()
                    feedbackManager.stopAll()
                }
                lastNanos = 0L
                delay(90L)
                continue
            }
            wasModalOrPaused = false
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    engine.step(dt)

                    fpsFrames++
                    fpsAccum += dt
                    if (fpsAccum >= 0.5f) {
                        measuredFps = (fpsFrames / fpsAccum).toInt().coerceIn(1, 360)
                        fpsFrames = 0
                        fpsAccum = 0f
                    }

                    hudAccum += dt
                    if (hudAccum >= 0.05f ||
                        engine.runSummary != null ||
                        engine.activeEvent != null ||
                        engine.relicChoices.isNotEmpty() ||
                        engine.pendingAwakeningOptions.isNotEmpty() ||
                        engine.pendingSkillBook != null
                    ) {
                        hud = engine.snapshotHud(measuredFps)
                        hudAccum = 0f
                    }

                    coopSyncAccum += dt
                    if (coopSyncAccum >= 0.12f) {
                        coopSyncAccum = 0f
                        if (mode == GameMode.COOP || viewModel.isLanActive.value || viewModel.activeRoom.value != null) {
                            viewModel.syncLiveCombatTelemetry(
                                x = engine.playerX,
                                y = engine.playerY,
                                aimAngle = engine.playerAimAngle,
                                hp = engine.hp,
                                maxHp = engine.maxHp,
                                weaponName = engine.activeWeapon.template.name,
                                firing = engine.isFiringInput,
                                skillActive = engine.skillActiveTimer > 0f || engine.skill2ActiveTimer > 0f,
                                kills = engine.kills
                            )
                        }
                    }
                }
                lastNanos = now
                if (!controlSettings.powerSaveMode || now - lastDrawNanos >= 15_500_000L) {
                    frameTick++
                    lastDrawNanos = now
                }
            }
        }
    }

    CompositionLocalProvider(LocalUiFeedback provides feedbackManager) {
    Box(modifier = Modifier.fillMaxSize().background(SpireVoid)) {
        // Full-bleed 2D pixel arena canvas (with frustum culling, power-save mode & detailed pixel drops)
        GameCanvasRenderer(
            engine = engine,
            frameTick = frameTick,
            powerSaveMode = controlSettings.powerSaveMode
        )

        // Safe-area HUD + Dual-Stick Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Render Dual-Stick & Floating Joystick layer FIRST so HUD buttons & right-edge weapon slots always win tap priority
            val activeWeaponRef = hud.weapons.getOrNull(hud.activeWeaponIndex)
            CustomizableCombatControls(
                settings = controlSettings,
                skillName = hud.equippedSkill1.name,
                skillCooldownRemaining = hud.skillCooldownRemaining,
                skillCooldownTotal = hud.skillCooldownTotal,
                skill2Name = hud.equippedSkill2.name,
                skill2CooldownRemaining = hud.skill2CooldownRemaining,
                skill2CooldownTotal = hud.skill2CooldownTotal,
                dashCooldownRemaining = hud.dashCooldownRemaining,
                releaseToFireMode = activeWeaponRef?.template?.trajectory?.releaseToFire == true,
                enabled = !hasBlockingModal,
                currentEnergy = hud.energy,
                skillEnergyCost = hud.equippedSkill1.energyCost,
                skill2EnergyCost = hud.equippedSkill2.energyCost,
                onMoveStickChanged = { x, y, _ ->
                    engine.moveInputX = x
                    engine.moveInputY = y
                },
                onAutoAimTap = {
                    if (!hasBlockingModal) engine.triggerAutoAimTap()
                },
                onManualAimChanged = { nx, ny, mag, active, inCancelZone ->
                    if (!hasBlockingModal || !active) {
                        engine.updateManualAimStick(nx, ny, mag, active, inCancelZone)
                    }
                    if (!active) {
                        feedbackManager.onStopAttacking()
                    }
                },
                onSkillClick = { if (!hasBlockingModal) engine.triggerSkill() },
                onSkill2Click = { if (!hasBlockingModal) engine.triggerSkill2() },
                onDashClick = { if (!hasBlockingModal) engine.triggerDash() }
            )

            // Top-Left: Pixel-Icon RPG Vital HUD + Minimap & Backpack Button side-by-side (matching Image 1)
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TopVitalHud(
                    hud = hud,
                    skinId = effectiveSkinId
                )
                if (hud.activeBuffTimers.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.widthIn(max = 272.dp)
                    ) {
                        items(hud.activeBuffTimers, key = { it.id }) { bf ->
                            val c = Color(bf.accentHex)
                            val frac = (bf.remainingSec / bf.maxSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                            PixelRpgFrame(
                                tier = RpgTier.CANVAS,
                                borderColor = c.copy(alpha = 0.85f),
                                backgroundColor = Color(0xDC0E0B1D),
                                cutSize = 3.dp,
                                showRivets = false
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                                    Text(
                                        text = "${bf.label} ${String.format(java.util.Locale.US, "%.1f", bf.remainingSec)}s",
                                        fontSize = 8.5.sp,
                                        color = c,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(48.dp)
                                            .height(2.dp)
                                            .background(Color(0xFF28203E))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .fillMaxHeight()
                                                .background(c)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    PixelTacticalMinimap(
                        engine = engine,
                        frameTick = frameTick
                    )
                    TopLeftBagButton(
                        weaponCount = hud.weapons.size,
                        maxBagSlots = hud.maxBagSlots,
                        enabled = !hasBlockingModal,
                        onClick = {
                            if (hasBlockingModal) return@TopLeftBagButton
                            engine.isPaused = true
                            feedbackManager.stopAll()
                            showBagModal = true
                            hud = engine.snapshotHud(measuredFps)
                        }
                    )
                }
            }

            // Arcade COMBO display cleanly below the Top-Left Minimap + Bag row (clear of expanded weapon cards)
            if (hud.comboCount >= 2) {
                AnimatedComboCounter(
                    comboCount = hud.comboCount,
                    comboTimerRatio = hud.comboTimerRatio,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 156.dp, start = 4.dp)
                )
            }

            // Top-Center: Minimal Floor & Layout Pill + Boss Bar + Banner
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PixelRpgFrame(
                    tier = RpgTier.SECTION,
                    borderColor = Color(0xFF53487C),
                    backgroundColor = Color(0xDC120F22),
                    cutSize = 4.dp,
                    showRivets = false
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "F${hud.floor} ${hud.biomeName}",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "第${hud.wave}/${hud.totalWaves}波",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberCyan
                        )
                        if (hud.difficulty != GameDifficulty.NORMAL) {
                            Text(
                                text = hud.difficulty.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(hud.difficulty.accentHex),
                                fontWeight = FontWeight.Black
                            )
                        }
                        if (hud.currentRoomRoute != RoomRouteKind.STANDARD) {
                            Text(
                                text = hud.currentRoomRoute.shortTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(hud.currentRoomRoute.accentHex),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (hud.floorAffix != FloorAffix.NONE) {
                            Text(
                                text = hud.floorAffix.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(hud.floorAffix.accentHex),
                                fontWeight = FontWeight.Black
                            )
                        }
                        if (hud.teammateCount > 0) {
                            Text(
                                text = "队友 ${hud.teammateCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldVital
                            )
                        }
                    }
                }

                if (hud.bossName != null) {
                    val isOverlord = hud.bossTier == com.example.game.engine.BossTier.OVERLORD_BOSS
                    val phaseLabel = when (hud.bossPhase) {
                        3 -> "P3 终焉"
                        2 -> "P2 狂暴"
                        else -> "P1"
                    }
                    val bossAccent = if (isOverlord) AmberGold else CrimsonMoon
                    PixelRpgFrame(
                        tier = RpgTier.SECTION,
                        backgroundColor = if (isOverlord) Color(0xF01C0C2A) else Color(0xEC1B0A16),
                        borderColor = if (hud.bossInvulnerable) AmberGold else bossAccent,
                        accentStripeColor = if (hud.bossInvulnerable) AmberGold else if (isOverlord) Color(0xFFC084FC) else CrimsonMoon,
                        cutSize = if (isOverlord) 6.dp else 5.dp,
                        showRivets = true,
                        modifier = Modifier.widthIn(min = if (isOverlord) 304.dp else 268.dp, max = if (isOverlord) 432.dp else 388.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (isOverlord) "♛ 终极首领 · ${hud.bossName ?: ""}" else "⚔ 精英首领 · ${hud.bossName ?: ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isOverlord) AmberGold else CrimsonMoon,
                                        fontWeight = FontWeight.Black
                                    )
                                    Surface(
                                        color = if (hud.bossPhase >= 3) CrimsonMoon.copy(alpha = 0.28f) else AmberGold.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = if (hud.bossInvulnerable) "$phaseLabel 无敌" else phaseLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (hud.bossInvulnerable) AmberGold else Color(0xFFFFB4C6),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text("${hud.bossHp}/${hud.bossMaxHp}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            }
                            Spacer(Modifier.height(4.dp))
                            val bossRatio = (hud.bossHp.toFloat() / hud.bossMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val bossCol = if (hud.bossInvulnerable) AmberGold else if (isOverlord) Color(0xFFE879F9) else CrimsonMoon
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (isOverlord) 11.dp else 9.dp)
                                    .clip(CutCornerShape(2.dp))
                                    .background(Color(0xFF230A18))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bossRatio)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                if (isOverlord) listOf(AmberGold, Color(0xFFE879F9), CrimsonMoon)
                                                else listOf(bossCol, bossCol.copy(alpha = 0.65f))
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bossRatio)
                                        .height(2.5.dp)
                                        .background(Color.White.copy(alpha = 0.35f))
                                )
                            }
                            if (hud.bossShieldHp > 0) {
                                Spacer(Modifier.height(3.dp))
                                LinearProgressIndicator(
                                    progress = { (hud.bossShieldHp.toFloat() / hud.bossMaxShieldHp.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
                                    color = CyberCyan,
                                    trackColor = Color(0xFF102030),
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                            val bgmTitle = bossBgmPlayer.currentTrackTitle
                            if (!bgmTitle.isNullOrBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "♪ $bgmTitle",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold.copy(alpha = 0.85f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (hud.bannerMessage != null) {
                    Surface(
                        color = SpireVoid.copy(alpha = 0.88f),
                        border = BorderStroke(1.2.dp, AmberGold.copy(alpha = 0.85f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = hud.bannerMessage ?: "",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Top-Right: FPS + Currency + Pause header row AND Expanding Weapon Switcher Rail grouped cleanly
            val coinIcon = remember { PixelSpriteAtlas.hudIcon("coin") }
            val shardIcon = remember { PixelSpriteAtlas.hudIcon("shard") }
            val pauseBmp = remember { PixelSpriteAtlas.hudIcon("pause_icon") }
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        PixelRpgFrame(
                            tier = RpgTier.CANVAS,
                            borderColor = EmeraldVital.copy(alpha = 0.45f),
                            backgroundColor = Color(0xCC0D0A1A),
                            cutSize = 3.dp,
                            showRivets = false
                        ) {
                            Text(
                                text = "${hud.fps}FPS",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.5.sp,
                                color = EmeraldVital,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        PixelRpgFrame(
                            tier = RpgTier.SECTION,
                            borderColor = Color(0xFF6B5E94),
                            backgroundColor = Color(0xE4120F24),
                            cutSize = 4.dp,
                            showRivets = false
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Image(
                                        bitmap = coinIcon,
                                        contentDescription = "金币",
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = "${hud.gold}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontSize = 15.sp,
                                        color = AmberGold,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Image(
                                        bitmap = shardIcon,
                                        contentDescription = "魂晶",
                                        filterQuality = FilterQuality.None,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = "+${hud.runShards}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontSize = 15.sp,
                                        color = Color(0xFFE4C6FF),
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                    PixelRpgFrame(
                        tier = RpgTier.SECTION,
                        borderColor = Color(0xFF6B5E94),
                        backgroundColor = Color(0xE0120F22),
                        cutSize = 4.dp,
                        showRivets = false
                    ) {
                        IconButton(
                            onClick = {
                                if (hasBlockingModal && !hud.isPaused) return@IconButton
                                engine.isPaused = !engine.isPaused
                                if (engine.isPaused) {
                                    feedbackManager.stopAll()
                                    engine.triggerAutoSave()
                                }
                                hud = engine.snapshotHud(measuredFps)
                            },
                            modifier = Modifier.testTag("pause_game_button")
                        ) {
                            if (hud.isPaused) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "继续",
                                    tint = AmberGold
                                )
                            } else {
                                Image(
                                    bitmap = pauseBmp,
                                    contentDescription = "暂停",
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // 3 Vertical Weapon Slots: active slot expands leftward with full details; inactive slots show ONLY icon
                QuickWeaponSwitchRail(
                    weapons = hud.weapons,
                    activeIndex = hud.activeWeaponIndex,
                    chargeRatio = hud.chargeRatio,
                    onSelectWeapon = { targetIdx ->
                        if (hasBlockingModal) return@QuickWeaponSwitchRail
                        engine.selectWeapon(targetIdx)
                        hud = engine.snapshotHud(measuredFps)
                    }
                )
            }

            // Enlarged contextual Weapon / SkillBook / Prop pickup card lifted clear of Android home gesture bar
            NearbyPickupInspectionOverlay(
                nearbySkillBookDrop = hud.nearbySkillBookDrop,
                nearbyWeaponDrop = hud.nearbyWeaponDrop,
                nearbyPrompt = hud.nearbyPrompt,
                nearbyPortal = hud.nearbyPortal,
                nextFloor = hud.floor + 1,
                bagFull = hud.weapons.size >= hud.maxBagSlots,
                activeWeapon = hud.weapons.getOrNull(hud.activeWeaponIndex),
                onInteractClick = {
                    if (hasBlockingModal) return@NearbyPickupInspectionOverlay
                    val hasDrop = engine.findNearbySkillBookDrop() != null || engine.findNearbyWeaponDrop() != null
                    val prop = engine.findNearbyProp()
                    when {
                        !hasDrop && prop?.kind == "anvil" -> {
                            if (prop.maxUses <= 0 || prop.remainingUses > 0) {
                                engine.isPaused = true
                                feedbackManager.stopAll()
                                showForgeModal = true
                            }
                        }
                        !hasDrop && prop?.kind == "merchant" -> {
                            engine.isPaused = true
                            feedbackManager.stopAll()
                            showMerchantModal = true
                        }
                        else -> {
                            engine.interactNearby()
                        }
                    }
                    hud = engine.snapshotHud(measuredFps)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 44.dp)
            )
        }

        // --- IN-RUN MODALS ---
        if (showBagModal) {
            BackpackModal(
                hud = hud,
                skinId = effectiveSkinId,
                onSelectWeapon = {
                    engine.selectWeapon(it)
                    hud = engine.snapshotHud(measuredFps)
                },
                onSwapWeaponSlots = { indexA, indexB ->
                    engine.swapWeaponSlots(indexA, indexB)
                    hud = engine.snapshotHud(measuredFps)
                },
                onDropWeapon = {
                    engine.dropWeaponFromBag(it)
                    hud = engine.snapshotHud(measuredFps)
                },
                onDismiss = {
                    showBagModal = false
                    engine.isPaused = false
                    hud = engine.snapshotHud(measuredFps)
                }
            )
        }

        if (showForgeModal) {
            ForgeAnvilModal(
                weapons = hud.weapons,
                activeIndex = hud.activeWeaponIndex,
                anvilUsesRemaining = hud.anvilUsesRemaining,
                anvilUsesMax = hud.anvilUsesMax,
                masteryStepBonus = hud.forgeMasteryStepBonus,
                onForge = { primaryIdx, catalystIndices ->
                    val outcome = engine.forgeWeapons(primaryIdx, catalystIndices)
                    hud = engine.snapshotHud(measuredFps)
                    outcome
                },
                onDismiss = {
                    showForgeModal = false
                    engine.isPaused = false
                    hud = engine.snapshotHud(measuredFps)
                }
            )
        }

        if (showMerchantModal) {
            MerchantShopModal(
                gold = hud.gold,
                merchantVariant = hud.merchantVariant,
                merchantOffers = hud.merchantOffers,
                merchantRefreshCost = hud.merchantRefreshCost,
                refreshesRemaining = hud.merchantRefreshRemaining,
                onBuyMerchantOffer = { offerId ->
                    val bought = engine.buyMerchantOffer(offerId)
                    hud = engine.snapshotHud(measuredFps)
                    if (bought && engine.pendingSkillBook != null) {
                        showMerchantModal = false
                    }
                },
                onRefreshMerchant = {
                    engine.refreshMerchantShop()
                    hud = engine.snapshotHud(measuredFps)
                },
                onDismiss = {
                    showMerchantModal = false
                    engine.isPaused = false
                    hud = engine.snapshotHud(measuredFps)
                }
            )
        }

        hud.pendingSkillBook?.let { newBook ->
            SkillBookLearnModal(
                newSkill = newBook,
                currentSkill1 = hud.equippedSkill1,
                currentSkill2 = hud.equippedSkill2,
                currentHeroId = hero.id,
                newlyUnlocked = engine.pendingSkillBookNewlyUnlocked,
                onReplaceSlot1 = {
                    engine.learnPendingSkillBook(1)
                    hud = engine.snapshotHud(measuredFps)
                },
                onReplaceSlot2 = {
                    engine.learnPendingSkillBook(2)
                    hud = engine.snapshotHud(measuredFps)
                },
                onDiscard = {
                    engine.discardPendingSkillBook()
                    hud = engine.snapshotHud(measuredFps)
                }
            )
        }

        hud.activeEvent?.let { evt ->
            RandomEventModal(
                event = evt,
                floor = hud.floor,
                onChoose = { opt ->
                    engine.resolveEventOption(opt)
                    hud = engine.snapshotHud(measuredFps)
                }
            )
        }

        if (hud.relicChoices.isNotEmpty()) {
            RelicPickModal(
                floorNext = hud.floor + 1,
                nextRoute = hud.pendingNextRoute,
                relics = hud.relicChoices,
                gold = hud.gold,
                rerollCost = hud.relicRerollCost,
                rerollAvailable = hud.relicRerollAvailable,
                isOverlordChoice = hud.isOverlordRelicChoice,
                onReroll = {
                    engine.rerollRelicChoices()
                    hud = engine.snapshotHud(measuredFps)
                },
                onSkip = {
                    engine.skipRelicAndAdvanceFloor()
                    hud = engine.snapshotHud(measuredFps)
                },
                onPick = { relic ->
                    engine.selectRelicAndAdvanceFloor(relic)
                    hud = engine.snapshotHud(measuredFps)
                }
            )
        }

        if (hud.pendingAwakeningOptions.isNotEmpty()) {
            SignatureAwakeningModal(
                weaponName = hud.weapons.firstOrNull { it.isSignature }?.template?.name ?: "专属武装",
                options = hud.pendingAwakeningOptions,
                onChoose = { branch ->
                    engine.chooseSignatureAwakening(branch)
                    hud = engine.snapshotHud(measuredFps)
                }
            )
        }

        if (hud.isPaused && !showBagModal && !showForgeModal && !showMerchantModal && !showKeybindEditor && !showCombatGuide && hud.pendingSkillBook == null && hud.pendingAwakeningOptions.isEmpty() && hud.activeEvent == null && hud.relicChoices.isEmpty() && hud.runSummary == null) {
            PauseOverlayModal(
                hud = hud,
                controlSettings = controlSettings,
                onUpdateControlSettings = { viewModel.updateControlSettings(it) },
                onOpenKeybindEditor = { showKeybindEditor = true },
                onOpenCombatGuide = { showCombatGuide = true },
                onResume = {
                    engine.isPaused = false
                    hud = engine.snapshotHud(measuredFps)
                },
                onSaveAndExit = {
                    feedbackManager.stopAll()
                    engine.triggerAutoSave()
                    onExitToLobby()
                },
                onSettleAndExit = {
                    feedbackManager.stopAll()
                    engine.isPaused = false
                    engine.abortAndSummarize()
                    hud = engine.snapshotHud(measuredFps)
                }
            )
        }

        if (showCombatGuide) {
            CombatGuideDialog(onDismiss = { showCombatGuide = false })
        }

        if (showKeybindEditor) {
            KeybindEditorModal(
                settings = controlSettings,
                onUpdateSettings = { viewModel.updateControlSettings(it) },
                onResetKeybinds = { viewModel.resetKeybinds() },
                onDismiss = { showKeybindEditor = false }
            )
        }

        hud.runSummary?.let { summary ->
            RunSummaryModal(
                summary = summary,
                onPlayAgain = onRestartRun,
                onBackToLobby = onExitToLobby
            )
        }
    }
    }
}

private val PixelGlyphs5x7: Map<Char, List<String>> = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    'C' to listOf("01110", "10001", "10000", "10000", "10000", "10001", "01110"),
    'O' to listOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
    'M' to listOf("10001", "11011", "10101", "10101", "10001", "10001", "10001"),
    'B' to listOf("11110", "10001", "10001", "11110", "10001", "10001", "11110"),
    'X' to listOf("10001", "10001", "01010", "00100", "01010", "10001", "10001")
)

private val PixelCrown5x4: List<String> = listOf(
    "10101",
    "11111",
    "11111",
    "11111"
)

private val PixelStar5x5: List<String> = listOf(
    "00100",
    "00100",
    "11111",
    "00100",
    "00100"
)

private val PixelFlame5x5A: List<String> = listOf(
    "00100",
    "01110",
    "11111",
    "11011",
    "01110"
)

private val PixelFlame5x5B: List<String> = listOf(
    "01000",
    "01110",
    "11111",
    "10111",
    "01110"
)

@Composable
private fun AnimatedComboCounter(
    comboCount: Int,
    comboTimerRatio: Float,
    modifier: Modifier = Modifier
) {
    val punchScale = remember { Animatable(1f) }
    LaunchedEffect(comboCount) {
        punchScale.snapTo(if (comboCount >= 100) 1.48f else 1.36f)
        punchScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    val tier = when {
        comboCount >= 250 -> 5
        comboCount >= 100 -> 4
        comboCount >= 50 -> 3
        comboCount >= 25 -> 2
        comboCount >= 10 -> 1
        else -> 0
    }

    val fxTransition = rememberInfiniteTransition(label = "combo_pixel_fx")
    val phase by fxTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (tier >= 5) 1200 else 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "combo_pixel_phase"
    )

    val rainbowSets = listOf(
        Triple(Color(0xFFFFFBEB), Color(0xFFFDE047), Color(0xFFD97706)),
        Triple(Color(0xFFFFE4E6), Color(0xFFFF4D6D), Color(0xFFBE123C)),
        Triple(Color(0xFFFAE8FF), Color(0xFFE879F9), Color(0xFF86198F)),
        Triple(Color(0xFFE0F2FE), Color(0xFF38BDF8), Color(0xFF0369A1))
    )
    val (highlightCol, primaryCol, shadeCol) = when (tier) {
        5 -> rainbowSets[(phase * 4f).toInt().coerceIn(0, 3)]
        4 -> Triple(Color(0xFFFEF9C3), Color(0xFFE879F9), Color(0xFF7E22CE))
        3 -> Triple(Color(0xFFFFCDD2), Color(0xFFFF1E56), Color(0xFF9F1239))
        2 -> Triple(Color(0xFFFEF08A), Color(0xFFFF4D6D), Color(0xFFB91C1C))
        1 -> Triple(Color(0xFFFEF9C3), Color(0xFFFBBF24), Color(0xFFB45309))
        else -> Triple(Color(0xFFE0F2FE), Color(0xFF38BDF8), Color(0xFF0284C7))
    }

    val numStr = comboCount.toString()
    val digitPx = when (tier) {
        5 -> 5.dp
        4 -> 4.5.dp
        3 -> 4.dp
        2 -> 4.dp
        else -> 3.5.dp
    }
    val labelPx = if (tier >= 3) 2.dp else 1.75.dp
    val canvasPadX = 12.dp
    val crownReserve = if (tier >= 4) digitPx * 4.5f else if (tier >= 2) digitPx * 2.5f else 6.dp
    val digitTotalW = digitPx * (numStr.length * 6 - 1)
    val labelTotalW = labelPx * (5 * 6 - 1)
    val contentW = digitTotalW + 8.dp + labelTotalW
    val totalW = contentW + canvasPadX * 2 + 8.dp
    val totalH = crownReserve + digitPx * 7 + 18.dp

    androidx.compose.foundation.Canvas(
        modifier = modifier
            .size(width = totalW, height = totalH)
            .graphicsLayer {
                scaleX = punchScale.value
                scaleY = punchScale.value
            }
            .testTag("combat_combo_badge")
    ) {
        val dPx = digitPx.toPx().toInt().coerceAtLeast(2).toFloat()
        val lPx = labelPx.toPx().toInt().coerceAtLeast(2).toFloat()
        val padX = canvasPadX.toPx().toInt().toFloat()
        val digitStartY = crownReserve.toPx().toInt().toFloat()
        val plateTop = digitStartY - dPx * 1.5f
        val plateLeft = (padX - dPx * 1.5f).coerceAtLeast(0f)
        val plateW = (contentW.toPx() + dPx * 3f).coerceAtMost(size.width - plateLeft)
        val plateH = dPx * 7f + 16.dp.toPx() + dPx * 2f

        val outlineCol = Color(0xFF090512)
        val animStep = (phase * 8f).toInt()
        val shimmerCol = (phase * (numStr.length * 6 + 10)).toInt() - 4

        fun drawPx(x: Float, y: Float, sz: Float, col: Color) {
            drawRect(
                color = col,
                topLeft = Offset(x.toInt().toFloat(), y.toInt().toFloat()),
                size = androidx.compose.ui.geometry.Size(sz, sz)
            )
        }

        fun drawBitmap(
            rows: List<String>,
            ox: Float,
            oy: Float,
            sz: Float,
            topCol: Color,
            midCol: Color,
            botCol: Color,
            outline: Boolean = true,
            shimmerOffsetX: Int? = null
        ) {
            if (outline) {
                for (r in rows.indices) {
                    val row = rows[r]
                    for (c in row.indices) {
                        if (row[c] != '1') continue
                        val gx = ox + c * sz
                        val gy = oy + r * sz
                        drawPx(gx - sz, gy, sz, outlineCol)
                        drawPx(gx + sz, gy, sz, outlineCol)
                        drawPx(gx, gy - sz, sz, outlineCol)
                        drawPx(gx, gy + sz, sz, outlineCol)
                        drawPx(gx + sz, gy + sz, sz, outlineCol)
                    }
                }
            }
            for (r in rows.indices) {
                val row = rows[r]
                val bandCol = when {
                    r <= 1 -> topCol
                    r <= 4 -> midCol
                    else -> botCol
                }
                for (c in row.indices) {
                    if (row[c] != '1') continue
                    val isGlint = shimmerOffsetX != null && (c + r) == shimmerOffsetX
                    drawPx(
                        ox + c * sz,
                        oy + r * sz,
                        sz,
                        if (isGlint) Color.White else bandCol
                    )
                }
            }
        }

        // Tier 4+: stepped pixel starburst rays behind badge
        if (tier >= 4) {
            val rayCenterX = plateLeft + plateW * 0.44f
            val rayCenterY = digitStartY + dPx * 3.5f
            val rayCount = if (tier >= 5) 10 else 6
            for (i in 0 until rayCount) {
                val ang = phase * (2f * kotlin.math.PI.toFloat()) + i * (2f * kotlin.math.PI.toFloat() / rayCount)
                val rayCol = if (tier >= 5) rainbowSets[(i + animStep) % rainbowSets.size].second else primaryCol
                for (step in 3..7) {
                    val rx = rayCenterX + kotlin.math.cos(ang) * step * (dPx * 1.45f)
                    val ry = rayCenterY + kotlin.math.sin(ang) * step * (dPx * 1.15f)
                    drawPx(rx, ry, dPx, rayCol.copy(alpha = if (step % 2 == 0) 0.52f else 0.28f))
                }
            }
        }

        // Tier 1+: stepped dark-purple arcade pixel backing plate with 1px inner rim & corner pixel studs
        if (tier >= 1) {
            val bUnit = dPx.coerceAtMost(4f)
            drawRect(outlineCol, Offset(plateLeft - bUnit, plateTop), androidx.compose.ui.geometry.Size(plateW + bUnit * 2, plateH))
            drawRect(outlineCol, Offset(plateLeft, plateTop - bUnit), androidx.compose.ui.geometry.Size(plateW, plateH + bUnit * 2))
            drawRect(Color(0xE8130B24), Offset(plateLeft, plateTop), androidx.compose.ui.geometry.Size(plateW, plateH))
            // Inner crisp pixel trim
            val rimCol = if (tier >= 4) Color(0xFFFDE047) else primaryCol
            drawRect(rimCol, Offset(plateLeft + bUnit, plateTop + bUnit), androidx.compose.ui.geometry.Size(plateW - bUnit * 2, bUnit))
            drawRect(rimCol.copy(alpha = 0.72f), Offset(plateLeft + bUnit, plateTop + plateH - bUnit * 2), androidx.compose.ui.geometry.Size(plateW - bUnit * 2, bUnit))
            drawRect(rimCol, Offset(plateLeft + bUnit, plateTop + bUnit), androidx.compose.ui.geometry.Size(bUnit, plateH - bUnit * 2))
            drawRect(rimCol, Offset(plateLeft + plateW - bUnit * 2, plateTop + bUnit), androidx.compose.ui.geometry.Size(bUnit, plateH - bUnit * 2))
            // 4 corner pixel studs
            drawPx(plateLeft + bUnit, plateTop + bUnit, bUnit, Color.White)
            drawPx(plateLeft + plateW - bUnit * 2, plateTop + bUnit, bUnit, Color.White)
            drawPx(plateLeft + bUnit, plateTop + plateH - bUnit * 2, bUnit, highlightCol)
            drawPx(plateLeft + plateW - bUnit * 2, plateTop + plateH - bUnit * 2, bUnit, highlightCol)
        }

        // Tier 2+: flickering pixel flames rising from top of the backing plate
        if (tier >= 2) {
            val flameCount = if (tier >= 5) 5 else if (tier >= 3) 4 else 3
            val fPx = (dPx * 0.75f).toInt().coerceAtLeast(2).toFloat()
            for (i in 0 until flameCount) {
                val fx = plateLeft + (i + 0.5f) * (plateW / flameCount) - fPx * 2.5f
                val fy = plateTop - fPx * 4.5f - if ((i + animStep) % 2 == 0) fPx else 0f
                val sprite = if ((i + animStep) % 2 == 0) PixelFlame5x5A else PixelFlame5x5B
                val fTop = if (tier >= 5) rainbowSets[(i + animStep) % rainbowSets.size].first else Color(0xFFFEF08A)
                val fMid = if (tier >= 5) rainbowSets[(i + animStep) % rainbowSets.size].second else Color(0xFFFF6B35)
                val fBot = if (tier >= 5) rainbowSets[(i + animStep) % rainbowSets.size].third else Color(0xFFDC2626)
                drawBitmap(sprite, fx, fy, fPx, fTop, fMid, fBot, outline = true)
            }
        }

        // Crisp integer-snapped 5x7 pixel combo digits with 3-band bevel & diagonal shimmer
        var cursorX = padX
        for (idx in numStr.indices) {
            val glyph = PixelGlyphs5x7[numStr[idx]] ?: PixelGlyphs5x7['0']!!
            val localShimmer = if (tier >= 1) shimmerCol - idx * 6 else null
            drawBitmap(
                rows = glyph,
                ox = cursorX,
                oy = digitStartY,
                sz = dPx,
                topCol = highlightCol,
                midCol = primaryCol,
                botCol = shadeCol,
                outline = true,
                shimmerOffsetX = localShimmer
            )
            cursorX += dPx * 6f
        }

        // Tier 4+: floating pixel crown centered above the digits
        if (tier >= 4) {
            val crownPx = (dPx * 0.85f).toInt().coerceAtLeast(2).toFloat()
            val crownX = padX + (numStr.length * dPx * 6f - dPx - crownPx * 5f) * 0.5f
            val crownY = plateTop - crownPx * 4.5f + if (animStep % 2 == 0) 0f else -crownPx * 0.5f
            drawBitmap(
                rows = PixelCrown5x4,
                ox = crownX,
                oy = crownY,
                sz = crownPx,
                topCol = Color(0xFFFFFBEB),
                midCol = Color(0xFFFDE047),
                botCol = Color(0xFFD97706),
                outline = true
            )
        }

        // Crisp pixel "COMBO" label aligned at the baseline beside the digits
        val labelWord = "COMBO"
        var lx = cursorX + 4.dp.toPx()
        val ly = digitStartY + dPx * 7f - lPx * 7f
        for (ch in labelWord) {
            val glyph = PixelGlyphs5x7[ch] ?: continue
            drawBitmap(
                rows = glyph,
                ox = lx,
                oy = ly,
                sz = lPx,
                topCol = Color.White,
                midCol = if (tier >= 4) Color(0xFFFDE047) else highlightCol,
                botCol = primaryCol,
                outline = true
            )
            lx += lPx * 6f
        }

        // Tier 3+: popping 8-bit cross-stars & orbiting pixel sparks
        if (tier >= 3) {
            val starCount = if (tier >= 5) 4 else 2
            val sPx = (lPx * 0.9f).toInt().coerceAtLeast(2).toFloat()
            for (k in 0 until starCount) {
                val ang = phase * (2f * kotlin.math.PI.toFloat()) * (if (k % 2 == 0) 1f else -1f) +
                    k * (2f * kotlin.math.PI.toFloat() / starCount)
                val sx = (plateLeft + plateW * 0.5f) + kotlin.math.cos(ang) * (plateW * 0.56f)
                val sy = (plateTop + plateH * 0.48f) + kotlin.math.sin(ang) * (plateH * 0.56f)
                val sCol = if (tier >= 5) rainbowSets[(k + animStep) % rainbowSets.size].second else highlightCol
                if ((animStep + k) % 2 == 0) {
                    drawBitmap(PixelStar5x5, sx - sPx * 2f, sy - sPx * 2f, sPx, Color.White, sCol, primaryCol, outline = true)
                } else {
                    drawPx(sx, sy, dPx, Color.White)
                }
            }
        }

        // Segmented 14-block pixel countdown bar right below digits
        val barTop = digitStartY + dPx * 7f + 6.dp.toPx()
        val barLeft = padX
        val segments = 14
        val barUnit = 2.dp.toPx().toInt().coerceAtLeast(2).toFloat()
        val barInnerW = (contentW.toPx()).coerceAtLeast(segments * 6f)
        val segStep = (barInnerW / segments).toInt().coerceAtLeast(3).toFloat()
        val segW = (segStep - barUnit).coerceAtLeast(2f)
        val barW = segments * segStep - barUnit
        val barH = if (tier >= 4) 8.dp.toPx() else 6.dp.toPx()
        val filledSegments = (comboTimerRatio.coerceIn(0f, 1f) * segments).toInt().coerceIn(0, segments)

        drawRect(outlineCol, Offset(barLeft - barUnit, barTop - barUnit), androidx.compose.ui.geometry.Size(barW + barUnit * 2, barH + barUnit * 2))
        drawRect(Color(0xFF1A102B), Offset(barLeft, barTop), androidx.compose.ui.geometry.Size(barW, barH))
        for (i in 0 until segments) {
            val sx = barLeft + i * segStep
            if (i < filledSegments) {
                val segCol = if (tier >= 5) rainbowSets[(i + animStep) % rainbowSets.size].second else primaryCol
                drawRect(segCol, Offset(sx, barTop), androidx.compose.ui.geometry.Size(segW, barH))
                drawRect(Color.White.copy(alpha = 0.72f), Offset(sx, barTop), androidx.compose.ui.geometry.Size(segW, barUnit * 0.8f))
            } else {
                drawRect(Color(0xFF281A3E), Offset(sx, barTop), androidx.compose.ui.geometry.Size(segW, barH))
            }
        }
    }
}

@Composable
private fun TopLeftBagButton(
    weaponCount: Int,
    maxBagSlots: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bagBmp = remember { PixelSpriteAtlas.hudIcon("bag") }
    PixelRpgFrame(
        onClick = if (enabled) onClick else null,
        tier = RpgTier.SECTION,
        borderColor = Color(0xFF746B9C),
        backgroundColor = Color(0xDE131024),
        cutSize = 5.dp,
        showRivets = false,
        modifier = modifier
            .size(width = 58.dp, height = 72.dp)
            .testTag("open_forge_button")
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                bitmap = bagBmp,
                contentDescription = "背包",
                filterQuality = FilterQuality.None,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$weaponCount/$maxBagSlots",
                style = MaterialTheme.typography.labelSmall,
                color = if (weaponCount >= maxBagSlots) AmberGold else Color(0xFFDDE4F7),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickWeaponSwitchRail(
    weapons: List<WeaponInstance>,
    activeIndex: Int,
    chargeRatio: Float,
    onSelectWeapon: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val lockIcon = remember { PixelSpriteAtlas.hudIcon("lock") }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.End
    ) {
        for (slotIdx in 0 until 3) {
            val mappedIndex = if (slotIdx < weapons.size) slotIdx else -1
            val wpn = weapons.getOrNull(mappedIndex)
            val isSelected = mappedIndex >= 0 && mappedIndex == activeIndex

            val slotModifier = if (isSelected && wpn != null) {
                Modifier
                    .animateContentSize()
                    .heightIn(min = 50.dp)
                    .widthIn(min = 178.dp, max = 248.dp)
                    .testTag("quick_weapon_slot_$slotIdx")
            } else {
                Modifier
                    .animateContentSize()
                    .size(44.dp)
                    .testTag("quick_weapon_slot_$slotIdx")
            }

            PixelRpgFrame(
                onClick = {
                    if (mappedIndex >= 0) {
                        onSelectWeapon(mappedIndex)
                    }
                },
                tier = RpgTier.SECTION,
                backgroundColor = when {
                    wpn == null -> Color(0x70101424)
                    wpn.rarity == com.example.game.catalog.WeaponRarity.SUPREME && isSelected -> Color(0xF22D1C08)
                    isSelected -> Color(0xE8161124)
                    else -> Color(0xD8121426)
                },
                borderColor = when {
                    wpn == null -> Color(0x555C7A9E)
                    wpn.rarity == com.example.game.catalog.WeaponRarity.SUPREME -> Color(0xFFFFE066)
                    isSelected -> wpn.rarity.color
                    else -> wpn.rarity.color.copy(alpha = 0.55f)
                },
                accentStripeColor = if (isSelected && wpn != null) wpn.rarity.color else null,
                cutSize = 4.dp,
                showRivets = false,
                modifier = slotModifier
            ) {
                if (isSelected && wpn != null) {
                    val bmp = remember(wpn.template.id) { PixelSpriteAtlas.weaponSprite(wpn.template) }
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("active_weapon_hud_chip"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(wpn.rarity.color.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = wpn.displayName,
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.fillMaxSize().padding(2.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "[${wpn.rarityDisplayLabel}] ${wpn.displayName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = wpn.rarity.color,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 128.dp)
                                )
                                if (wpn.isSignature) {
                                    Surface(
                                        color = AmberGold.copy(alpha = 0.22f),
                                        border = BorderStroke(0.8.dp, AmberGold.copy(alpha = 0.85f)),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Image(
                                                bitmap = lockIcon,
                                                contentDescription = "专属",
                                                filterQuality = FilterQuality.None,
                                                modifier = Modifier.size(9.dp)
                                            )
                                            Text(
                                                text = "专属",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AmberGold,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 8.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${wpn.template.trajectory.label} · 攻击 ${wpn.effectiveDamage}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 2
                                )
                            }
                            if (wpn.template.trajectory == WeaponTrajectory.CHARGE_BEAM && chargeRatio > 0.02f) {
                                Spacer(Modifier.height(1.dp))
                                LinearProgressIndicator(
                                    progress = { chargeRatio.coerceIn(0f, 1f) },
                                    color = if (chargeRatio >= 0.92f) AmberGold else CyberCyan,
                                    trackColor = SpireVoid,
                                    modifier = Modifier.width(120.dp).height(4.dp).clip(RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                } else {
                    // Inactive or empty slot: strictly icon-only (zero text/number clutter)
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (wpn != null) {
                            val bmp = remember(wpn.template.id) { PixelSpriteAtlas.weaponSprite(wpn.template) }
                            Image(
                                bitmap = bmp,
                                contentDescription = wpn.displayName,
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.fillMaxSize().padding(6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopVitalHud(hud: HudSnapshot, skinId: String, modifier: Modifier = Modifier) {
    val skin = remember(skinId) { HeroCatalog.skinById(skinId) }
    val avatar = remember(hud.hero.id, skinId) { PixelSpriteAtlas.heroineSprite(hud.hero.id, skinId) }
    val heartIcon = remember { PixelSpriteAtlas.hudIcon("heart") }
    val shieldIcon = remember { PixelSpriteAtlas.hudIcon("shield") }
    val energyIcon = remember { PixelSpriteAtlas.hudIcon("energy") }

    PixelRpgFrame(
        modifier = modifier.width(272.dp),
        tier = RpgTier.SECTION,
        borderColor = skin.accentColor.copy(alpha = 0.85f),
        backgroundColor = Color(0xDF120F24),
        cutSize = 5.dp,
        showRivets = true
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeroBustPortrait(
                bitmap = avatar,
                contentDescription = hud.hero.name,
                accentColor = skin.accentColor,
                modifier = Modifier.size(56.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                PixelVitalBar(heartIcon, "血量", hud.hp, hud.maxHp, CrimsonMoon)
                PixelVitalBar(shieldIcon, "护盾", hud.shield, hud.maxShield, AmberGold)
                PixelVitalBar(energyIcon, "蓝量", hud.energy, hud.maxEnergy, CyberCyan)
            }
        }
    }
}

@Composable
private fun ForgeAnvilModal(
    weapons: List<WeaponInstance>,
    activeIndex: Int,
    anvilUsesRemaining: Int,
    anvilUsesMax: Int,
    masteryStepBonus: Float = 0f,
    onForge: (primaryIndex: Int, catalystIndices: List<Int>) -> ForgeOutcome,
    onDismiss: () -> Unit
) {
    var primaryIdx by remember { mutableStateOf<Int?>(if (weapons.isNotEmpty()) 0 else null) }
    var catalystIndices by remember { mutableStateOf<List<Int>>(if (weapons.size >= 2) listOf(1) else emptyList()) }
    var lastOutcome by remember { mutableStateOf<ForgeOutcome?>(null) }
    var forgeFxEvent by remember { mutableStateOf<CelebrationFxEvent?>(null) }
    val anvilExhausted = anvilUsesMax > 0 && anvilUsesRemaining <= 0
    LaunchedEffect(weapons.size) {
        if ((primaryIdx ?: -1) !in weapons.indices) {
            primaryIdx = weapons.indices.firstOrNull()
        }
        catalystIndices = catalystIndices.filter { it in weapons.indices && it != primaryIdx }.take(2)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.84f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.fillMaxWidth(0.93f).widthIn(max = 780.dp),
            tier = RpgTier.SECTION,
            borderColor = AmberGold
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Handyman, contentDescription = "星炉锻造台", tint = AmberGold)
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "星炉锻造台",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberGold,
                                    fontWeight = FontWeight.Bold
                                )
                                if (anvilUsesMax > 0) {
                                    Surface(
                                        color = if (anvilExhausted) CrimsonMoon.copy(alpha = 0.25f) else CyberCyan.copy(alpha = 0.20f),
                                        border = BorderStroke(1.dp, if (anvilExhausted) CrimsonMoon else CyberCyan),
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = if (anvilExhausted) "炉火已熄灭 (0/$anvilUsesMax)" else "剩余次数 $anvilUsesRemaining/$anvilUsesMax",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (anvilExhausted) Color(0xFFFF9FB2) else CyberCyan,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "支持 1主武 + 1~2祭品锻造；三把神话武器共鸣可突破至【太初】至高品质（失败主武保底+2）。",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_forge_button")) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = TextSecondary)
                    }
                }

                lastOutcome?.let { out ->
                    Surface(
                        color = when {
                            out.success -> EmeraldVital.copy(alpha = 0.16f)
                            out.primaryUpgradeBonus > 0 -> AmberGold.copy(alpha = 0.18f)
                            else -> CrimsonMoon.copy(alpha = 0.18f)
                        },
                        border = BorderStroke(
                            1.2.dp,
                            when {
                                out.success -> EmeraldVital
                                out.primaryUpgradeBonus > 0 -> AmberGold
                                else -> CrimsonMoon
                            }
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("forge_outcome_banner")
                    ) {
                        Text(
                            text = out.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                out.success -> EmeraldVital
                                out.primaryUpgradeBonus > 0 -> AmberGold
                                else -> Color(0xFFFF9FB2)
                            },
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LazyColumn(
                        modifier = Modifier.weight(1.28f).height(215.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        itemsIndexed(weapons) { idx, wpn ->
                            val isPrimary = idx == primaryIdx
                            val catPos = catalystIndices.indexOf(idx)
                            val isCatalyst = catPos >= 0
                            val wpnBmp = remember(wpn.template.id) { PixelSpriteAtlas.weaponSprite(wpn.template) }
                            PixelRpgFrame(
                                tier = RpgTier.SLOT,
                                backgroundColor = when {
                                    isPrimary -> AmberGold.copy(alpha = 0.20f)
                                    isCatalyst -> ArcaneViolet.copy(alpha = 0.22f)
                                    else -> SpireSurfaceElevated
                                },
                                borderColor = when {
                                    isPrimary -> AmberGold
                                    isCatalyst -> ArcaneViolet
                                    else -> wpn.rarity.color.copy(alpha = 0.65f)
                                },
                                accentStripeColor = wpn.rarity.color,
                                cutSize = 4.dp,
                                showRivets = false,
                                onClick = {
                                    when {
                                        isPrimary -> primaryIdx = null
                                        isCatalyst -> catalystIndices = catalystIndices.filter { it != idx }
                                        wpn.isSignature -> primaryIdx = idx
                                        primaryIdx == null -> primaryIdx = idx
                                        catalystIndices.size < 2 -> catalystIndices = catalystIndices + idx
                                        else -> catalystIndices = listOf(catalystIndices[1], idx)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("forge_weapon_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(wpn.rarity.color.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            bitmap = wpnBmp,
                                            contentDescription = wpn.displayName,
                                            contentScale = ContentScale.Fit,
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier.fillMaxSize().padding(3.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "[${wpn.rarityDisplayLabel}] ${wpn.displayName}${if (idx == activeIndex) " (装备中)" else ""}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = wpn.rarity.color,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val affixStr = if (wpn.affixes.isNotEmpty()) "  ${wpn.affixes.joinToString("/") { it.label }}" else ""
                                        Text(
                                            text = "${wpn.template.trajectory.label} · 攻击 ${wpn.effectiveDamage} · 弹体 ${wpn.effectiveProjectileCount}$affixStr",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    if (isPrimary) {
                                        Surface(color = AmberGold.copy(alpha = 0.25f), shape = RoundedCornerShape(5.dp)) {
                                            Text("主武", style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    } else if (isCatalyst) {
                                        Surface(color = ArcaneViolet.copy(alpha = 0.28f), shape = RoundedCornerShape(5.dp)) {
                                            Text("祭品${catPos + 1}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD8B4FE), fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                    if (wpn.isSignature) {
                                        val lockIcon = remember { PixelSpriteAtlas.hudIcon("lock") }
                                        Surface(
                                            color = AmberGold.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.75f)),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Image(
                                                    bitmap = lockIcon,
                                                    contentDescription = "专属绑定",
                                                    filterQuality = FilterQuality.None,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text("专属", style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.Black)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1.02f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val wPrimary = primaryIdx?.let { weapons.getOrNull(it) }
                        val wCatalysts = catalystIndices.mapNotNull { weapons.getOrNull(it) }
                        val preview = if (wPrimary != null && wCatalysts.isNotEmpty()) {
                            WeaponCatalog.previewForge(wPrimary, wCatalysts, masteryStepBonus)
                        } else null

                        Surface(
                            color = SpireVoid,
                            border = BorderStroke(1.2.dp, preview?.targetRarity?.color ?: SpireBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (preview != null && wPrimary != null) {
                                    val rateColor = when {
                                        preview.isGuaranteed || preview.successChance >= 0.65f -> EmeraldVital
                                        preview.successChance >= 0.30f -> AmberGold
                                        else -> CrimsonMoon
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "最高 [${preview.targetRarity.label}] ${preview.resultNamePreview}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = preview.targetRarity.color,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            color = rateColor.copy(alpha = 0.2f),
                                            border = BorderStroke(1.dp, rateColor),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (preview.isGuaranteed) "100% 必定成功" else "升阶概率 ${preview.formattedTotalSuccess()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = rateColor,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (preview.resultTemplateId.isNotBlank()) {
                                        val targetTpl = remember(preview.resultTemplateId) {
                                            com.example.game.catalog.WeaponCatalog.templateById(preview.resultTemplateId)
                                        }
                                        val targetBmp = remember(targetTpl.id) { PixelSpriteAtlas.weaponSprite(targetTpl) }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(targetTpl.baseRarity.color.copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Image(
                                                bitmap = targetBmp,
                                                contentDescription = targetTpl.name,
                                                contentScale = ContentScale.Fit,
                                                filterQuality = FilterQuality.None,
                                                modifier = Modifier.size(34.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "预计产物：[${targetTpl.baseRarity.label}] ${targetTpl.name}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = targetTpl.baseRarity.color,
                                                    fontWeight = FontWeight.Black,
                                                    maxLines = 1
                                                )
                                                val mRatio = (preview.masteryCurrent.toFloat() / preview.masteryMax.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                Text(
                                                    text = "熟练度 ${preview.masteryCurrent}/${preview.masteryMax}（失败+${preview.masteryGainOnFail}）· 阶数差 ${if (preview.stageDelta >= 0) "+" else ""}${preview.stageDelta} · 品质差 ${if (preview.rarityGap >= 0) "-${preview.rarityGap}" else "+${-preview.rarityGap}"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 8.5.sp,
                                                    color = TextSecondary
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(5.dp)
                                                        .clip(RoundedCornerShape(3.dp))
                                                        .background(Color(0x44FFFFFF))
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(mRatio)
                                                            .fillMaxHeight()
                                                            .background(if (mRatio >= 1f) AmberGold else CyberCyan)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (wPrimary.guaranteedSupremeNext) {
                                            Surface(
                                                color = AmberGold.copy(alpha = 0.25f),
                                                border = BorderStroke(1.dp, AmberGold),
                                                shape = RoundedCornerShape(5.dp)
                                            ) {
                                                Text(
                                                    text = "★ 三神话保底：下次必成！",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AmberGold,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (wPrimary.forgeMastery > 0) {
                                            Surface(
                                                color = CyberCyan.copy(alpha = 0.18f),
                                                border = BorderStroke(1.dp, CyberCyan),
                                                shape = RoundedCornerShape(5.dp)
                                            ) {
                                                Text(
                                                    text = "熟练度 ${wPrimary.forgeMastery}/${preview.masteryMax} (+${String.format(java.util.Locale.US, "%.1f", preview.masteryBonus * 100f)}%)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CyberCyan,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Surface(
                                            color = EmeraldVital.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, EmeraldVital.copy(alpha = 0.7f)),
                                            shape = RoundedCornerShape(5.dp)
                                        ) {
                                            Text(
                                                text = "预计继承强化 +${preview.inheritedUpgradeLevel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldVital,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        items(preview.outcomes) { outcome ->
                                            val isFail = outcome.tierGain <= 0
                                            val isSupreme = outcome.targetRarity == com.example.game.catalog.WeaponRarity.SUPREME
                                            val isJackpot = outcome.tierGain >= 2 && outcome.probability < 0.05f
                                            val chipColor = when {
                                                isFail -> TextSecondary
                                                isSupreme || isJackpot -> AmberGold
                                                else -> outcome.targetRarity.color
                                            }
                                            val labelText = if (isFail) {
                                                "不升阶 ${outcome.formattedPercent()}"
                                            } else {
                                                "${if (isSupreme || isJackpot) "★" else "→"}${outcome.targetRarity.label} ${outcome.formattedPercent()}"
                                            }
                                            Surface(
                                                color = chipColor.copy(alpha = if (isFail) 0.14f else 0.20f),
                                                border = BorderStroke(1.dp, chipColor.copy(alpha = 0.72f)),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = labelText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = chipColor,
                                                    fontWeight = if (isSupreme || isJackpot) FontWeight.Black else FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = preview.breakdown.joinToString("  "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberCyan
                                    )
                                    Text(
                                        text = "已选祭品 ${wCatalysts.size}/2；未升阶时祭品碎裂返还金币与魂晶，主武器始终保留。",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                } else {
                                    Text("阶梯星炉预览", style = MaterialTheme.typography.labelLarge, color = AmberGold, fontWeight = FontWeight.Bold)
                                    Text(
                                        "选择 1 把主武器及 1~2 把祭品，查看各品质升阶概率分布。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        val canForgeNow = !anvilExhausted &&
                            primaryIdx != null &&
                            wCatalysts.isNotEmpty() &&
                            wCatalysts.none { it.isSignature }
                        RpgGameButton(
                            onClick = {
                                val a = primaryIdx
                                val cats = catalystIndices
                                if (a != null && cats.isNotEmpty()) {
                                    val res = onForge(a, cats)
                                    lastOutcome = res
                                    forgeFxEvent = if (res.success && res.forgedWeapon != null) {
                                        val fw = res.forgedWeapon
                                        val isHigh = fw.rarity >= com.example.game.catalog.WeaponRarity.MYTHIC
                                        CelebrationFxEvent(
                                            id = System.nanoTime(),
                                            kind = if (isHigh) CelebrationKind.FORGE_MYTHIC else CelebrationKind.FORGE_SUCCESS,
                                            title = when (fw.rarity) {
                                                com.example.game.catalog.WeaponRarity.SUPREME -> "✦ 太初神兵诞世！"
                                                com.example.game.catalog.WeaponRarity.MYTHIC -> "✦ 神话神兵诞世！"
                                                else -> "★ 锻造升阶成功！"
                                            },
                                            subtitle = "[${fw.rarityDisplayLabel}] ${fw.displayName}",
                                            accentColor = fw.rarity.color
                                        )
                                    } else {
                                        CelebrationFxEvent(
                                            id = System.nanoTime(),
                                            kind = CelebrationKind.FORGE_FAIL,
                                            title = if (res.primaryUpgradeBonus > 0) "★ 三神话保底强化 +${res.primaryUpgradeBonus}" else "✖ 星炉未触发升阶",
                                            subtitle = "祭品化作 +${res.refundGold}金 +${res.refundShards}魂晶（主武保留）",
                                            accentColor = if (res.primaryUpgradeBonus > 0) AmberGold else CrimsonMoon
                                        )
                                    }
                                    primaryIdx = 0
                                    catalystIndices = emptyList()
                                }
                            },
                            enabled = canForgeNow,
                            containerColor = AmberGold,
                            contentColor = SpireVoid,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("confirm_synthesize_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "开炉锻造", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = when {
                                    anvilExhausted -> "炉火已熄灭"
                                    preview != null -> "开炉锻造 (升阶 ${preview.formattedTotalSuccess()})"
                                    else -> "开炉锻造"
                                },
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        UiCelebrationOverlay(
            event = forgeFxEvent,
            onFinished = { forgeFxEvent = null }
        )
    }
}

@Composable
private fun MerchantShopModal(
    gold: Int,
    merchantVariant: Int = 0,
    merchantOffers: List<InRunShopOffer>,
    merchantRefreshCost: Int,
    refreshesRemaining: Int,
    onBuyMerchantOffer: (String) -> Unit,
    onRefreshMerchant: () -> Unit,
    onDismiss: () -> Unit
) {
    val (merchName, merchTitle, merchGreeting) = remember(merchantVariant) { PixelSpriteAtlas.merchantProfile(merchantVariant) }
    val merchBmp = remember(merchantVariant) { PixelSpriteAtlas.merchantSprite(merchantVariant) }
    var dialogLine by remember(merchantVariant) { mutableStateOf(merchGreeting) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.85f))
            .consumeAllPointerEvents()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 780.dp)
                .fillMaxHeight(0.88f)
                .heightIn(max = 460.dp),
            tier = RpgTier.CANVAS,
            borderColor = EmeraldVital,
            showRivets = true
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // LEFT: Full-body Pixel Anime Merchant Girl showcase + reactive speech bubble
                PixelRpgFrame(
                    tier = RpgTier.SECTION,
                    borderColor = AmberGold.copy(alpha = 0.72f),
                    backgroundColor = Color(0xEC16122B),
                    cutSize = 5.dp,
                    showRivets = false,
                    modifier = Modifier.weight(0.32f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = merchName,
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberGold,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = merchTitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldVital,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(CutCornerShape(5.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF0A0817), Color(0xFF1F1938), Color(0xFF0E0B1C))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = merchBmp,
                                contentDescription = merchName,
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.fillMaxSize().padding(6.dp)
                            )
                        }
                        Surface(
                            color = Color(0xFF0D0A1B),
                            border = BorderStroke(1.dp, EmeraldVital.copy(alpha = 0.55f)),
                            shape = CutCornerShape(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = dialogLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // RIGHT: Scrollable 5-offer varied Gold Shop shelf
                Column(
                    modifier = Modifier.weight(0.68f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Storefront, contentDescription = "地牢行商", tint = EmeraldVital)
                            Text("地牢行商 · 珍奇货架", style = MaterialTheme.typography.titleMedium, color = EmeraldVital, fontWeight = FontWeight.Black)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_merchant_button")) {
                            Icon(Icons.Default.Close, contentDescription = "关闭", tint = TextSecondary)
                        }
                    }
                    InRunMerchantShopPane(
                        gold = gold,
                        refreshCost = merchantRefreshCost,
                        refreshesRemaining = refreshesRemaining,
                        maxRefreshes = RoguelikeEngine.MAX_MERCHANT_REFRESHES,
                        offers = merchantOffers,
                        onBuyOffer = { id ->
                            onBuyMerchantOffer(id)
                            dialogLine = "「好眼光！合作愉快，祝你在尖塔里大杀四方~」"
                        },
                        onRefreshShop = {
                            onRefreshMerchant()
                            dialogLine = "「铛铛！刚刚帮你换了一批全新的货色哦！」"
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun RandomEventModal(
    event: SpireRandomEvent,
    floor: Int,
    onChoose: (com.example.game.catalog.EventOption) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.86f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.fillMaxWidth(0.78f).widthIn(max = 580.dp),
            tier = RpgTier.SECTION,
            borderColor = AmberGold
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = CrimsonMoon.copy(alpha = 0.24f), shape = RoundedCornerShape(6.dp)) {
                        Text(event.tag, style = MaterialTheme.typography.labelMedium, color = CrimsonMoon, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                    Text(event.title, style = MaterialTheme.typography.titleLarge, color = AmberGold, fontWeight = FontWeight.Bold)
                }
                Text(event.narrative, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    event.options.forEachIndexed { idx, opt ->
                        val oddsHint = when (opt.outcome) {
                            com.example.game.catalog.EventOutcomeType.SACRIFICE_FOR_LEGENDARY ->
                                com.example.game.catalog.EventAndAchievementCatalog.describeEventWeaponOdds(floor, isCursedVault = false)
                            com.example.game.catalog.EventOutcomeType.CURSED_TREASURE ->
                                com.example.game.catalog.EventAndAchievementCatalog.describeEventWeaponOdds(floor, isCursedVault = true)
                            else -> null
                        }
                        PixelRpgFrame(
                            tier = RpgTier.SLOT,
                            borderColor = opt.accentColor,
                            accentStripeColor = opt.accentColor,
                            backgroundColor = SpireSurfaceElevated,
                            cutSize = 4.dp,
                            showRivets = false,
                            onClick = { onChoose(opt) },
                            modifier = Modifier.fillMaxWidth().testTag("event_option_$idx")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(opt.title, style = MaterialTheme.typography.titleMedium, color = opt.accentColor, fontWeight = FontWeight.Bold)
                                Text(opt.desc, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                if (oddsHint != null) {
                                    Text(oddsHint, style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignatureAwakeningModal(
    weaponName: String,
    options: List<com.example.game.catalog.SignatureAwakeningOption>,
    onChoose: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.88f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.fillMaxWidth(0.84f).widthIn(max = 640.dp),
            tier = RpgTier.CANVAS,
            borderColor = AmberGold,
            accentStripeColor = AmberGold,
            showRivets = true
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("★ 专属武装觉醒 · $weaponName", style = MaterialTheme.typography.titleLarge, color = AmberGold, fontWeight = FontWeight.Black)
                Text("选择一项永久觉醒分支，本局内强化保留至锻造升阶！", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    options.forEach { opt ->
                        PixelRpgFrame(
                            tier = RpgTier.SLOT,
                            borderColor = opt.accentColor,
                            accentStripeColor = opt.accentColor,
                            backgroundColor = SpireSurfaceElevated,
                            cutSize = 5.dp,
                            showRivets = true,
                            onClick = { onChoose(opt.branch) },
                            modifier = Modifier.weight(1f).height(152.dp).testTag("awaken_branch_${opt.branch}")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text(opt.title, style = MaterialTheme.typography.titleMedium, color = opt.accentColor, fontWeight = FontWeight.Black)
                                        Surface(color = opt.accentColor.copy(alpha = 0.20f), shape = RoundedCornerShape(4.dp)) {
                                            Text(opt.tag, fontSize = 9.sp, color = opt.accentColor, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                    Text(opt.desc, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                }
                                RpgGameButton(
                                    onClick = { onChoose(opt.branch) },
                                    containerColor = opt.accentColor,
                                    contentColor = SpireVoid,
                                    modifier = Modifier.fillMaxWidth().height(36.dp)
                                ) { Text("觉醒此分支", fontWeight = FontWeight.Black) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelicPickModal(
    floorNext: Int,
    nextRoute: RoomRouteKind = RoomRouteKind.STANDARD,
    relics: List<RoguelikeRelic>,
    gold: Int,
    rerollCost: Int,
    rerollAvailable: Boolean,
    isOverlordChoice: Boolean = false,
    onReroll: () -> Unit,
    onSkip: () -> Unit,
    onPick: (RoguelikeRelic) -> Unit
) {
    var actionLocked by remember(relics) { mutableStateOf(false) }
    val routeAccent = Color(nextRoute.accentHex)
    val modalBorder = if (isOverlordChoice) Color(0xFFFF4D6D) else AmberGold
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isOverlordChoice) Color(0xEC16060F) else SpireVoid.copy(alpha = 0.86f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.fillMaxWidth(0.86f).widthIn(max = 680.dp),
            tier = RpgTier.SECTION,
            borderColor = modalBorder,
            accentStripeColor = if (isOverlordChoice) AmberGold else null,
            showRivets = true
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isOverlordChoice) {
                            "♛ 王座赐福 · 终极首领专属强力增益"
                        } else {
                            "选择一项增益  前往第 $floorNext 层 · ${nextRoute.label}"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isOverlordChoice) Color(0xFFFFE066) else AmberGold,
                        fontWeight = FontWeight.Black
                    )
                    Surface(
                        color = routeAccent.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, routeAccent),
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        Text(
                            text = if (isOverlordChoice) "首领赐福" else nextRoute.shortTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOverlordChoice) Color(0xFFFFE066) else routeAccent,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = if (isOverlordChoice) {
                        "击败终极首领的王座恩赐：双属性强力增益（下一层：${nextRoute.label} · ${nextRoute.desc}）"
                    } else nextRoute.desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOverlordChoice) Color(0xFFFFD6A5) else TextSecondary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    relics.forEachIndexed { idx, relic ->
                        PixelRpgFrame(
                            tier = RpgTier.SLOT,
                            borderColor = relic.accentColor,
                            accentStripeColor = if (isOverlordChoice) AmberGold else relic.accentColor,
                            backgroundColor = if (isOverlordChoice) Color(0xEE220D1A) else SpireSurfaceElevated,
                            cutSize = 5.dp,
                            showRivets = isOverlordChoice,
                            onClick = {
                                if (!actionLocked) {
                                    actionLocked = true
                                    onPick(relic)
                                }
                            },
                            modifier = Modifier.weight(1f).height(152.dp).testTag("relic_pick_$idx")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(relic.name, style = MaterialTheme.typography.titleMedium, color = relic.accentColor, fontWeight = FontWeight.Bold)
                                    Surface(color = relic.accentColor.copy(alpha = 0.22f), shape = RoundedCornerShape(5.dp)) {
                                        Text(
                                            text = relic.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = relic.accentColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(relic.desc, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Text("选择增益 →", style = MaterialTheme.typography.labelMedium, color = AmberGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RpgGameButton(
                        onClick = onReroll,
                        enabled = rerollAvailable && gold >= rerollCost,
                        containerColor = CyberCyan,
                        contentColor = SpireVoid,
                        modifier = Modifier.weight(1f).height(42.dp).testTag("relic_reroll_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新增益", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (rerollAvailable) "刷新选项 (${rerollCost}金币)" else "本层已刷新",
                            fontWeight = FontWeight.Black
                        )
                    }
                    RpgGameButton(
                        onClick = onSkip,
                        containerColor = Color(0xFF2B2244),
                        contentColor = EmeraldVital,
                        borderColor = EmeraldVital,
                        modifier = Modifier.weight(1f).height(42.dp).testTag("relic_skip_button")
                    ) {
                        Text("放弃换补给 (+80金币 & 血量+25%)", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseOverlayModal(
    hud: HudSnapshot,
    controlSettings: PlayerControlSettings,
    onUpdateControlSettings: ((PlayerControlSettings) -> PlayerControlSettings) -> Unit,
    onOpenKeybindEditor: () -> Unit,
    onOpenCombatGuide: () -> Unit,
    onResume: () -> Unit,
    onSaveAndExit: () -> Unit,
    onSettleAndExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.84f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.width(440.dp),
            tier = RpgTier.SECTION,
            borderColor = AmberGold.copy(alpha = 0.90f)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("暂停菜单", style = MaterialTheme.typography.titleLarge, color = AmberGold, fontWeight = FontWeight.Bold)
                    Text(
                        "F${hud.floor}  击杀 ${hud.kills}  增益 ${hud.relicsOwned.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                // Inline Master & SFX Volume Sliders
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("总音量", style = MaterialTheme.typography.labelLarge, color = TextPrimary, modifier = Modifier.width(52.dp))
                    Slider(
                        value = controlSettings.masterVolume,
                        onValueChange = { v -> onUpdateControlSettings { it.copy(masterVolume = v.coerceIn(0f, 1f)) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold),
                        modifier = Modifier.weight(1f).testTag("pause_master_volume_slider")
                    )
                    Text("${(controlSettings.masterVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = AmberGold, modifier = Modifier.width(36.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("音效", style = MaterialTheme.typography.labelLarge, color = TextPrimary, modifier = Modifier.width(52.dp))
                    Slider(
                        value = controlSettings.sfxVolume,
                        onValueChange = { v -> onUpdateControlSettings { it.copy(sfxVolume = v.coerceIn(0f, 1f)) } },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan),
                        modifier = Modifier.weight(1f).testTag("pause_sfx_volume_slider")
                    )
                    Text("${(controlSettings.sfxVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = CyberCyan, modifier = Modifier.width(36.dp))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val anyFloating = controlSettings.floatingMoveJoystick || controlSettings.floatingAimJoystick
                    OutlinedButton(
                        onClick = { onUpdateControlSettings { it.copy(floatingMoveJoystick = !anyFloating, floatingAimJoystick = !anyFloating) } },
                        border = BorderStroke(1.dp, if (anyFloating) AmberGold else SpireBorder),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pause_floating_joystick_button")
                    ) {
                        Icon(
                            Icons.Default.TouchApp,
                            contentDescription = "摇杆模式",
                            tint = if (anyFloating) AmberGold else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (anyFloating) "悬浮摇杆" else "固定摇杆",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (anyFloating) AmberGold else TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = { onUpdateControlSettings { it.copy(hapticsEnabled = !it.hapticsEnabled) } },
                        border = BorderStroke(1.dp, if (controlSettings.hapticsEnabled) EmeraldVital else SpireBorder),
                        modifier = Modifier.weight(0.9f).height(48.dp)
                    ) {
                        Icon(
                            Icons.Default.Vibration,
                            contentDescription = "震动",
                            tint = if (controlSettings.hapticsEnabled) EmeraldVital else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (controlSettings.hapticsEnabled) "震动开" else "震动关",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (controlSettings.hapticsEnabled) EmeraldVital else TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenKeybindEditor,
                        border = BorderStroke(1.dp, CyberCyan),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pause_keybind_button")
                    ) {
                        Icon(Icons.Default.OpenWith, contentDescription = "键位", tint = CyberCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("键位布局", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                    }
                }

                RpgGameButton(
                    onClick = onOpenCombatGuide,
                    containerColor = Color(0xFF1F1B38),
                    contentColor = CyberCyan,
                    borderColor = CyberCyan.copy(alpha = 0.72f),
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                ) {
                    Text("战斗操作与机制指南", fontWeight = FontWeight.Bold)
                }

                RpgGameButton(
                    onClick = onResume,
                    containerColor = AmberGold,
                    contentColor = SpireVoid,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button")
                ) {
                    Text("继续战斗", fontWeight = FontWeight.Black)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RpgGameButton(
                        onClick = onSaveAndExit,
                        containerColor = EmeraldVital,
                        contentColor = SpireVoid,
                        modifier = Modifier.weight(1.25f).height(48.dp).testTag("save_and_exit_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = "保存并返回", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("保存进度回营地", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onSettleAndExit,
                        border = BorderStroke(1.dp, CrimsonMoon),
                        modifier = Modifier.weight(0.9f).height(48.dp).testTag("settle_exit_button")
                    ) {
                        Text("提前结算", color = CrimsonMoon)
                    }
                }
            }
        }
    }
}

@Composable
private fun RunSummaryModal(
    summary: RunSummary,
    onPlayAgain: () -> Unit,
    onBackToLobby: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.88f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.widthIn(min = 380.dp, max = 560.dp).heightIn(max = 430.dp),
            tier = RpgTier.CANVAS,
            borderColor = if (summary.victory) AmberGold else CrimsonMoon,
            showRivets = true
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (summary.victory) "征服尖塔！" else "探索结束",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (summary.victory) AmberGold else CrimsonMoon,
                        fontWeight = FontWeight.Black
                    )
                    Surface(
                        color = SpireVoid,
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        Text(
                            text = summary.difficultyLabel,
                            fontSize = 10.sp,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    SummaryStat("到达层数", "F${summary.floorReached}", CyberCyan)
                    SummaryStat("战绩积分", "${summary.score}", AmberGold)
                    SummaryStat("击败敌人", "${summary.kills}", CrimsonMoon)
                    SummaryStat("最高连击", "${summary.maxCombo}", Color(0xFFFF8C42))
                    SummaryStat("带回魂晶", "+${summary.shardsEarned}", ArcaneViolet)
                }
                if (summary.weaponSummaries.isNotEmpty() || summary.unlockedBookNames.isNotEmpty() || summary.equipmentObtained.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (summary.weaponSummaries.isNotEmpty()) {
                            item {
                                Surface(
                                    color = SpireVoid.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("本局武装 (${summary.weaponSummaries.size}把)", style = MaterialTheme.typography.labelSmall, color = CyberCyan, fontWeight = FontWeight.Bold)
                                        Text(summary.weaponSummaries.joinToString("  ·  "), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                    }
                                }
                            }
                        }
                        if (summary.unlockedBookNames.isNotEmpty()) {
                            item {
                                Surface(
                                    color = SpireVoid.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("永久解锁秘籍 (${summary.unlockedBookNames.size}本)", style = MaterialTheme.typography.labelSmall, color = ArcaneViolet, fontWeight = FontWeight.Bold)
                                        Text(summary.unlockedBookNames.joinToString("  ·  ") { "《$it》" }, style = MaterialTheme.typography.labelSmall, color = Color(0xFFE9D5FF))
                                    }
                                }
                            }
                        }
                        if (summary.equipmentObtained.isNotEmpty()) {
                            item {
                                Surface(
                                    color = SpireVoid.copy(alpha = 0.85f),
                                    border = BorderStroke(1.2.dp, AmberGold.copy(alpha = 0.8f)),
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "本局获得装备 (${summary.equipmentObtained.size}件，已全部入库)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AmberGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        summary.equipmentObtained.forEach { eq ->
                                            Text(
                                                text = "[${eq.rarity.label}] ${eq.name} (${eq.slot.label})  ${eq.primaryDisplayText()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = eq.rarity.color,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = "战利品已存入营地，战绩榜已同步更新。",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onBackToLobby,
                        border = BorderStroke(1.dp, SpireBorder),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("summary_lobby_button")
                    ) {
                        Text("回营地", color = TextPrimary)
                    }
                    RpgGameButton(
                        onClick = onPlayAgain,
                        containerColor = AmberGold,
                        contentColor = SpireVoid,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("summary_retry_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "再来一局", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("再来一局", fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
