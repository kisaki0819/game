package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.EquipmentStorageState
import com.example.data.SavedRunState
import com.example.data.UserProfile
import com.example.game.audio.CombatFeedbackManager
import com.example.game.catalog.EquipmentCatalog
import com.example.game.catalog.HeroCatalog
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
    val celebrationEvent by viewModel.celebrationEvent.collectAsStateWithLifecycle()
    val claimedAchievementIds by viewModel.claimedAchievementIds.collectAsStateWithLifecycle()

    val lobbyContext = LocalContext.current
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

    var activeTab by remember { mutableStateOf(LobbyTab.HEROES) }
    var selectedMode by remember { mutableStateOf(GameMode.ENDLESS) }
    var showKeybindEditor by remember { mutableStateOf(false) }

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
        AsyncImage(
            model = R.drawable.img_lobby_spire_bg_1798641223593,
            contentDescription = "尖塔营地背景",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xD80A0814),
                            Color(0xB80E0B1C),
                            Color(0xEA080611)
                        )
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

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LobbyTopBar(
                        profile = profile,
                        displayInfo = displayInfo,
                        activeTab = activeTab,
                        onSelectTab = { activeTab = it }
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LeftHeroLaunchCard(
                            profile = profile,
                            equipmentState = equipmentState,
                            selectedMode = selectedMode,
                            savedRun = savedRun,
                            onSelectMode = { selectedMode = it },
                            onLaunch = {
                                onStartGame(selectedMode, System.currentTimeMillis())
                            },
                            onResumeRun = { saved ->
                                onResumeGame(saved)
                            },
                            onDiscardSave = {
                                viewModel.clearSavedRun()
                            },
                            modifier = Modifier.width(284.dp).fillMaxHeight()
                        )

                        // Right Panel: Dungeon-trimmed dark obsidian container
                        Surface(
                            color = SpireSurface.copy(alpha = 0.90f),
                            border = BorderStroke(1.5.dp, Color(0xFF3A3058)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) {
                            Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                                when (activeTab) {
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
                                        onSelectPet = { viewModel.selectOrUnlockPet(it) }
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
                                        onJoinLan = { ip ->
                                            viewModel.joinLanRoom(ip) {
                                                onStartGame(GameMode.COOP, System.currentTimeMillis() / 60000L)
                                            }
                                        },
                                        onStopLan = { viewModel.stopLanSession() },
                                        onLaunchLanMatch = {
                                            onStartGame(GameMode.COOP, System.currentTimeMillis() / 60000L)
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
private fun LobbyTopBar(
    profile: UserProfile,
    displayInfo: DisplayRefreshInfo,
    activeTab: LobbyTab,
    onSelectTab: (LobbyTab) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                color = Color(0xFF1A1432),
                border = BorderStroke(1.5.dp, AmberGold.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "尖塔幻刃",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmberGold,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Surface(
                color = ArcaneViolet.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "◆ ${profile.soulShards} 魂晶",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFD8B4FE),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, SpireBorder),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "最高 F${profile.bestEndlessFloor} · ${displayInfo.activeRefreshRate.toInt()}Hz",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldVital,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LobbyTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Surface(
                    onClick = { onSelectTab(tab) },
                    color = if (selected) AmberGold else SpireSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.5.dp, if (selected) Color(0xFFFFE58F) else SpireBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("lobby_tab_${tab.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (selected) SpireVoid else TextSecondary,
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
    }
}

@Composable
private fun LeftHeroLaunchCard(
    profile: UserProfile,
    equipmentState: EquipmentStorageState,
    selectedMode: GameMode,
    savedRun: SavedRunState?,
    onSelectMode: (GameMode) -> Unit,
    onLaunch: () -> Unit,
    onResumeRun: (SavedRunState) -> Unit,
    onDiscardSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    remember(context) { PixelSpriteAtlas.init(context) }
    val hero = HeroCatalog.heroById(profile.selectedHeroId)
    val skin = HeroCatalog.skinById(profile.selectedSkinId)
    val pet = HeroCatalog.petById(profile.selectedPetId)
    val petBitmap = remember(pet.id) { PixelSpriteAtlas.petSprite(pet) }
    val gearTotals = remember(equipmentState.equippedBySlot, equipmentState.stash) {
        EquipmentCatalog.aggregateTotals(equipmentState.equippedItems())
    }

    val totalHp = hero.baseHp + (profile.hpLevel * 15).toInt() + gearTotals.bonusHp
    val totalShield = hero.baseShield + (profile.hpLevel * 8).toInt() + gearTotals.bonusShield
    val totalSpeed = (hero.moveSpeed * (1f + profile.critLevel * 0.02f + gearTotals.moveSpeedPct / 100f)).toInt()
    val totalCrit = ((hero.baseCritRate + profile.critLevel * 0.025f + gearTotals.critRatePct / 100f) * 100f).toInt()

    Surface(
        modifier = modifier,
        color = SpireSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, skin.accentColor.copy(alpha = 0.85f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top showcase: Bespoke skin portrait + Name / Lore / Companion
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroPortraitBox(
                        hero = hero,
                        skinId = skin.id,
                        modifier = Modifier.size(116.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = hero.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = skin.accentColor,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                        Surface(
                            color = skin.accentColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, skin.accentColor.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = skin.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = skin.accentColor,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = hero.lore,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        // Mini companion pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(pet.accentColor.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = petBitmap,
                                    contentDescription = pet.name,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize().padding(2.dp)
                                )
                            }
                            Text(
                                text = "${pet.name}·${pet.passiveBonus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldVital,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Soul-Knight style 4-stat bar (shows distinct hero speed!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    HeroStatMini("生命", "$totalHp", CrimsonMoon, Modifier.weight(1f))
                    HeroStatMini("护盾", "$totalShield", CyberCyan, Modifier.weight(1f))
                    HeroStatMini("移速", "$totalSpeed", EmeraldVital, Modifier.weight(1f))
                    HeroStatMini("暴击", "${totalCrit}%", ArcaneViolet, Modifier.weight(1f))
                }
            }

            // Bottom resume save + mode select + bold launch button
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (savedRun != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onResumeRun(savedRun) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldVital, contentColor = SpireVoid),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("resume_saved_run_button")
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = "继续存档", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "继续 F${savedRun.floor} · ${savedRun.ownedRelicIds.size}Buff",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = SpireVoid,
                            border = BorderStroke(1.dp, CrimsonMoon.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(9.dp)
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonMoon, contentColor = TextPrimary),
                    border = BorderStroke(1.5.dp, Color(0xFFFF8FAB)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_game_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "出发", modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (selectedMode == GameMode.ENDLESS) "进入深渊" else "出发闯关",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStatMini(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = SpireVoid.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(7.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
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
        color = if (selected) accent.copy(alpha = 0.24f) else SpireVoid,
        border = BorderStroke(1.5.dp, if (selected) accent else SpireBorder),
        shape = RoundedCornerShape(9.dp),
        modifier = modifier.height(48.dp).testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) accent else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
