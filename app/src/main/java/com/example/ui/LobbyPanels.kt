package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.CoopRoom
import com.example.data.LanRoomBeacon
import com.example.data.LeaderboardEntry
import com.example.data.UserProfile
import com.example.game.catalog.EventAndAchievementCatalog
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.HeroSpec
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
import com.example.ui.theme.SpireSurfaceElevated
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HeroPortraitBox(hero: HeroSpec, skinId: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    remember(context) { PixelSpriteAtlas.init(context) }
    val skin = HeroCatalog.skinById(skinId)
    val heroBitmap = remember(hero.id) { PixelSpriteAtlas.heroineSprite(hero.id) }
    val skinFilter = remember(skinId) { PixelSpriteAtlas.skinColorFilter(skinId) }
    val starterWeapon = remember(hero.startingWeaponId) { WeaponCatalog.templateById(hero.startingWeaponId) }
    val weaponBitmap = remember(starterWeapon.id) { PixelSpriteAtlas.weaponSprite(starterWeapon) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        skin.accentColor.copy(alpha = 0.28f),
                        Color(0xFF151228),
                        SpireVoid
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = heroBitmap,
            contentDescription = hero.name,
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.None,
            colorFilter = skinFilter,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        )
        // Signature pixel weapon badge in bottom-right corner
        Surface(
            color = SpireVoid.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, skin.accentColor.copy(alpha = 0.85f)),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(4.dp)
                .size(34.dp)
        ) {
            Image(
                bitmap = weaponBitmap,
                contentDescription = starterWeapon.name,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.None,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
            )
        }
    }
}

