package com.example.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Inventory2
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PlayerControlSettings
import com.example.data.SavedRunState
import com.example.data.UserProfile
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
    val effectiveHeroId = savedRun?.heroId ?: profile.selectedHeroId
    val effectiveSkinId = savedRun?.skinId ?: profile.selectedSkinId
    val effectivePetId = savedRun?.petId ?: profile.selectedPetId
    val effectivePetLevel = savedRun?.petLevel ?: petProgress.levelOf(effectivePetId)
    val effectivePetSkinId = savedRun?.petSkinId?.takeIf { it.isNotBlank() } ?: petProgress.equippedSkinIdFor(effectivePetId)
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
            petSkinId = effectivePetSkinId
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
                if (!engine.isPaused && hud.bossName != null && hud.runSummary == null) {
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

    LaunchedEffect(hud.bossName) {
        if (hud.bossName != null && hud.runSummary == null) {
            bossBgmPlayer.startBossBgm()
        } else {
            bossBgmPlayer.stopBossBgm()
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
            bossBgmPlayer.stopBossBgm()
        } else if (hud.isPaused || showBagModal || showForgeModal || showMerchantModal || showKeybindEditor || hasMandatoryChoiceModal) {
            bossBgmPlayer.pauseBgm()
        } else if (hud.bossName != null) {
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
                weaponCount = hud.weapons.size,
                maxBagSlots = hud.maxBagSlots,
                releaseToFireMode = activeWeaponRef?.template?.trajectory?.releaseToFire == true,
                enabled = !hasBlockingModal,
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
                onDashClick = { if (!hasBlockingModal) engine.triggerDash() },
                onOpenForgeClick = {
                    if (hasBlockingModal) return@CustomizableCombatControls
                    engine.isPaused = true
                    feedbackManager.stopAll()
                    showBagModal = true
                    hud = engine.snapshotHud(measuredFps)
                }
            )

            // Top-Left: Pixel-Icon RPG Vital HUD + Active Weapon Chip directly below
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TopVitalHud(
                    hud = hud,
                    skinId = effectiveSkinId
                )
                // STRICTLY PRESERVED (Item 二.2): keep top-left active weapon card, restyled with PixelRpgFrame
                val activeWpn = hud.weapons.getOrNull(hud.activeWeaponIndex)
                if (activeWpn != null) {
                    val wpnBmp = remember(activeWpn.template.id) { PixelSpriteAtlas.weaponSprite(activeWpn.template) }
                    val lockIcon = remember { PixelSpriteAtlas.hudIcon("lock") }
                    PixelRpgFrame(
                        onClick = {
                            if (hasBlockingModal) return@PixelRpgFrame
                            engine.isPaused = true
                            feedbackManager.stopAll()
                            showBagModal = true
                            hud = engine.snapshotHud(measuredFps)
                        },
                        tier = RpgTier.SECTION,
                        borderColor = activeWpn.rarity.color,
                        accentStripeColor = activeWpn.rarity.color,
                        backgroundColor = Color(0xE0120F24),
                        cutSize = 4.dp,
                        showRivets = false,
                        modifier = Modifier.testTag("active_weapon_hud_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(activeWpn.rarity.color.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = wpnBmp,
                                    contentDescription = activeWpn.displayName,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize().padding(2.dp)
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "[${activeWpn.rarity.label}] ${activeWpn.displayName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = activeWpn.rarity.color,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (activeWpn.isSignature) {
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
                                                    modifier = Modifier.size(10.dp)
                                                )
                                                Text(
                                                    text = "专属",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AmberGold,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 9.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "${activeWpn.template.trajectory.label}  攻${activeWpn.effectiveDamage}  ${hud.weapons.size}/${hud.maxBagSlots}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                if (activeWpn.template.trajectory == WeaponTrajectory.CHARGE_BEAM && hud.chargeRatio > 0.02f) {
                                    Spacer(Modifier.height(2.dp))
                                    LinearProgressIndicator(
                                        progress = { hud.chargeRatio.coerceIn(0f, 1f) },
                                        color = if (hud.chargeRatio >= 0.92f) AmberGold else CyberCyan,
                                        trackColor = SpireVoid,
                                        modifier = Modifier.width(120.dp).height(5.dp).clip(RoundedCornerShape(3.dp))
                                    )
                                }
                            }
                        }
                    }
                }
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

            // Top-Right: Small FPS badge at very top + larger prominent Currency pill below, beside Pause
            val coinIcon = remember { PixelSpriteAtlas.hudIcon("coin") }
            val shardIcon = remember { PixelSpriteAtlas.hudIcon("shard") }
            val pauseBmp = remember { PixelSpriteAtlas.hudIcon("pause_icon") }
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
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

            // Right-Edge: 3 Vertical Quick Weapon Switcher Frames right below Pause (tightened to stay clear of Attack joystick!)
            QuickWeaponSwitchRail(
                weapons = hud.weapons,
                activeIndex = hud.activeWeaponIndex,
                onSelectWeapon = { targetIdx ->
                    if (hasBlockingModal) return@QuickWeaponSwitchRail
                    engine.selectWeapon(targetIdx)
                    hud = engine.snapshotHud(measuredFps)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = if (controlSettings.controlScale > 1.1f) 46.dp else 52.dp)
            )

            // Tactical Pixel Minimap (top-right, neatly left of weapon rail below currency pill)
            PixelTacticalMinimap(
                engine = engine,
                frameTick = frameTick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 60.dp, end = 60.dp)
            )

            // Giant, unmistakable arcade COMBO display cleanly below the minimap
            if (hud.comboCount >= 2) {
                AnimatedComboCounter(
                    comboCount = hud.comboCount,
                    comboTimerRatio = hud.comboTimerRatio,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 138.dp, end = 60.dp)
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
                            engine.isPaused = true
                            feedbackManager.stopAll()
                            showForgeModal = true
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
                weapons = hud.weapons,
                activeIndex = hud.activeWeaponIndex,
                maxBagSlots = hud.maxBagSlots,
                ownedRelics = hud.relicsOwned,
                onSelectWeapon = {
                    engine.selectWeapon(it)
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
                onForge = { primaryIdx, catalystIdx ->
                    val outcome = engine.forgeWeapons(primaryIdx, catalystIdx)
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
                merchantOffers = hud.merchantOffers,
                merchantRefreshCost = hud.merchantRefreshCost,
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

@Composable
private fun AnimatedComboCounter(
    comboCount: Int,
    comboTimerRatio: Float,
    modifier: Modifier = Modifier
) {
    val punchScale = remember { Animatable(1f) }
    LaunchedEffect(comboCount) {
        punchScale.snapTo(1.48f)
        punchScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    val (comboColor, rankLabel) = when {
        comboCount >= 50 -> Color(0xFFFF1E56) to "超神连斩!!"
        comboCount >= 25 -> CrimsonMoon to "势不可挡!"
        comboCount >= 10 -> AmberGold to "手感火热!"
        else -> CyberCyan to "连击!"
    }
    val numberSize = when {
        comboCount >= 50 -> 66.sp
        comboCount >= 20 -> 60.sp
        else -> 54.sp
    }

    Column(
        modifier = modifier
            .padding(top = 4.dp, end = 6.dp)
            .graphicsLayer {
                scaleX = punchScale.value
                scaleY = punchScale.value
                rotationZ = -6f
            }
            .testTag("combat_combo_badge"),
        horizontalAlignment = Alignment.End
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Crisp dark stroke halo behind giant display numeral for 100% legibility over action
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
                        shadow = Shadow(
                            color = comboColor.copy(alpha = 0.85f),
                            offset = Offset(0f, 0f),
                            blurRadius = 16f
                        )
                    ),
                    color = comboColor
                )
            }

            Column(
                modifier = Modifier.padding(bottom = 6.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "COMBO",
                    style = TextStyle(
                        fontFamily = ComboDisplayFamily,
                        fontSize = 24.sp,
                        lineHeight = 24.sp,
                        letterSpacing = 1.5.sp,
                        shadow = Shadow(
                            color = Color.Black,
                            offset = Offset(2f, 2f),
                            blurRadius = 4f
                        )
                    ),
                    color = Color.White
                )
                Surface(
                    color = Color(0xE816081F),
                    border = BorderStroke(1.2.dp, comboColor),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = rankLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = comboColor,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))
        // Live combo decay bar so players can see how much time remains before combo resets
        Box(
            modifier = Modifier
                .width(136.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xCC0D0718))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(comboTimerRatio.coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(comboColor.copy(alpha = 0.7f), comboColor, Color.White)
                        )
                    )
            )
        }
    }
}

