package com.example.ui

import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.CoopRoom
import com.example.data.LanRoomBeacon
import com.example.data.LeaderboardEntry
import com.example.data.PetProgressState
import com.example.data.PlayerControlSettings
import com.example.data.UserProfile
import com.example.game.catalog.AchievementSpec
import com.example.game.catalog.EventAndAchievementCatalog
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.HeroSpec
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
import com.example.ui.theme.SpireSurfaceElevated
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HeroPortraitBox(hero: HeroSpec, skinId: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    remember(context) { PixelSpriteAtlas.init(context) }
    val skin = HeroCatalog.skinById(skinId)
    // Load the skin's bespoke custom-outfit sprite directly (no color-swap filter!)
    val heroBitmap = remember(hero.id, skinId) { PixelSpriteAtlas.heroineSprite(hero.id, skinId) }
    val starterWeapon = remember(hero.startingWeaponId) { WeaponCatalog.templateById(hero.startingWeaponId) }
    val weaponBitmap = remember(starterWeapon.id) { PixelSpriteAtlas.weaponSprite(starterWeapon) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        skin.accentColor.copy(alpha = 0.30f),
                        Color(0xFF17132B),
                        SpireVoid
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = heroBitmap,
            contentDescription = "${hero.name} - ${skin.name}",
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.None,
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
        )
        // Signature starter weapon badge in bottom-right corner
        Surface(
            color = SpireVoid.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, skin.accentColor.copy(alpha = 0.85f)),
            shape = RoundedCornerShape(7.dp),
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
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("出战角色", style = MaterialTheme.typography.titleMedium, color = AmberGold, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        PixelRpgFrame(
                            tier = RpgTier.CANVAS,
                            borderColor = CyberCyan.copy(alpha = 0.65f),
                            accentStripeColor = CyberCyan,
                            cutSize = 3.dp,
                            showRivets = false
                        ) {
                            Text(
                                text = "技能一 ${selectedHero.skillName}：${selectedHero.skillDesc}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyberCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        PixelRpgFrame(
                            tier = RpgTier.CANVAS,
                            borderColor = AmberGold.copy(alpha = 0.72f),
                            accentStripeColor = AmberGold,
                            cutSize = 3.dp,
                            showRivets = false
                        ) {
                            Text(
                                text = "奥义 ${selectedHero.skill2Name}（${selectedHero.skill2Cooldown.toInt()}s）",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGold,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(HeroCatalog.heroes, key = { it.id }) { hero ->
                    val unlocked = hero.id in profile.unlockedHeroIds
                    val isSelected = hero.id == profile.selectedHeroId
                    val displaySkinId = if (isSelected) profile.selectedSkinId else HeroCatalog.defaultSkinForHero(hero.id).id
                    val heroBitmap = remember(hero.id, displaySkinId) {
                        PixelSpriteAtlas.heroineSprite(hero.id, displaySkinId)
                    }
                    PixelRpgFrame(
                        onClick = { onSelectHero(hero.id) },
                        tier = RpgTier.SLOT,
                        backgroundColor = if (isSelected) hero.accentColor.copy(alpha = 0.22f) else RpgTier.SLOT.bg,
                        borderColor = if (isSelected) hero.accentColor else Color(0xFF4C4172),
                        accentStripeColor = if (isSelected) hero.accentColor else null,
                        cutSize = 5.dp,
                        showRivets = isSelected,
                        modifier = Modifier.width(184.dp).testTag("hero_card_${hero.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        Brush.radialGradient(
                                            listOf(hero.accentColor.copy(alpha = 0.36f), Color(0xFF141028), SpireVoid)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = heroBitmap,
                                    contentDescription = hero.name,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize().padding(2.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = hero.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = hero.accentColor,
                                        fontWeight = FontWeight.Black
                                    )
                                    if (!unlocked) {
                                        Icon(Icons.Default.Lock, contentDescription = "未解锁", tint = AmberGold, modifier = Modifier.size(14.dp))
                                    }
                                }
                                val roleTag = if (hero.id == "iceya" || hero.id == "lilith") "近战" else "远程"
                                Surface(
                                    color = hero.accentColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "${hero.title} · $roleTag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = when {
                                        isSelected -> "★ 出战中"
                                        unlocked -> "切换"
                                        else -> "${hero.unlockCostShards} 魂晶"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (unlocked) EmeraldVital else AmberGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedHero.name}的衣橱",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberCyan,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(skins, key = { it.id }) { skin ->
                    val owned = skin.id in profile.unlockedSkinIds
                    val equipped = skin.id == profile.selectedSkinId
                    val hasFx = skin.fxStyle != SkinFxStyle.NONE
                    val sprite = remember(skin.id) { PixelSpriteAtlas.skinSprite(skin.id) }
                    PixelRpgFrame(
                        onClick = { onSelectSkin(skin.id) },
                        tier = RpgTier.SLOT,
                        backgroundColor = if (equipped) skin.accentColor.copy(alpha = 0.20f) else RpgTier.SLOT.bg,
                        borderColor = if (equipped) skin.accentColor else if (hasFx) skin.quality.color.copy(alpha = 0.88f) else Color(0xFF4D4274),
                        accentStripeColor = skin.quality.color,
                        cutSize = 5.dp,
                        showRivets = equipped || hasFx,
                        modifier = Modifier.width(164.dp).testTag("skin_card_${skin.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(120.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                skin.quality.color.copy(alpha = if (hasFx) 0.34f else 0.22f),
                                                Color(0xFF16112A),
                                                SpireVoid
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = sprite,
                                    contentDescription = skin.name,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize().padding(3.dp)
                                )
                                Surface(
                                    color = Color(0xDD0C081A),
                                    border = BorderStroke(1.dp, skin.quality.color.copy(alpha = 0.85f)),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                                ) {
                                    Text(
                                        text = skin.quality.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = skin.quality.color,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = skin.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = skin.quality.color,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = if (hasFx) skin.quality.color.copy(alpha = 0.16f) else SpireVoid.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    text = if (hasFx) "✦ ${skin.fxStyle.label}" else skin.fxStyle.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasFx) skin.quality.color else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                text = skin.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = if (equipped) EmeraldVital.copy(alpha = 0.2f) else SpireVoid,
                                border = BorderStroke(1.dp, if (owned) EmeraldVital.copy(alpha = 0.7f) else AmberGold.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = when {
                                        equipped -> "穿戴中"
                                        owned -> "换上"
                                        else -> "${skin.costShards} 魂晶"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (owned) EmeraldVital else AmberGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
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
    controlSettings: PlayerControlSettings,
    viewModel: MainViewModel
) {
    val bagLv = controlSettings.bagLevel
    val bagMaxLv = PlayerControlSettings.MAX_BAG_LEVEL
    val bagCost = viewModel.backpackUpgradeCost(bagLv)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("永久天赋与行囊", style = MaterialTheme.typography.titleMedium, color = AmberGold, fontWeight = FontWeight.Bold)
                Text("全角色生效", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
        // Featured Expandable Weapon Backpack Talent Card
        item {
            PixelRpgFrame(
                tier = RpgTier.SLOT,
                backgroundColor = EmeraldVital.copy(alpha = 0.14f),
                borderColor = EmeraldVital.copy(alpha = 0.85f),
                accentStripeColor = EmeraldVital,
                cutSize = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = "次元行囊", tint = EmeraldVital, modifier = Modifier.size(18.dp))
                            Text("次元行囊 (背包格数)", style = MaterialTheme.typography.titleMedium, color = EmeraldVital, fontWeight = FontWeight.Bold)
                            Text("${controlSettings.maxBagSlots} / ${PlayerControlSettings.BASE_BAG_SLOTS + bagMaxLv} 格", style = MaterialTheme.typography.labelMedium, color = AmberGold, fontWeight = FontWeight.Bold)
                        }
                        Text("局内可额外拾取并携带更多武器，随时切换或锻造合成。", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        LinearProgressIndicator(
                            progress = { (bagLv.toFloat() / bagMaxLv.toFloat()).coerceIn(0f, 1f) },
                            color = EmeraldVital,
                            trackColor = SpireVoid,
                            modifier = Modifier.fillMaxWidth(0.75f).height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    RpgGameButton(
                        onClick = { viewModel.upgradeBackpack() },
                        enabled = bagLv < bagMaxLv && profile.soulShards >= bagCost,
                        containerColor = EmeraldVital,
                        contentColor = SpireVoid,
                        modifier = Modifier.height(48.dp).testTag("upgrade_backpack_button")
                    ) {
                        Icon(Icons.Default.Upgrade, contentDescription = "扩充背包", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bagLv >= bagMaxLv) "已满格" else "$bagCost 魂晶", fontWeight = FontWeight.Bold)
                    }
                }
            }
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
            PixelRpgFrame(
                tier = RpgTier.SLOT,
                borderColor = SpireBorder,
                accentStripeColor = CyberCyan,
                cutSize = 4.dp,
                showRivets = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(kind.title, style = MaterialTheme.typography.titleMedium, color = CyberCyan, fontWeight = FontWeight.Bold)
                            Text("Lv.$lv / ${kind.maxLevel}", style = MaterialTheme.typography.labelMedium, color = AmberGold)
                        }
                        Text(kind.desc, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        LinearProgressIndicator(
                            progress = { (lv.toFloat() / kind.maxLevel.toFloat()).coerceIn(0f, 1f) },
                            color = AmberGold,
                            trackColor = SpireVoid,
                            modifier = Modifier.fillMaxWidth(0.75f).height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    RpgGameButton(
                        onClick = { viewModel.upgradeTalent(kind) },
                        enabled = lv < kind.maxLevel && profile.soulShards >= cost,
                        containerColor = AmberGold,
                        contentColor = SpireVoid,
                        modifier = Modifier.height(48.dp).testTag("upgrade_${kind.fieldKey}")
                    ) {
                        Icon(Icons.Default.Upgrade, contentDescription = "强化", modifier = Modifier.size(18.dp))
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
    petProgress: PetProgressState,
    onSelectPet: (String) -> Unit,
    onUpgradePet: (String) -> Unit,
    onSelectPetSkin: (String) -> Unit
) {
    val context = LocalContext.current
    remember(context) { PixelSpriteAtlas.init(context) }
    val selectedPet = HeroCatalog.petById(profile.selectedPetId)
    val selectedPetUnlocked = selectedPet.id in profile.unlockedPetIds
    val selectedPetLv = petProgress.levelOf(selectedPet.id)
    val selectedPetMax = PetProgressState.MAX_PET_LEVEL
    val upgradeCost = HeroCatalog.petUpgradeCost(selectedPetLv)
    val petSkins = HeroCatalog.petSkinsForPet(selectedPet.id)
    val equippedPetSkinId = petProgress.equippedSkinIdFor(selectedPet.id)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("契约伙伴", style = MaterialTheme.typography.titleMedium, color = EmeraldVital, fontWeight = FontWeight.Bold)
                Text("可培养升级至 Lv.$selectedPetMax · 专属皮肤含动态光环", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(HeroCatalog.pets, key = { it.id }) { pet ->
                    val owned = pet.id in profile.unlockedPetIds
                    val active = pet.id == profile.selectedPetId
                    val lv = petProgress.levelOf(pet.id)
                    val curSkinId = petProgress.equippedSkinIdFor(pet.id)
                    val sprite = remember(pet.id, curSkinId) { PixelSpriteAtlas.petSprite(pet, curSkinId) }
                    PixelRpgFrame(
                        onClick = { onSelectPet(pet.id) },
                        tier = RpgTier.SLOT,
                        backgroundColor = if (active) pet.accentColor.copy(alpha = 0.20f) else RpgTier.SLOT.bg,
                        borderColor = if (active) pet.accentColor else Color(0xFF4C4172),
                        accentStripeColor = if (active) pet.accentColor else null,
                        cutSize = 5.dp,
                        showRivets = active,
                        modifier = Modifier.width(198.dp).testTag("pet_card_${pet.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.radialGradient(listOf(pet.accentColor.copy(alpha = 0.30f), SpireVoid))),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = sprite,
                                    contentDescription = pet.name,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize().padding(2.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(pet.name, style = MaterialTheme.typography.titleSmall, color = pet.accentColor, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("Lv.$lv", style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.Bold)
                                }
                                Text(HeroCatalog.petPassiveSummary(pet, lv), style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = when {
                                        active -> "★ 出战中"
                                        owned -> "切换携带"
                                        else -> "${pet.unlockCostShards} 魂晶"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (owned) EmeraldVital else AmberGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pet Growth / Leveling Panel
        item {
            val curDmg = HeroCatalog.petScaledDamage(selectedPet, selectedPetLv)
            val nextDmg = HeroCatalog.petScaledDamage(selectedPet, (selectedPetLv + 1).coerceAtMost(selectedPetMax))
            val curCd = String.format(java.util.Locale.US, "%.2f", HeroCatalog.petScaledFireInterval(selectedPet, selectedPetLv))
            val nextCd = String.format(java.util.Locale.US, "%.2f", HeroCatalog.petScaledFireInterval(selectedPet, (selectedPetLv + 1).coerceAtMost(selectedPetMax)))
            Surface(
                color = selectedPet.accentColor.copy(alpha = 0.12f),
                border = BorderStroke(1.5.dp, selectedPet.accentColor.copy(alpha = 0.72f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("伙伴养成 · ${selectedPet.name}", style = MaterialTheme.typography.titleMedium, color = selectedPet.accentColor, fontWeight = FontWeight.Bold)
                            Text("Lv.$selectedPetLv / $selectedPetMax", style = MaterialTheme.typography.labelMedium, color = AmberGold, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = if (selectedPetLv < selectedPetMax) {
                                "攻击 $curDmg → $nextDmg  ·  间隔 ${curCd}s → ${nextCd}s  ·  ${HeroCatalog.petPassiveSummary(selectedPet, selectedPetLv + 1)}"
                            } else {
                                "已满级 · 攻击 $curDmg  ·  间隔 ${curCd}s  ·  ${HeroCatalog.petPassiveSummary(selectedPet, selectedPetLv)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        LinearProgressIndicator(
                            progress = { ((selectedPetLv - 1).toFloat() / (selectedPetMax - 1).toFloat()).coerceIn(0f, 1f) },
                            color = selectedPet.accentColor,
                            trackColor = SpireVoid,
                            modifier = Modifier.fillMaxWidth(0.78f).height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    RpgGameButton(
                        onClick = { onUpgradePet(selectedPet.id) },
                        enabled = selectedPetUnlocked && selectedPetLv < selectedPetMax && profile.soulShards >= upgradeCost,
                        containerColor = EmeraldVital,
                        contentColor = SpireVoid,
                        modifier = Modifier.height(48.dp).testTag("upgrade_pet_button")
                    ) {
                        Icon(Icons.Default.Upgrade, contentDescription = "进阶培养", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = when {
                                !selectedPetUnlocked -> "未契约"
                                selectedPetLv >= selectedPetMax -> "已满级"
                                else -> "培养 $upgradeCost"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Exclusive Pet Wardrobe
        item {
            Text("${selectedPet.name}的专属皮肤", style = MaterialTheme.typography.titleMedium, color = CyberCyan, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(petSkins, key = { it.id }) { pSkin ->
                    val unlocked = petProgress.isSkinUnlocked(pSkin)
                    val equipped = pSkin.id == equippedPetSkinId
                    val hasFx = pSkin.fxStyle != SkinFxStyle.NONE
                    val sprite = remember(pSkin.id) { PixelSpriteAtlas.petSkinSprite(pSkin.id) }
                    PixelRpgFrame(
                        onClick = { onSelectPetSkin(pSkin.id) },
                        tier = RpgTier.SLOT,
                        backgroundColor = if (equipped) pSkin.accentColor.copy(alpha = 0.20f) else RpgTier.SLOT.bg,
                        borderColor = if (equipped) pSkin.accentColor else if (hasFx) pSkin.quality.color.copy(alpha = 0.85f) else Color(0xFF4D4274),
                        accentStripeColor = pSkin.quality.color,
                        cutSize = 5.dp,
                        showRivets = equipped || hasFx,
                        modifier = Modifier.width(168.dp).testTag("pet_skin_card_${pSkin.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(98.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Brush.radialGradient(listOf(pSkin.quality.color.copy(alpha = 0.30f), Color(0xFF141028), SpireVoid))),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = sprite,
                                    contentDescription = pSkin.name,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize().padding(3.dp)
                                )
                                Surface(
                                    color = Color(0xDD0C081A),
                                    border = BorderStroke(1.dp, pSkin.quality.color.copy(alpha = 0.85f)),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.align(Alignment.TopStart).padding(3.dp)
                                ) {
                                    Text(
                                        text = pSkin.quality.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = pSkin.quality.color,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = pSkin.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = pSkin.quality.color,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = if (hasFx) pSkin.quality.color.copy(alpha = 0.16f) else SpireVoid.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    text = if (hasFx) "✦ ${pSkin.fxStyle.label}" else pSkin.fxStyle.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasFx) pSkin.quality.color else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                            Surface(
                                color = if (equipped) EmeraldVital.copy(alpha = 0.2f) else SpireVoid,
                                border = BorderStroke(1.dp, if (unlocked) EmeraldVital.copy(alpha = 0.7f) else AmberGold.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = when {
                                        equipped -> "穿戴中"
                                        unlocked -> "换上"
                                        else -> "${pSkin.costShards} 魂晶"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (unlocked) EmeraldVital else AmberGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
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
    onJoinLan: (ip: String, knownSeed: Long?, knownMode: String?) -> Unit,
    onStopLan: () -> Unit,
    onLaunchLanMatch: () -> Unit
) {
    var manualIp by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Groups, contentDescription = "在线组队", tint = CyberCyan)
                        Text("在线组队（最多 4 人）", style = MaterialTheme.typography.titleMedium, color = CyberCyan, fontWeight = FontWeight.Bold)
                    }
                    if (activeRoom != null) {
                        Text(
                            text = "房间码 ${activeRoom.roomCode}   房主 ${activeRoom.hostName}   ${activeRoom.memberUids.size}/${activeRoom.maxPlayers} 人",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldVital
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onStartOnline(activeRoom) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = SpireVoid),
                                modifier = Modifier.height(48.dp).testTag("start_online_coop_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "开战", modifier = Modifier.size(18.dp))
                                Text(if (activeRoom.hostUid == currentUid) "发车开战" else "加入战局", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onLeaveOnline,
                                border = BorderStroke(1.dp, CrimsonMoon),
                                modifier = Modifier.height(48.dp).testTag("leave_online_coop_button")
                            ) {
                                Text("退出房间", color = CrimsonMoon)
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onCreateOnline(GameMode.ENDLESS) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = SpireVoid),
                                modifier = Modifier.height(48.dp).testTag("create_online_endless_room")
                            ) {
                                Text("创建无尽房", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onCreateOnline(GameMode.CAMPAIGN) },
                                border = BorderStroke(1.dp, ArcaneViolet),
                                modifier = Modifier.height(48.dp).testTag("create_online_campaign_room")
                            ) {
                                Text("创建闯关房", color = ArcaneViolet)
                            }
                        }
                        when (openRoomsState) {
                            is UiState.Loading -> Text("正在搜索大厅房间…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            is UiState.Error -> Text(openRoomsState.message, style = MaterialTheme.typography.bodySmall, color = CrimsonMoon)
                            is UiState.Success -> {
                                if (openRoomsState.data.isEmpty()) {
                                    Text("暂无公开队伍，开一间房拉好友一起刷吧。", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                } else {
                                    openRoomsState.data.take(4).forEach { room ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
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

        item {
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Wifi, contentDescription = "局域网", tint = AmberGold)
                        Text("局域网直连（$localIp）", style = MaterialTheme.typography.titleMedium, color = AmberGold, fontWeight = FontWeight.Bold)
                    }
                    Text(lanStatus, style = MaterialTheme.typography.labelMedium, color = if (isLanActive) EmeraldVital else TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!isLanActive) {
                            Button(
                                onClick = { onHostLan(GameMode.ENDLESS) },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = SpireVoid),
                                modifier = Modifier.height(48.dp).testTag("host_lan_button")
                            ) {
                                Text("创建局域网房", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = onLaunchLanMatch,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVital, contentColor = SpireVoid),
                                modifier = Modifier.height(48.dp).testTag("launch_lan_match_button")
                            ) {
                                Text("进入局域网战局", fontWeight = FontWeight.Bold)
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
                            label = { Text("房主 IP (例 192.168.1.5)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("lan_ip_input")
                        )
                        Button(
                            onClick = { if (manualIp.isNotBlank()) onJoinLan(manualIp, null, null) },
                            modifier = Modifier.height(50.dp).testTag("join_lan_ip_button")
                        ) {
                            Text("连接")
                        }
                    }

                    if (lanRooms.isNotEmpty()) {
                        Text("附近局域网房间：", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                        lanRooms.forEach { beacon ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${beacon.hostName} (${beacon.hostIp})", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Button(
                                    onClick = { onJoinLan(beacon.hostIp, beacon.seed, beacon.mode) },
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
    leaderboardState: UiState<List<LeaderboardEntry>>,
    claimedAchievementIds: Set<String>,
    isConditionMet: (AchievementSpec) -> Boolean,
    onClaimAchievement: (String) -> Unit,
    onClaimAllAchievements: () -> Unit
) {
    val claimableList = remember(profile, claimedAchievementIds) {
        EventAndAchievementCatalog.achievements.filter { ach ->
            ach.id !in claimedAchievementIds &&
                (ach.id in profile.unlockedAchievementIds || isConditionMet(ach))
        }
    }
    var showLeaderboard by remember { mutableStateOf(claimableList.isEmpty()) }
    val unlockedCount = remember(profile) {
        EventAndAchievementCatalog.achievements.count { ach ->
            ach.id in profile.unlockedAchievementIds || isConditionMet(ach)
        }
    }
    val claimableShardsTotal = claimableList.sumOf { it.rewardShards }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showLeaderboard = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showLeaderboard) AmberGold else SpireSurfaceElevated,
                        contentColor = if (showLeaderboard) SpireVoid else TextPrimary
                    ),
                    modifier = Modifier.height(48.dp).testTag("subtab_leaderboard")
                ) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = "战绩榜", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("无尽战绩榜", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { showLeaderboard = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!showLeaderboard) ArcaneViolet else SpireSurfaceElevated,
                        contentColor = if (!showLeaderboard) SpireVoid else TextPrimary
                    ),
                    modifier = Modifier.height(48.dp).testTag("subtab_achievements")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "成就奖励", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (claimableList.isNotEmpty()) {
                            "成就 ($unlockedCount/${EventAndAchievementCatalog.achievements.size}) 可领${claimableList.size}"
                        } else {
                            "成就 ($unlockedCount/${EventAndAchievementCatalog.achievements.size})"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (!showLeaderboard && claimableList.isNotEmpty()) {
                Button(
                    onClick = onClaimAllAchievements,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = SpireVoid),
                    modifier = Modifier.height(48.dp).testTag("claim_all_achievements_button")
                ) {
                    Icon(Icons.Default.CardGiftcard, contentDescription = "一键领取", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("一键领取 +${claimableShardsTotal}◆", fontWeight = FontWeight.Black)
                }
            }
        }

        if (showLeaderboard) {
            when (leaderboardState) {
                is UiState.Loading -> Text("正在读取榜单…", color = TextSecondary)
                is UiState.Error -> Text(leaderboardState.message, color = CrimsonMoon)
                is UiState.Success -> {
                    if (leaderboardState.data.isEmpty()) {
                        Surface(
                            color = SpireSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "还没有探险记录。打完第一局就会出现在这里！",
                                style = MaterialTheme.typography.bodyMedium,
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
                                    border = BorderStroke(1.dp, if (entry.userId == profile.userId) AmberGold else SpireBorder),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("#${idx + 1}", style = MaterialTheme.typography.titleMedium, color = rankColor, fontWeight = FontWeight.Black)
                                            Column {
                                                Text(entry.playerName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                                Text(
                                                    "${HeroCatalog.heroById(entry.heroId).name}  ${entry.mode}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text("F${entry.endlessFloor}", style = MaterialTheme.typography.labelLarge, color = CyberCyan, fontWeight = FontWeight.Bold)
                                            Text("${entry.score} 分", style = MaterialTheme.typography.labelLarge, color = AmberGold, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val sortedAchievements = remember(profile, claimedAchievementIds) {
                EventAndAchievementCatalog.achievements.sortedBy { ach ->
                    val met = ach.id in profile.unlockedAchievementIds || isConditionMet(ach)
                    val claimed = ach.id in claimedAchievementIds
                    when {
                        met && !claimed -> 0 // Claimable first!
                        !met -> 1            // In-progress next
                        else -> 2            // Claimed last
                    }
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(sortedAchievements, key = { it.id }) { ach ->
                    val achieved = ach.id in profile.unlockedAchievementIds || isConditionMet(ach)
                    val claimed = ach.id in claimedAchievementIds
                    val borderColor = when {
                        achieved && !claimed -> AmberGold
                        claimed -> EmeraldVital.copy(alpha = 0.7f)
                        else -> SpireBorder
                    }
                    Surface(
                        color = when {
                            achieved && !claimed -> AmberGold.copy(alpha = 0.14f)
                            claimed -> EmeraldVital.copy(alpha = 0.10f)
                            else -> SpireSurfaceElevated
                        },
                        border = BorderStroke(if (achieved && !claimed) 1.5.dp else 1.dp, borderColor),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = ArcaneViolet.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = ach.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFD8B4FE),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = ach.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = when {
                                            achieved && !claimed -> AmberGold
                                            claimed -> EmeraldVital
                                            else -> TextPrimary
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (ach.rewardTitle.isNotBlank()) {
                                        Surface(
                                            color = CyberCyan.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(5.dp)
                                        ) {
                                            Text(
                                                text = "称号：${ach.rewardTitle}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyberCyan,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(ach.desc, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Spacer(Modifier.width(8.dp))
                            when {
                                achieved && !claimed -> {
                                    Button(
                                        onClick = { onClaimAchievement(ach.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = SpireVoid),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(48.dp).testTag("claim_ach_${ach.id}")
                                    ) {
                                        Text("领取 +${ach.rewardShards}◆", fontWeight = FontWeight.Black)
                                    }
                                }
                                claimed -> {
                                    Surface(
                                        color = EmeraldVital.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, EmeraldVital.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "✓ 已领取",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = EmeraldVital,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                else -> {
                                    Text(
                                        text = "+${ach.rewardShards}◆",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = AmberGold.copy(alpha = 0.85f),
                                        fontWeight = FontWeight.Bold
                                    )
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
fun SettingsPanel(
    profile: UserProfile,
    displayInfo: DisplayRefreshInfo,
    controlSettings: PlayerControlSettings,
    onSelectTargetFps: (Int) -> Unit,
    onUpdateControlSettings: ((PlayerControlSettings) -> PlayerControlSettings) -> Unit,
    onOpenKeybindEditor: () -> Unit,
    onImportCustomBossBgm: (List<Pair<String, String>>) -> Unit,
    onRemoveCustomBossBgm: (String) -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onSignOut: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var nameDraft by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    val fpsChoices = listOf(60, 120, 144, 240)

    // Zero-permission SAF multi-audio picker (100% Google Play & Creator Program compliant)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val imported = uris.mapNotNull { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val displayName = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "自定义Boss音乐"
                uri.toString() to displayName.substringBeforeLast('.')
            }
            if (imported.isNotEmpty()) {
                onImportCustomBossBgm(imported)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Audio Volume & Haptics Card
        item {
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "音量设置", tint = AmberGold)
                        Text("音量与震动", style = MaterialTheme.typography.titleMedium, color = AmberGold, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("总音量", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.width(72.dp))
                        Slider(
                            value = controlSettings.masterVolume,
                            onValueChange = { v -> onUpdateControlSettings { it.copy(masterVolume = v.coerceIn(0f, 1f)) } },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold),
                            modifier = Modifier.weight(1f).testTag("master_volume_slider")
                        )
                        Text("${(controlSettings.masterVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = AmberGold, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("战斗音效", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.width(72.dp))
                        Slider(
                            value = controlSettings.sfxVolume,
                            onValueChange = { v -> onUpdateControlSettings { it.copy(sfxVolume = v.coerceIn(0f, 1f)) } },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = CyberCyan, activeTrackColor = CyberCyan),
                            modifier = Modifier.weight(1f).testTag("sfx_volume_slider")
                        )
                        Text("${(controlSettings.sfxVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = CyberCyan, fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Boss 音乐", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.width(72.dp))
                        Slider(
                            value = controlSettings.bgmVolume,
                            onValueChange = { v -> onUpdateControlSettings { it.copy(bgmVolume = v.coerceIn(0f, 1f)) } },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = ArcaneViolet, activeTrackColor = ArcaneViolet),
                            modifier = Modifier.weight(1f).testTag("bgm_volume_slider")
                        )
                        Text("${(controlSettings.bgmVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = Color(0xFFD8B4FE), fontWeight = FontWeight.Bold, modifier = Modifier.width(42.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("触觉震动反馈", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("暴击、击杀与受击时的震动反馈", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Switch(
                            checked = controlSettings.hapticsEnabled,
                            onCheckedChange = { checked -> onUpdateControlSettings { it.copy(hapticsEnabled = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = SpireVoid, checkedTrackColor = EmeraldVital),
                            modifier = Modifier.testTag("haptics_switch")
                        )
                    }
                }
            }
        }

        // 1.5 Boss Fight Custom Music Card (Built-in 3 synth rock themes + User SAF import)
        item {
            val customPairs = remember(controlSettings.customBossBgmUris, controlSettings.customBossBgmNames) {
                controlSettings.customBossBgmUris.zip(controlSettings.customBossBgmNames)
            }
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.72f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.MusicNote, contentDescription = "Boss战音乐", tint = Color(0xFFD8B4FE))
                            Text("Boss 战音乐（随机轮播）", style = MaterialTheme.typography.titleMedium, color = Color(0xFFD8B4FE), fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneViolet, contentColor = TextPrimary),
                            modifier = Modifier.height(48.dp).testTag("import_boss_bgm_button")
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = "导入音乐", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("导入本地音乐", fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        text = if (customPairs.isEmpty()) {
                            "默认在 Boss 战随机播放 3 首内置像素摇滚曲目；你也可以导入手机里的 MP3/OGG/FLAC 音乐，Boss 战自动随机播放！"
                        } else {
                            "已导入 ${customPairs.size} 首自定义曲目，Boss 战将优先随机播放你的曲库："
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (customPairs.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            customPairs.forEachIndexed { idx, (uri, title) ->
                                Surface(
                                    color = SpireVoid.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "♪ ${idx + 1}. $title",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CyberCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onRemoveCustomBossBgm(uri) },
                                            modifier = Modifier.testTag("remove_bgm_$idx")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "移除曲目",
                                                tint = CrimsonMoon
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Custom Keybinds & Layout Card
        item {
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, EmeraldVital.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.OpenWith, contentDescription = "自定义键位", tint = EmeraldVital)
                        Text("操作与自定义键位", style = MaterialTheme.typography.titleMedium, color = EmeraldVital, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("按键缩放", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.width(64.dp))
                        Slider(
                            value = controlSettings.controlScale,
                            onValueChange = { v -> onUpdateControlSettings { it.copy(controlScale = v.coerceIn(0.8f, 1.3f)) } },
                            valueRange = 0.8f..1.3f,
                            colors = SliderDefaults.colors(thumbColor = EmeraldVital, activeTrackColor = EmeraldVital),
                            modifier = Modifier.weight(1f).testTag("settings_scale_slider")
                        )
                        Text("${(controlSettings.controlScale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = EmeraldVital, fontWeight = FontWeight.Bold, modifier = Modifier.width(46.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("悬浮移动摇杆（推荐）", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(
                                text = if (controlSettings.floatingMoveJoystick) {
                                    "已开启：点击左半屏任意位置即可从中心直接拖动走位"
                                } else {
                                    "已关闭：摇杆固定在左下角默认位置"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = controlSettings.floatingMoveJoystick,
                            onCheckedChange = { checked -> onUpdateControlSettings { it.copy(floatingMoveJoystick = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = SpireVoid, checkedTrackColor = AmberGold),
                            modifier = Modifier.testTag("settings_floating_joystick_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("左手镜像模式", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("对调移动摇杆与攻击技能区位置", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Switch(
                            checked = controlSettings.leftHandedMode,
                            onCheckedChange = { checked -> onUpdateControlSettings { it.copy(leftHandedMode = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = SpireVoid, checkedTrackColor = EmeraldVital),
                            modifier = Modifier.testTag("settings_lefthand_switch")
                        )
                    }
                    Button(
                        onClick = onOpenKeybindEditor,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldVital, contentColor = SpireVoid),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_keybind_editor_button")
                    ) {
                        Icon(Icons.Default.OpenWith, contentDescription = "打开键位编辑器", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("拖动自定义按键位置", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Refresh Rate & Power Optimization Card
        item {
            Surface(
                color = SpireSurfaceElevated,
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Speed, contentDescription = "画面帧率与性能", tint = CyberCyan)
                        Text("画面帧率与功耗优化", style = MaterialTheme.typography.titleMedium, color = CyberCyan, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "当前屏幕 ${displayInfo.activeRefreshRate.toInt()}Hz，最高支持 ${displayInfo.maxSupportedRefreshRate.toInt()}Hz",
                        style = MaterialTheme.typography.bodySmall,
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.BatterySaver, contentDescription = "省电模式", tint = EmeraldVital, modifier = Modifier.size(20.dp))
                            Column {
                                Text("低功耗省电渲染模式", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text("锁定 60Hz 绘制并精简辉光叠加，显著降低发热与耗电", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                        Switch(
                            checked = controlSettings.powerSaveMode,
                            onCheckedChange = { checked -> onUpdateControlSettings { it.copy(powerSaveMode = checked) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = SpireVoid, checkedTrackColor = EmeraldVital),
                            modifier = Modifier.testTag("power_save_switch")
                        )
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
                    Text("玩家档案", style = MaterialTheme.typography.titleMedium, color = AmberGold, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { if (it.length <= 30) nameDraft = it },
                            label = { Text("联机昵称") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("display_name_input")
                        )
                        Button(
                            onClick = { onUpdateDisplayName(nameDraft) },
                            modifier = Modifier.height(50.dp).testTag("save_name_button")
                        ) {
                            Text("改名")
                        }
                    }
                    Text(
                        text = "出征 ${profile.totalRuns} 局   击杀 ${profile.totalKills}   锻造 ${profile.totalSyntheses} 次",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = "版本 v${BuildConfig.VERSION_NAME}",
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
                            Text("退出账号", color = CrimsonMoon)
                        }
                    } else {
                        Text(
                            text = "本地存档已开启，更新保留进度",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldVital
                        )
                    }
                }
            }
        }
    }
}