@Composable
fun HeroAndSkinPanel(
    profile: UserProfile,
    onSelectHero: (String) -> Unit,
    onSelectSkin: (String) -> Unit
) {
    val context = LocalContext.current
    remember(context) { PixelSpriteAtlas.init(context) }
    val selectedHero = HeroCatalog.heroById(profile.selectedHeroId)
    val skins = HeroCatalog.skinsForHero(selectedHero.id)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("少女角色阵容（高精像素全女性角色）", style = MaterialTheme.typography.titleMedium, color = CyberCyan)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(HeroCatalog.heroes, key = { it.id }) { hero ->
                    val unlocked = hero.id in profile.unlockedHeroIds
                    val isSelected = hero.id == profile.selectedHeroId
                    val heroBitmap = remember(hero.id) { PixelSpriteAtlas.heroineSprite(hero.id) }
                    Surface(
                        onClick = { onSelectHero(hero.id) },
                        color = if (isSelected) hero.accentColor.copy(alpha = 0.2f) else SpireSurfaceElevated,
                        border = BorderStroke(1.5.dp, if (isSelected) hero.accentColor else SpireBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.width(178.dp).testTag("hero_card_${hero.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.radialGradient(
                                            listOf(hero.accentColor.copy(alpha = 0.28f), SpireVoid)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = heroBitmap,
                                    contentDescription = hero.name,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize().padding(3.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(hero.name, style = MaterialTheme.typography.titleMedium, color = hero.accentColor)
                                    if (!unlocked) {
                                        Icon(Icons.Default.Lock, contentDescription = "未解锁", tint = AmberGold, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Text(hero.title, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Text(hero.skillName, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                Text(
                                    text = when {
                                        isSelected -> "出战中"
                                        unlocked -> "切换"
                                        else -> "${hero.unlockCostShards}魂晶"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (unlocked) EmeraldVital else AmberGold
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("${selectedHero.name} · 专属皮肤衣橱", style = MaterialTheme.typography.titleMedium, color = ArcaneViolet)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                skins.forEach { skin ->
                    val owned = skin.id in profile.unlockedSkinIds
                    val equipped = skin.id == profile.selectedSkinId
                    val sprite = remember(skin.heroId) { PixelSpriteAtlas.heroineSprite(skin.heroId) }
                    val skinFilter = remember(skin.id) { PixelSpriteAtlas.skinColorFilter(skin.id) }
                    Surface(
                        onClick = { onSelectSkin(skin.id) },
                        color = if (equipped) skin.accentColor.copy(alpha = 0.2f) else SpireSurfaceElevated,
                        border = BorderStroke(1.5.dp, if (equipped) skin.accentColor else SpireBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("skin_card_${skin.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.radialGradient(
                                            listOf(skin.accentColor.copy(alpha = 0.26f), SpireVoid)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = sprite,
                                    contentDescription = skin.name,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    colorFilter = skinFilter,
                                    modifier = Modifier.fillMaxSize().padding(4.dp)
                                )
                            }
                            Text(skin.name, style = MaterialTheme.typography.labelLarge, color = skin.accentColor)
                            Text(skin.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                text = when {
                                    equipped -> "已穿戴"
                                    owned -> "点击穿戴"
                                    else -> "${skin.costShards} 魂晶"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (owned) EmeraldVital else AmberGold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetaTalentPanel(
    profile: UserProfile,
    viewModel: MainViewModel
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("永久局外养成系统（开新局永久生效）", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        }
        items(TalentKind.entries) { kind ->
            val lv = when (kind) {
                TalentKind.ATK -> profile.atkLevel
                TalentKind.HP -> profile.hpLevel
                TalentKind.CRIT -> profile.critLevel
                TalentKind.ENERGY -> profile.energyLevel
                TalentKind.GREED -> profile.greedLevel
            }
            val cost = viewModel.talentCost(lv)
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, SpireBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${kind.title}  Lv.$lv / ${kind.maxLevel}", style = MaterialTheme.typography.titleMedium, color = CyberCyan)
                        Text(kind.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { viewModel.upgradeTalent(kind) },
                        enabled = lv < kind.maxLevel && profile.soulShards >= cost,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = SpireVoid),
                        modifier = Modifier.height(48.dp).testTag("upgrade_${kind.fieldKey}")
                    ) {
                        Icon(Icons.Default.Upgrade, contentDescription = "升级", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (lv >= kind.maxLevel) "已满级" else "$cost 魂晶", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PetSanctuaryPanel(
    profile: UserProfile,
    onSelectPet: (String) -> Unit
) {
    val context = LocalContext.current
    remember(context) { PixelSpriteAtlas.init(context) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("二次元娘化宠物伙伴（自动协同作战与被动增益）", style = MaterialTheme.typography.titleMedium, color = EmeraldVital)
        }
        items(HeroCatalog.pets, key = { it.id }) { pet ->
            val owned = pet.id in profile.unlockedPetIds
            val active = pet.id == profile.selectedPetId
            val sprite = remember(pet.id) { PixelSpriteAtlas.petSprite(pet) }
            Surface(
                onClick = { onSelectPet(pet.id) },
                color = if (active) pet.accentColor.copy(alpha = 0.18f) else SpireSurfaceElevated,
                border = BorderStroke(1.5.dp, if (active) pet.accentColor else SpireBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("pet_card_${pet.id}")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.radialGradient(
                                    listOf(pet.accentColor.copy(alpha = 0.3f), SpireVoid)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = sprite,
                            contentDescription = pet.name,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(pet.name, style = MaterialTheme.typography.titleMedium, color = pet.accentColor)
                            Text("(${pet.passiveBonus})", style = MaterialTheme.typography.labelMedium, color = AmberGold)
                        }
                        Text(pet.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Text(
                        text = when {
                            active -> "跟随中"
                            owned -> "点击携带"
                            else -> "${pet.unlockCostShards} 魂晶"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (owned) EmeraldVital else AmberGold
                    )
                }
            }
        }
    }
}

@Composable
fun CoopHubPanel(
    currentUid: String,
    activeRoom: CoopRoom?,
    openRoomsState: UiState<List<CoopRoom>>,
    lanRooms: List<LanRoomBeacon>,
    lanStatus: String,
    isLanActive: Boolean,
    localIp: String,
    onCreateOnline: (GameMode) -> Unit,
    onJoinOnline: (CoopRoom) -> Unit,
    onStartOnline: (CoopRoom) -> Unit,
    onLeaveOnline: () -> Unit,
    onHostLan: (GameMode) -> Unit,
    onJoinLan: (String) -> Unit,
    onStopLan: () -> Unit,
    onLaunchLanMatch: () -> Unit
) {
    var manualIp by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section 1: Online Cloud Co-op
        item {
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Groups, contentDescription = "在线联机", tint = CyberCyan)
                        Text("在线云端联机合作（最多 4 人同图刷怪）", style = MaterialTheme.typography.titleMedium, color = CyberCyan)
                    }
                    if (activeRoom != null) {
                        Text(
                            text = "房间码：${activeRoom.roomCode} · 房主：${activeRoom.hostName} · 人数：${activeRoom.memberUids.size}/${activeRoom.maxPlayers} · 状态：${activeRoom.status}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldVital
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onStartOnline(activeRoom) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = SpireVoid),
                                modifier = Modifier.height(48.dp).testTag("start_online_coop_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "开始", modifier = Modifier.size(18.dp))
                                Text(if (activeRoom.hostUid == currentUid) "房主开战" else "同步进入战斗", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onLeaveOnline,
                                border = BorderStroke(1.dp, CrimsonMoon),
                                modifier = Modifier.height(48.dp).testTag("leave_online_coop_button")
                            ) {
                                Text("离开房间", color = CrimsonMoon)
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onCreateOnline(GameMode.ENDLESS) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = SpireVoid),
                                modifier = Modifier.height(48.dp).testTag("create_online_endless_room")
                            ) {
                                Text("创建无尽联机房", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onCreateOnline(GameMode.CAMPAIGN) },
                                border = BorderStroke(1.dp, ArcaneViolet),
                                modifier = Modifier.height(48.dp).testTag("create_online_campaign_room")
                            ) {
                                Text("创建闯关联机房", color = ArcaneViolet)
                            }
                        }
                        when (openRoomsState) {
                            is UiState.Loading -> Text("正在搜索在线公开房间…", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            is UiState.Error -> Text(openRoomsState.message, style = MaterialTheme.typography.bodyMedium, color = CrimsonMoon)
                            is UiState.Success -> {
                                if (openRoomsState.data.isEmpty()) {
                                    Text("当前暂无等待中的在线房间，点击上方立即创建一个房间吧！", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                } else {
                                    openRoomsState.data.take(4).forEach { room ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "[${room.roomCode}] ${room.hostName} (${room.memberUids.size}/${room.maxPlayers})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextPrimary
                                            )
                                            Button(
                                                onClick = { onJoinOnline(room) },
                                                modifier = Modifier.height(48.dp).testTag("join_room_${room.roomCode}")
                                            ) {
                                                Text("加入")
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

        // Section 2: Local Area Network (LAN Wi-Fi) Co-op
        item {
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Wifi, contentDescription = "局域网联机", tint = AmberGold)
                        Text("局域网 Wi-Fi 直连合作（本机 IP: $localIp）", style = MaterialTheme.typography.titleMedium, color = AmberGold)
                    }
                    Text("状态：$lanStatus", style = MaterialTheme.typography.labelMedium, color = if (isLanActive) EmeraldVital else TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!isLanActive) {
                            Button(
                                onClick = { onHostLan(GameMode.ENDLESS) },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = SpireVoid),
                                modifier = Modifier.height(48.dp).testTag("host_lan_button")
                            ) {
                                Text("开启局域网主机", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = onLaunchLanMatch,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVital, contentColor = SpireVoid),
                                modifier = Modifier.height(48.dp).testTag("launch_lan_match_button")
                            ) {
                                Text("进入局域网联机战斗", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onStopLan,
                                border = BorderStroke(1.dp, CrimsonMoon),
                                modifier = Modifier.height(48.dp).testTag("stop_lan_button")
                            ) {
                                Text("断开", color = CrimsonMoon)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = { manualIp = it },
                            label = { Text("输入房主局域网 IP (如 192.168.1.5)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("lan_ip_input")
                        )
                        Button(
                            onClick = { if (manualIp.isNotBlank()) onJoinLan(manualIp) },
                            modifier = Modifier.height(50.dp).testTag("join_lan_ip_button")
                        ) {
                            Text("直连")
                        }
                    }

                    if (lanRooms.isNotEmpty()) {
                        Text("已自动发现的局域网房间：", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                        lanRooms.forEach { beacon ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${beacon.hostName} (${beacon.hostIp})", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Button(
                                    onClick = { onJoinLan(beacon.hostIp) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("加入")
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
fun AchievementAndLeaderboardPanel(
    profile: UserProfile,
    leaderboardState: UiState<List<LeaderboardEntry>>
) {
    var showLeaderboard by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { showLeaderboard = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (showLeaderboard) AmberGold else SpireSurfaceElevated,
                    contentColor = if (showLeaderboard) SpireVoid else TextPrimary
                ),
                modifier = Modifier.height(48.dp).testTag("subtab_leaderboard")
            ) {
                Icon(Icons.Default.EmojiEvents, contentDescription = "排行榜", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("全球无尽排行榜", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { showLeaderboard = false },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!showLeaderboard) ArcaneViolet else SpireSurfaceElevated,
                    contentColor = if (!showLeaderboard) SpireVoid else TextPrimary
                ),
                modifier = Modifier.height(48.dp).testTag("subtab_achievements")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = "成就", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("成就 (${profile.unlockedAchievementIds.size}/${EventAndAchievementCatalog.achievements.size})", fontWeight = FontWeight.Bold)
            }
        }

        if (showLeaderboard) {
            when (leaderboardState) {
                is UiState.Loading -> Text("正在加载全球排行榜…", color = TextSecondary)
                is UiState.Error -> Text(leaderboardState.message, color = CrimsonMoon)
                is UiState.Success -> {
                    if (leaderboardState.data.isEmpty()) {
                        Surface(
                            color = SpireSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "排行榜虚位以待！完成首场尖塔远征或无尽深渊即可登上榜首。",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(leaderboardState.data) { idx, entry ->
                                val rankColor = when (idx) {
                                    0 -> AmberGold
                                    1 -> CyberCyan
                                    2 -> CrimsonMoon
                                    else -> TextSecondary
                                }
                                Surface(
                                    color = SpireSurfaceElevated,
                                    border = BorderStroke(1.dp, if (entry.userId == profile.userId) CyberCyan else SpireBorder),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("#${idx + 1}", style = MaterialTheme.typography.titleMedium, color = rankColor, fontWeight = FontWeight.Bold)
                                            Column {
                                                Text(entry.playerName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                                Text(
                                                    "${HeroCatalog.heroById(entry.heroId).name} · ${entry.mode}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text("F${entry.endlessFloor}", style = MaterialTheme.typography.labelLarge, color = CyberCyan)
                                            Text("${entry.score}分", style = MaterialTheme.typography.labelLarge, color = AmberGold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(EventAndAchievementCatalog.achievements, key = { it.id }) { ach ->
                    val unlocked = ach.id in profile.unlockedAchievementIds
                    Surface(
                        color = if (unlocked) EmeraldVital.copy(alpha = 0.14f) else SpireSurfaceElevated,
                        border = BorderStroke(1.dp, if (unlocked) EmeraldVital else SpireBorder),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ach.title, style = MaterialTheme.typography.titleMedium, color = if (unlocked) EmeraldVital else TextPrimary)
                                Text(ach.desc, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            Text(
                                text = if (unlocked) "已达成" else "+${ach.rewardShards} 魂晶",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (unlocked) EmeraldVital else AmberGold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsPanel(
    profile: UserProfile,
    displayInfo: DisplayRefreshInfo,
    onSelectTargetFps: (Int) -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onSignOut: (() -> Unit)? = null
) {
    var nameDraft by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    val fpsChoices = listOf(60, 120, 144, 240)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Speed, contentDescription = "原生高帧率", tint = CyberCyan)
                        Text("原生高帧率引擎设置（120Hz / 144Hz / 240Hz+）", style = MaterialTheme.typography.titleMedium, color = CyberCyan)
                    }
                    Text(
                        text = "当前屏幕活跃刷新率：${displayInfo.activeRefreshRate.toInt()}Hz · 硬件最高支持：${displayInfo.maxSupportedRefreshRate.toInt()}Hz（支持档位：${displayInfo.supportedRates.joinToString("/") { "${it}Hz" }}）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fpsChoices.forEach { fps ->
                            val selected = profile.targetFps.toInt() == fps
                            Button(
                                onClick = { onSelectTargetFps(fps) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selected) CyberCyan else SpireVoid,
                                    contentColor = if (selected) SpireVoid else TextPrimary
                                ),
                                border = BorderStroke(1.dp, if (selected) CyberCyan else SpireBorder),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("fps_option_$fps")
                            ) {
                                Text("${fps}Hz", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, SpireBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("指挥官云端档案", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { if (it.length <= 30) nameDraft = it },
                            label = { Text("排行榜与联机显示昵称") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("display_name_input")
                        )
                        Button(
                            onClick = { onUpdateDisplayName(nameDraft) },
                            modifier = Modifier.height(50.dp).testTag("save_name_button")
                        ) {
                            Text("保存")
                        }
                    }
                    Text(
                        text = "累计出征 ${profile.totalRuns} 局 · 累计击杀 ${profile.totalKills} · 武器合成 ${profile.totalSyntheses} 次",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = "当前版本：v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · 支持保留数据覆盖更新",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan
                    )
                    if (onSignOut != null) {
                        OutlinedButton(
                            onClick = onSignOut,
                            border = BorderStroke(1.dp, CrimsonMoon),
                            modifier = Modifier.height(48.dp).testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "退出登录", tint = CrimsonMoon, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("退出 Google 账号", color = CrimsonMoon)
                        }
                    } else {
                        Text(
                            text = "本地存档模式 · 局外养成与局域网联机已就绪",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldVital
                        )
                    }
                }
            }
        }
    }
}
