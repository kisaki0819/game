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
import com.example.game.engine.GameMode
import com.example.game.engine.HudSnapshot
import com.example.game.engine.MetaBonuses
import com.example.game.engine.RoguelikeEngine
import com.example.game.engine.RunSummary
import com.example.game.render.GameCanvasRenderer
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.modals.BackpackModal
import com.example.ui.modals.InRunMerchantShopPane
import com.example.ui.modals.NearbyPickupInspectionOverlay
import com.example.ui.modals.SkillBookLearnModal
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.ComboDisplayFamily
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

    val engine = remember(seed, hero.id, effectiveSkinId, pet.id, effectivePetLevel, effectivePetSkinId, mode, savedRun?.savedAtMillis) {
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
            onSkillBookUnlocked = { skill -> viewModel.unlockSkillBook(skill.id) }
        )
    }

    var frameTick by remember { mutableLongStateOf(0L) }
    var measuredFps by remember { mutableIntStateOf(profile.targetFps.toInt()) }
    var hud by remember { mutableStateOf(engine.snapshotHud(measuredFps)) }
    var showBagModal by remember { mutableStateOf(false) }
    var showForgeModal by remember { mutableStateOf(false) }
    var showMerchantModal by remember { mutableStateOf(false) }
    var showKeybindEditor by remember { mutableStateOf(false) }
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

    LaunchedEffect(hud.bossName, hud.floor, hud.runSummary != null) {
        when {
            hud.runSummary != null -> bossBgmPlayer.stopBgm()
            hud.bossName != null -> bossBgmPlayer.playMode(BgmMode.BOSS)
            else -> bossBgmPlayer.playMode(BgmMode.BATTLE_TENSE, (hud.floor - 1).coerceAtLeast(0) % 3)
        }
    }

    val hasMandatoryChoiceModal = hud.pendingSkillBook != null || hud.activeEvent != null || hud.relicChoices.isNotEmpty()
    val hasBlockingModal = showBagModal || showForgeModal || showMerchantModal || showKeybindEditor ||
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
                engine.pendingSkillBook != null ||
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
                    val phaseLabel = when (hud.bossPhase) {
                        3 -> "P3 终焉"
                        2 -> "P2 狂暴"
                        else -> "P1"
                    }
                    PixelRpgFrame(
                        tier = RpgTier.SECTION,
                        backgroundColor = Color(0xEC1B0A16),
                        borderColor = if (hud.bossInvulnerable) AmberGold else CrimsonMoon,
                        accentStripeColor = if (hud.bossInvulnerable) AmberGold else CrimsonMoon,
                        cutSize = 5.dp,
                        showRivets = true,
                        modifier = Modifier.widthIn(min = 264.dp, max = 384.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "☠ ${hud.bossName ?: ""}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CrimsonMoon,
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
                            val bossCol = if (hud.bossInvulnerable) AmberGold else CrimsonMoon
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(9.dp)
                                    .clip(CutCornerShape(2.dp))
                                    .background(Color(0xFF230A18))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(bossRatio)
                                        .fillMaxHeight()
                                        .background(Brush.verticalGradient(listOf(bossCol, bossCol.copy(alpha = 0.65f))))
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
                bagFull = hud.weapons.size >= hud.maxBagSlots,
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
                relics = hud.relicChoices,
                onPick = { relic ->
                    engine.selectRelicAndAdvanceFloor(relic)
                    hud = engine.snapshotHud(measuredFps)
                }
            )
        }

        if (hud.isPaused && !showBagModal && !showForgeModal && !showMerchantModal && !showKeybindEditor && hud.pendingSkillBook == null && hud.activeEvent == null && hud.relicChoices.isEmpty() && hud.runSummary == null) {
            PauseOverlayModal(
                hud = hud,
                controlSettings = controlSettings,
                onUpdateControlSettings = { viewModel.updateControlSettings(it) },
                onOpenKeybindEditor = { showKeybindEditor = true },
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

@Composable
private fun AnimatedComboCounter(
    comboCount: Int,
    comboTimerRatio: Float,
    modifier: Modifier = Modifier
) {
    val punchScale = remember { Animatable(1f) }
    LaunchedEffect(comboCount) {
        punchScale.snapTo(if (comboCount >= 100) 1.56f else 1.44f)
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

    val fxTransition = rememberInfiniteTransition(label = "combo_fx")
    val phase by fxTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (tier >= 5) 1400 else 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "combo_phase"
    )
    val pulse by fxTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "combo_pulse"
    )

    val (primaryColor, gradientColors) = when (tier) {
        5 -> {
            val palette = listOf(Color(0xFFFDE047), Color(0xFFFF4D6D), Color(0xFFE879F9), Color(0xFF38BDF8), Color(0xFFFDE047))
            val shift = (phase * 4f).toInt().coerceIn(0, 3)
            Color(0xFFFDE047) to listOf(palette[shift], palette[shift + 1], palette[(shift + 2) % palette.size])
        }
        4 -> Color(0xFFE879F9) to listOf(Color(0xFFFDE047), Color(0xFFE879F9), Color(0xFF38BDF8))
        3 -> Color(0xFFFF1E56) to listOf(Color(0xFFFF9EBB), Color(0xFFFF1E56))
        2 -> CrimsonMoon to listOf(Color(0xFFFFD166), CrimsonMoon)
        1 -> AmberGold to listOf(Color(0xFFFFF3B0), AmberGold)
        else -> CyberCyan to listOf(Color(0xFFE0F2FE), CyberCyan)
    }

    val numberSize = when (tier) {
        5 -> 64.sp
        4 -> 60.sp
        3 -> 55.sp
        2 -> 50.sp
        1 -> 46.sp
        else -> 42.sp
    }
    val barHeight = when {
        tier >= 5 -> 9.dp
        tier >= 4 -> 8.dp
        tier >= 3 -> 7.dp
        else -> 6.dp
    }
    val sparkCount = when (tier) {
        5 -> 12
        4 -> 8
        3 -> 6
        2 -> 4
        else -> 0
    }

    Box(
        modifier = modifier
            .padding(top = 2.dp, start = 2.dp)
            .graphicsLayer {
                scaleX = punchScale.value
                scaleY = punchScale.value
                rotationZ = if (tier >= 4) -5f else -4f
            }
            .testTag("combat_combo_badge")
    ) {
        // Escalating live aura / rotating starlight rays / orbiting pixel sparks behind high combos
        if (tier >= 2) {
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = if (tier >= 3) 0.95f else 0.72f }
            ) {
                val cx = size.width * 0.36f
                val cy = size.height * 0.45f
                if (tier >= 3) {
                    val auraR = (size.minDimension * (0.72f + tier * 0.14f)) * pulse
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = if (tier >= 5) 0.42f else 0.30f),
                                gradientColors.last().copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = auraR
                        ),
                        radius = auraR,
                        center = Offset(cx, cy)
                    )
                }
                if (tier >= 4) {
                    val rayCount = if (tier >= 5) 10 else 6
                    val rot = phase * (2f * kotlin.math.PI.toFloat())
                    for (i in 0 until rayCount) {
                        val ang = rot + i * (2f * kotlin.math.PI.toFloat() / rayCount)
                        val rInner = 16.dp.toPx()
                        val rOuter = (42.dp.toPx() + tier * 5.dp.toPx()) * pulse
                        drawLine(
                            color = gradientColors[i % gradientColors.size].copy(alpha = if (tier >= 5) 0.55f else 0.38f),
                            start = Offset(cx + kotlin.math.cos(ang) * rInner, cy + kotlin.math.sin(ang) * rInner),
                            end = Offset(cx + kotlin.math.cos(ang) * rOuter, cy + kotlin.math.sin(ang) * rOuter),
                            strokeWidth = if (i % 2 == 0) 2.6.dp.toPx() else 1.4.dp.toPx()
                        )
                    }
                }
                for (i in 0 until sparkCount) {
                    val ang = phase * (2f * kotlin.math.PI.toFloat()) * (if (i % 2 == 0) 1f else -1f) +
                        i * (2f * kotlin.math.PI.toFloat() / sparkCount)
                    val rx = (size.width * 0.46f) + (i % 3) * 4.dp.toPx()
                    val ry = (size.height * 0.48f) + (i % 2) * 5.dp.toPx()
                    val sx = cx + kotlin.math.cos(ang) * rx
                    val sy = cy + kotlin.math.sin(ang) * ry
                    val sz = if (tier >= 5 && i % 2 == 0) 5.dp.toPx() else 3.5.dp.toPx()
                    drawRect(
                        color = gradientColors[i % gradientColors.size].copy(alpha = 0.92f),
                        topLeft = Offset(sx - sz * 0.5f, sy - sz * 0.5f),
                        size = androidx.compose.ui.geometry.Size(sz, sz)
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.Start) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val baseNumberStyle = TextStyle(
                        fontFamily = ComboDisplayFamily,
                        fontSize = numberSize,
                        lineHeight = numberSize,
                        letterSpacing = 2.sp
                    )
                    val outlineOffsets = listOf(
                        Pair(-2.5.dp, -2.5.dp),
                        Pair(2.5.dp, -2.5.dp),
                        Pair(-2.5.dp, 2.5.dp),
                        Pair(2.5.dp, 2.5.dp),
                        Pair(0.dp, 3.dp)
                    )
                    for ((ox, oy) in outlineOffsets) {
                        Text(
                            text = "$comboCount",
                            style = baseNumberStyle,
                            color = Color(0xFF0A0514),
                            modifier = Modifier.offset(x = ox, y = oy)
                        )
                    }
                    Text(
                        text = "$comboCount",
                        style = baseNumberStyle.copy(
                            brush = Brush.verticalGradient(gradientColors),
                            shadow = Shadow(
                                color = primaryColor.copy(alpha = 0.92f),
                                offset = Offset(0f, 0f),
                                blurRadius = (12f + tier * 5f)
                            )
                        )
                    )
                }

                Text(
                    text = "COMBO",
                    style = TextStyle(
                        fontFamily = ComboDisplayFamily,
                        fontSize = if (tier >= 4) 26.sp else 24.sp,
                        lineHeight = if (tier >= 4) 26.sp else 24.sp,
                        letterSpacing = 1.5.sp,
                        shadow = Shadow(
                            color = if (tier >= 3) primaryColor.copy(alpha = 0.85f) else Color.Black,
                            offset = Offset(1.5f, 1.5f),
                            blurRadius = if (tier >= 3) 10f else 4f
                        )
                    ),
                    color = if (tier >= 5) Color(0xFFFEF08A) else if (tier >= 4) Color(0xFFF5D0FE) else Color.White,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .width((136 + tier * 6).dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(barHeight / 2))
                    .background(Color(0xCC0D0718))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(comboTimerRatio.coerceIn(0f, 1f))
                        .height(barHeight)
                        .clip(RoundedCornerShape(barHeight / 2))
                        .background(Brush.horizontalGradient(colors = gradientColors + Color.White))
                )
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
                    isSelected -> Color(0xE8161124)
                    else -> Color(0xD8121426)
                },
                borderColor = when {
                    wpn == null -> Color(0x555C7A9E)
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
                            Surface(
                                color = when {
                                    isPrimary -> AmberGold.copy(alpha = 0.18f)
                                    isCatalyst -> ArcaneViolet.copy(alpha = 0.22f)
                                    else -> SpireSurfaceElevated
                                },
                                border = BorderStroke(
                                    1.3.dp,
                                    when {
                                        isPrimary -> AmberGold
                                        isCatalyst -> ArcaneViolet
                                        else -> wpn.rarity.color.copy(alpha = 0.65f)
                                    }
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        when {
                                            isPrimary -> primaryIdx = null
                                            isCatalyst -> catalystIndices = catalystIndices.filter { it != idx }
                                            wpn.isSignature -> primaryIdx = idx
                                            primaryIdx == null -> primaryIdx = idx
                                            catalystIndices.size < 2 -> catalystIndices = catalystIndices + idx
                                            else -> catalystIndices = listOf(catalystIndices[1], idx)
                                        }
                                    }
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
                            WeaponCatalog.previewForge(wPrimary, wCatalysts)
                        } else null

                        Surface(
                            color = SpireVoid,
                            border = BorderStroke(1.2.dp, preview?.targetRarity?.color ?: SpireBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (preview != null) {
                                    val rateColor = when {
                                        preview.successChance >= 0.65f -> EmeraldVital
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
                                                text = "升阶概率 ${preview.formattedTotalSuccess()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = rateColor,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
                        Surface(
                            onClick = { onChoose(opt) },
                            color = SpireSurfaceElevated,
                            border = BorderStroke(1.2.dp, opt.accentColor),
                            shape = RoundedCornerShape(10.dp),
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
private fun RelicPickModal(
    floorNext: Int,
    relics: List<RoguelikeRelic>,
    onPick: (RoguelikeRelic) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.86f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.fillMaxWidth(0.84f).widthIn(max = 660.dp),
            tier = RpgTier.SECTION,
            borderColor = AmberGold
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("选择一项增益  前往第 $floorNext 层", style = MaterialTheme.typography.titleLarge, color = AmberGold, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    relics.forEachIndexed { idx, relic ->
                        Surface(
                            onClick = { onPick(relic) },
                            color = SpireSurfaceElevated,
                            border = BorderStroke(1.5.dp, relic.accentColor),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(148.dp).testTag("relic_pick_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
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
                    OutlinedButton(
                        onClick = { onUpdateControlSettings { it.copy(floatingMoveJoystick = !it.floatingMoveJoystick) } },
                        border = BorderStroke(1.dp, if (controlSettings.floatingMoveJoystick) AmberGold else SpireBorder),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("pause_floating_joystick_button")
                    ) {
                        Icon(
                            Icons.Default.TouchApp,
                            contentDescription = "摇杆模式",
                            tint = if (controlSettings.floatingMoveJoystick) AmberGold else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (controlSettings.floatingMoveJoystick) "悬浮摇杆" else "固定摇杆",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (controlSettings.floatingMoveJoystick) AmberGold else TextSecondary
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
            modifier = Modifier.widthIn(min = 360.dp, max = 480.dp),
            tier = RpgTier.SECTION,
            borderColor = if (summary.victory) AmberGold else CrimsonMoon
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (summary.victory) "征服尖塔！" else "探索结束",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (summary.victory) AmberGold else CrimsonMoon,
                    fontWeight = FontWeight.Black
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    SummaryStat("到达层数", "F${summary.floorReached}", CyberCyan)
                    SummaryStat("战绩积分", "${summary.score}", AmberGold)
                    SummaryStat("击败敌人", "${summary.kills}", CrimsonMoon)
                    SummaryStat("带回魂晶", "+${summary.shardsEarned}", ArcaneViolet)
                }
                if (summary.equipmentObtained.isNotEmpty()) {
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
                                text = "本局获得装备 (${summary.equipmentObtained.size}件，已入库)",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberGold,
                                fontWeight = FontWeight.Bold
                            )
                            summary.equipmentObtained.take(3).forEach { eq ->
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