@Composable
private fun QuickWeaponSwitchRail(
    weapons: List<WeaponInstance>,
    activeIndex: Int,
    onSelectWeapon: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val lockIcon = remember { PixelSpriteAtlas.hudIcon("lock") }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (slotIdx in 0 until 3) {
            val mappedIndex = when {
                slotIdx < 2 -> if (slotIdx < weapons.size) slotIdx else -1
                weapons.size <= 2 -> -1
                weapons.size == 3 -> 2
                else -> if (activeIndex >= 2) activeIndex else 2
            }
            val wpn = weapons.getOrNull(mappedIndex)
            val isSelected = mappedIndex >= 0 && mappedIndex == activeIndex
            val extraOverflowCount = if (slotIdx == 2 && weapons.size > 3) weapons.size - 2 else 0

            PixelRpgFrame(
                onClick = {
                    if (mappedIndex >= 0) {
                        val nextTarget = if (slotIdx == 2 && weapons.size > 3 && isSelected) {
                            val cycled = activeIndex + 1
                            if (cycled >= weapons.size) 2 else cycled
                        } else {
                            mappedIndex
                        }
                        onSelectWeapon(nextTarget)
                    }
                },
                tier = RpgTier.SECTION,
                backgroundColor = when {
                    wpn == null -> Color(0x70101424)
                    isSelected -> wpn.rarity.color.copy(alpha = 0.28f)
                    else -> Color(0xD8121426)
                },
                borderColor = when {
                    wpn == null -> Color(0x665C7A9E)
                    isSelected -> wpn.rarity.color
                    else -> wpn.rarity.color.copy(alpha = 0.55f)
                },
                cutSize = 4.dp,
                showRivets = false,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("quick_weapon_slot_$slotIdx")
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (wpn != null) {
                        val bmp = remember(wpn.template.id) { PixelSpriteAtlas.weaponSprite(wpn.template) }
                        Image(
                            bitmap = bmp,
                            contentDescription = wpn.displayName,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize().padding(7.dp)
                        )
                        if (wpn.isSignature) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xDD1A1205))
                                    .padding(horizontal = 3.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Image(
                                    bitmap = lockIcon,
                                    contentDescription = "专属武器",
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.size(8.dp)
                                )
                                Text(
                                    text = "专",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 8.sp
                                )
                            }
                        } else {
                            Text(
                                text = "${mappedIndex + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) Color.White else TextSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        if (extraOverflowCount > 1) {
                            Text(
                                text = "+${extraOverflowCount - 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.sp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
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
                PixelVitalBar(heartIcon, "生命", hud.hp, hud.maxHp, CrimsonMoon)
                PixelVitalBar(shieldIcon, "护盾", hud.shield, hud.maxShield, AmberGold)
                PixelVitalBar(energyIcon, "能量", hud.energy, hud.maxEnergy, CyberCyan)
            }
        }
    }
}

