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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.UserProfile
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
    HEROES("角色皮肤", Icons.Default.Face),
    TALENTS("局外养成", Icons.Default.AutoAwesome),
    PETS("宠物", Icons.Default.Pets),
    COOP("联机合作", Icons.Default.Groups),
    RANKING("排行成就", Icons.Default.EmojiEvents),
    SETTINGS("高刷设置", Icons.Default.Settings)
}

@Composable
fun LobbyScreen(
    viewModel: MainViewModel,
    displayInfo: DisplayRefreshInfo,
    onApplyFps: (Int) -> Unit,
    onStartGame: (mode: GameMode, seed: Long) -> Unit,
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

    var activeTab by remember { mutableStateOf(LobbyTab.HEROES) }
    var selectedMode by remember { mutableStateOf(GameMode.ENDLESS) }

    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2800L)
            viewModel.clearToast()
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_lobby_spire_bg_1798641223593)
    } else null

    Box(modifier = Modifier.fillMaxSize().background(SpireVoid)) {
        AsyncImage(
            model = R.drawable.img_lobby_spire_bg_1798641223593,
            contentDescription = "尖塔基地背景",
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
                        listOf(SpireVoid.copy(alpha = 0.85f), SpireVoid.copy(alpha = 0.72f), SpireVoid.copy(alpha = 0.92f))
                    )
                )
        )

        when (val st = profileState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = CyberCyan)
                        Text("正在同步尖塔云端档案…", color = TextSecondary)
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
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Top Command Bar
                    LobbyTopBar(
                        profile = profile,
                        displayInfo = displayInfo,
                        activeTab = activeTab,
                        onSelectTab = { activeTab = it }
                    )

                    // Main Landscape Split: Left Heroine Showcase + Launch | Right Tab Panel
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Left Column: Active Female Heroine Card & Start Game Controls
                        LeftHeroLaunchCard(
                            profile = profile,
                            selectedMode = selectedMode,
                            onSelectMode = { selectedMode = it },
                            onLaunch = {
                                onStartGame(selectedMode, System.currentTimeMillis())
                            },
                            modifier = Modifier.width(268.dp).fillMaxHeight()
                        )

                        // Right Column: Active Management Panel
                        Surface(
                            color = SpireSurface.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, SpireBorder),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) {
                            Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                                when (activeTab) {
                                    LobbyTab.HEROES -> HeroAndSkinPanel(
                                        profile = profile,
                                        onSelectHero = { viewModel.selectOrUnlockHero(it) },
                                        onSelectSkin = { viewModel.selectOrUnlockSkin(it) }
                                    )
                                    LobbyTab.TALENTS -> MetaTalentPanel(
                                        profile = profile,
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
                                        leaderboardState = leaderboardState
                                    )
                                    LobbyTab.SETTINGS -> SettingsPanel(
                                        profile = profile,
                                        displayInfo = displayInfo,
                                        onSelectTargetFps = { fps ->
                                            onApplyFps(fps)
                                            viewModel.updateTargetFps(fps)
                                        },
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

        if (toast != null) {
            Surface(
                color = SpireSurfaceElevated.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, CyberCyan),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
            ) {
                Text(
                    text = toast ?: "",
                    style = MaterialTheme.typography.labelLarge,
                    color = CyberCyan,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("尖塔幻刃", style = MaterialTheme.typography.titleLarge, color = CyberCyan, fontWeight = FontWeight.Bold)
            Surface(color = ArcaneViolet.copy(alpha = 0.22f), border = BorderStroke(1.dp, ArcaneViolet), shape = RoundedCornerShape(8.dp)) {
                Text(
                    "魂晶 ${profile.soulShards}",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArcaneViolet,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Surface(color = SpireSurfaceElevated, border = BorderStroke(1.dp, SpireBorder), shape = RoundedCornerShape(8.dp)) {
                Text(
                    "无尽纪录 F${profile.bestEndlessFloor} · ${displayInfo.activeRefreshRate.toInt()}Hz",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldVital,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LobbyTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Surface(
                    onClick = { onSelectTab(tab) },
                    color = if (selected) CyberCyan else SpireSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, if (selected) CyberCyan else SpireBorder),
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
                            style = MaterialTheme.typography.labelMedium,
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
    selectedMode: GameMode,
    onSelectMode: (GameMode) -> Unit,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    remember(context) { PixelSpriteAtlas.init(context) }
    val hero = HeroCatalog.heroById(profile.selectedHeroId)
    val skin = HeroCatalog.skinById(profile.selectedSkinId)
    val pet = HeroCatalog.petById(profile.selectedPetId)
    val petBitmap = remember(pet.id) { PixelSpriteAtlas.petSprite(pet) }

    Surface(
        modifier = modifier,
        color = SpireSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, hero.accentColor.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                HeroPortraitBox(
                    hero = hero,
                    skinId = skin.id,
                    modifier = Modifier.size(104.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(hero.name, style = MaterialTheme.typography.titleMedium, color = hero.accentColor)
                    Text("皮肤：${skin.name}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    Text("主动：${hero.skillName}", style = MaterialTheme.typography.labelSmall, color = AmberGold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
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
                        Text(pet.name, style = MaterialTheme.typography.labelSmall, color = EmeraldVital)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("选择出征模式", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_game_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "开始游戏", modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (selectedMode == GameMode.ENDLESS) "进入无尽深渊" else "开始尖塔闯关",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) accent.copy(alpha = 0.24f) else SpireVoid,
        border = BorderStroke(1.5.dp, if (selected) accent else SpireBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.height(48.dp).testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) accent else TextSecondary)
        }
    }
}