@Composable
private fun PixelVitalBar(
    iconBitmap: androidx.compose.ui.graphics.ImageBitmap,
    iconDescription: String,
    value: Int,
    maxVal: Int,
    color: Color
) {
    val ratio = (value.toFloat() / maxVal.coerceAtLeast(1)).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(
            bitmap = iconBitmap,
            contentDescription = iconDescription,
            filterQuality = FilterQuality.None,
            modifier = Modifier.size(16.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(12.dp)
                .clip(CutCornerShape(2.dp))
                .background(Color(0xFF07050E))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(12.dp)
                    .clip(CutCornerShape(2.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(color.copy(alpha = 0.98f), color, color.copy(alpha = 0.62f))
                        )
                    )
            )
            // Top pixel highlight stripe
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.36f))
            )
            // Crisp quarter-bar arcade ticks
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
                repeat(3) {
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0x55080512)))
                }
            }
        }
        Text(
            text = "$value/$maxVal",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(50.dp)
        )
    }
}

@Composable
private fun BackpackModal(
    weapons: List<WeaponInstance>,
    activeIndex: Int,
    maxBagSlots: Int,
    ownedRelics: List<RoguelikeRelic>,
    onSelectWeapon: (Int) -> Unit,
    onDropWeapon: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.84f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.fillMaxWidth(0.86f).widthIn(max = 680.dp),
            tier = RpgTier.SECTION,
            borderColor = CyberCyan.copy(alpha = 0.90f)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Inventory2, contentDescription = "背包", tint = CyberCyan)
                        Text(
                            text = "行囊 (${weapons.size}/$maxBagSlots)",
                            style = MaterialTheme.typography.titleMedium,
                            color = CyberCyan,
                            fontWeight = FontWeight.Bold
                        )
                        RpgGameButton(
                            onClick = { selectedTab = 0 },
                            containerColor = if (selectedTab == 0) AmberGold else RpgTier.SLOT.bg,
                            contentColor = if (selectedTab == 0) SpireVoid else TextPrimary,
                            modifier = Modifier.height(48.dp).testTag("bag_tab_weapons")
                        ) {
                            Text("武器行囊", fontWeight = FontWeight.Bold)
                        }
                        RpgGameButton(
                            onClick = { selectedTab = 1 },
                            containerColor = if (selectedTab == 1) CyberCyan else RpgTier.SLOT.bg,
                            contentColor = if (selectedTab == 1) SpireVoid else TextPrimary,
                            modifier = Modifier.height(48.dp).testTag("bag_tab_buffs")
                        ) {
                            Text("已获 Buff (${ownedRelics.size})", fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_bag_button")) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = TextSecondary)
                    }
                }

                if (selectedTab == 0) {
                    Text(
                        text = "锻造武器与购买秘籍请前往地图中偶遇的「星炉锻造台」或「地牢行商」。",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(230.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        itemsIndexed(weapons) { idx, wpn ->
                            val isActive = idx == activeIndex
                            val wpnBmp = remember(wpn.template.id) { PixelSpriteAtlas.weaponSprite(wpn.template) }
                            Surface(
                                color = if (isActive) wpn.rarity.color.copy(alpha = 0.16f) else SpireSurfaceElevated,
                                border = BorderStroke(
                                    if (isActive) 1.6.dp else 1.1.dp,
                                    wpn.rarity.color.copy(alpha = if (isActive) 0.95f else 0.6f)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectWeapon(idx) }
                                    .testTag("bag_weapon_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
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
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "[${wpn.rarity.label}] ${wpn.displayName}${if (isActive) " (装备中)" else ""}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = wpn.rarity.color,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val affixStr = if (wpn.affixes.isNotEmpty()) "  ${wpn.affixes.joinToString("/") { it.label }}" else ""
                                        Text(
                                            text = "${wpn.template.trajectory.label}  攻${wpn.effectiveDamage}  弹${wpn.effectiveProjectileCount}  耗蓝${wpn.effectiveEnergyCost}$affixStr",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                    if (wpn.isSignature) {
                                        val lockIcon = remember { PixelSpriteAtlas.hudIcon("lock") }
                                        Surface(
                                            color = AmberGold.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.75f)),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.testTag("signature_lock_badge_$idx")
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
                                                Text(
                                                    text = "专属",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AmberGold,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                        }
                                    } else if (weapons.size > 1) {
                                        IconButton(
                                            onClick = { onDropWeapon(idx) },
                                            modifier = Modifier.testTag("drop_weapon_$idx")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "丢弃武器",
                                                tint = CrimsonMoon.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (ownedRelics.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(210.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("暂未获得增益 Buff，通关每层传送门即可三选一获取！", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().height(230.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(ownedRelics) { idx, relic ->
                                Surface(
                                    color = SpireSurfaceElevated,
                                    border = BorderStroke(1.dp, relic.accentColor.copy(alpha = 0.65f)),
                                    shape = RoundedCornerShape(9.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("owned_buff_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Surface(color = relic.accentColor.copy(alpha = 0.2f), shape = RoundedCornerShape(5.dp)) {
                                                Text(relic.category, style = MaterialTheme.typography.labelSmall, color = relic.accentColor, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                            Text(relic.name, style = MaterialTheme.typography.titleSmall, color = relic.accentColor, fontWeight = FontWeight.Bold)
                                        }
                                        Text(relic.desc, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    }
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
private fun ForgeAnvilModal(
    weapons: List<WeaponInstance>,
    activeIndex: Int,
    onForge: (primaryIndex: Int, catalystIndex: Int) -> ForgeOutcome,
    onDismiss: () -> Unit
) {
    var primaryIdx by remember { mutableStateOf<Int?>(if (weapons.isNotEmpty()) 0 else null) }
    var catalystIdx by remember { mutableStateOf<Int?>(if (weapons.size >= 2) 1 else null) }
    var lastOutcome by remember { mutableStateOf<ForgeOutcome?>(null) }
    var forgeFxEvent by remember { mutableStateOf<CelebrationFxEvent?>(null) }
    LaunchedEffect(weapons.size) {
        if ((primaryIdx ?: -1) !in weapons.indices) {
            primaryIdx = weapons.indices.firstOrNull()
        }
        if ((catalystIdx ?: -1) !in weapons.indices || catalystIdx == primaryIdx) {
            catalystIdx = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.84f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.fillMaxWidth(0.92f).widthIn(max = 760.dp),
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
                            Text(
                                text = "星炉锻造台",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "高阶祭品可稳定升阶并有极小概率跳阶突破（上限为高阶+1），专属武器不可作为祭品。",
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
                        color = if (out.success) EmeraldVital.copy(alpha = 0.16f) else CrimsonMoon.copy(alpha = 0.18f),
                        border = BorderStroke(1.2.dp, if (out.success) EmeraldVital else CrimsonMoon),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().testTag("forge_outcome_banner")
                    ) {
                        Text(
                            text = out.message,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (out.success) EmeraldVital else Color(0xFFFF9FB2),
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
                            val isCatalyst = idx == catalystIdx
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
                                            primaryIdx == idx -> primaryIdx = null
                                            catalystIdx == idx -> catalystIdx = null
                                            wpn.isSignature -> primaryIdx = idx
                                            primaryIdx == null -> primaryIdx = idx
                                            catalystIdx == null -> catalystIdx = idx
                                            else -> {
                                                if (weapons.getOrNull(primaryIdx ?: -1)?.isSignature == true ||
                                                    weapons.getOrNull(catalystIdx ?: -1)?.isSignature == true
                                                ) {
                                                    catalystIdx = idx
                                                } else {
                                                    primaryIdx = catalystIdx
                                                    catalystIdx = idx
                                                }
                                            }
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
                                            text = "[${wpn.rarity.label}] ${wpn.displayName}${if (idx == activeIndex) " (装备中)" else ""}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = wpn.rarity.color,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val affixStr = if (wpn.affixes.isNotEmpty()) "  ${wpn.affixes.joinToString("/") { it.label }}" else ""
                                        Text(
                                            text = "${wpn.template.trajectory.label}  攻${wpn.effectiveDamage}  弹${wpn.effectiveProjectileCount}$affixStr",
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
                                            Text("祭品", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD8B4FE), fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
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
                        val wCatalyst = catalystIdx?.let { weapons.getOrNull(it) }
                        val preview = if (wPrimary != null && wCatalyst != null && primaryIdx != catalystIdx) {
                            WeaponCatalog.previewForge(wPrimary, wCatalyst)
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
                                    // Multi-tier probability breakdown row
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        items(preview.outcomes) { outcome ->
                                            val isFail = outcome.tierGain <= 0
                                            val isJackpot = outcome.tierGain >= 2 && outcome.probability < 0.05f
                                            val chipColor = when {
                                                isFail -> TextSecondary
                                                isJackpot -> AmberGold
                                                else -> outcome.targetRarity.color
                                            }
                                            val labelText = if (isFail) {
                                                "不升阶 ${outcome.formattedPercent()}"
                                            } else {
                                                "${if (isJackpot) "★" else "→"}${outcome.targetRarity.label} ${outcome.formattedPercent()}"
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
                                                    fontWeight = if (isJackpot) FontWeight.Black else FontWeight.Bold,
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
                                        text = "未升阶时祭品碎裂并返还金币与魂晶，主武器始终保留。",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                } else {
                                    Text("阶梯星炉预览", style = MaterialTheme.typography.labelLarge, color = AmberGold, fontWeight = FontWeight.Bold)
                                    Text(
                                        "选择主武器与祭品即可查看各品质升阶概率分布。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        RpgGameButton(
                            onClick = {
                                val a = primaryIdx
                                val b = catalystIdx
                                if (a != null && b != null && a != b) {
                                    val res = onForge(a, b)
                                    lastOutcome = res
                                    forgeFxEvent = if (res.success && res.forgedWeapon != null) {
                                        val fw = res.forgedWeapon
                                        val isMythic = fw.rarity == com.example.game.catalog.WeaponRarity.MYTHIC
                                        CelebrationFxEvent(
                                            id = System.nanoTime(),
                                            kind = if (isMythic) CelebrationKind.FORGE_MYTHIC else CelebrationKind.FORGE_SUCCESS,
                                            title = if (isMythic) "✦ 神话神兵诞世！" else "★ 锻造升阶成功！",
                                            subtitle = "[${fw.rarity.label}] ${fw.displayName}",
                                            accentColor = fw.rarity.color
                                        )
                                    } else {
                                        CelebrationFxEvent(
                                            id = System.nanoTime(),
                                            kind = CelebrationKind.FORGE_FAIL,
                                            title = "✖ 星炉未触发升阶",
                                            subtitle = "祭品化作 +${res.refundGold}金 +${res.refundShards}魂晶（主武保留）",
                                            accentColor = CrimsonMoon
                                        )
                                    }
                                    primaryIdx = 0
                                    catalystIdx = null
                                }
                            },
                            enabled = primaryIdx != null && catalystIdx != null && primaryIdx != catalystIdx && wCatalyst?.isSignature != true,
                            containerColor = AmberGold,
                            contentColor = SpireVoid,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("confirm_synthesize_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "开炉锻造", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (preview != null) "开炉锻造 (升阶 ${preview.formattedTotalSuccess()})" else "开炉锻造",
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
    merchantOffers: List<InRunShopOffer>,
    merchantRefreshCost: Int,
    onBuyMerchantOffer: (String) -> Unit,
    onRefreshMerchant: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpireVoid.copy(alpha = 0.84f))
            .consumeAllPointerEvents(),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier.fillMaxWidth(0.76f).widthIn(max = 560.dp),
            tier = RpgTier.SECTION,
            borderColor = EmeraldVital
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Storefront, contentDescription = "地牢行商", tint = EmeraldVital)
                        Text("地牢行商", style = MaterialTheme.typography.titleMedium, color = EmeraldVital, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_merchant_button")) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = TextSecondary)
                    }
                }
                InRunMerchantShopPane(
                    gold = gold,
                    refreshCost = merchantRefreshCost,
                    offers = merchantOffers,
                    onBuyOffer = onBuyMerchantOffer,
                    onRefreshShop = onRefreshMerchant
                )
            }
        }
    }
}

@Composable
private fun RandomEventModal(
    event: SpireRandomEvent,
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
