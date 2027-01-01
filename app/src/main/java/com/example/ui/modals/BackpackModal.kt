package com.example.ui.modals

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.RoguelikeRelic
import com.example.game.catalog.SkillSpec
import com.example.game.catalog.WeaponInstance
import com.example.game.engine.HudSnapshot
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.PixelRpgFrame
import com.example.ui.PixelVitalBar
import com.example.ui.RpgGameButton
import com.example.ui.RpgTier
import com.example.ui.consumeAllPointerEvents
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
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Redesigned 2-column landscape in-run backpack modal (layout geometry inspired by classic RPG
 * dossier + loadout sheets, styled in original SpireBlade pixel-RPG beveled framing with live telemetry).
 * Forging and skill-book shopping remain strictly at map random events (Forge Anvil / Dungeon Merchant).
 */
@Composable
fun BackpackModal(
    hud: HudSnapshot,
    skinId: String,
    onSelectWeapon: (Int) -> Unit,
    onSwapWeaponSlots: (Int, Int) -> Unit,
    onDropWeapon: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = 背包, 1 = Buff
    var selectedIdx by remember {
        mutableIntStateOf(hud.activeWeaponIndex.coerceIn(0, (hud.weapons.size - 1).coerceAtLeast(0)))
    }
    var quickSwapHint by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(hud.weapons.size) {
        if (hud.weapons.isNotEmpty() && selectedIdx !in hud.weapons.indices) {
            selectedIdx = hud.activeWeaponIndex.coerceIn(0, hud.weapons.lastIndex)
        }
    }

    val safeSelectedIdx = if (hud.weapons.isNotEmpty()) selectedIdx.coerceIn(0, hud.weapons.lastIndex) else -1
    val selectedWeapon = hud.weapons.getOrNull(safeSelectedIdx)
    val skin = remember(skinId) { HeroCatalog.skinById(skinId) }
    val heroBmp = remember(hud.hero.id, skinId) { PixelSpriteAtlas.heroineSprite(hud.hero.id, skinId) }
    val petBmp = remember(hud.petSpec.id, hud.petSkinId) { PixelSpriteAtlas.petSprite(hud.petSpec, hud.petSkinId) }
    val heartIcon = remember { PixelSpriteAtlas.hudIcon("heart") }
    val shieldIcon = remember { PixelSpriteAtlas.hudIcon("shield") }
    val energyIcon = remember { PixelSpriteAtlas.hudIcon("energy") }
    val bagIcon = remember { PixelSpriteAtlas.hudIcon("bag") }
    val coinIcon = remember { PixelSpriteAtlas.hudIcon("coin") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD806040D))
            .consumeAllPointerEvents()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 840.dp)
                .fillMaxHeight(0.90f)
                .heightIn(max = 460.dp),
            tier = RpgTier.CANVAS,
            borderColor = skin.accentColor.copy(alpha = 0.88f),
            backgroundColor = Color(0xF5100D20),
            cutSize = 7.dp,
            showRivets = true
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // LEFT COLUMN (30%): Hero Tactical Dossier
                HeroDossierColumn(
                    hud = hud,
                    skinAccent = skin.accentColor,
                    skinQualityLabel = skin.quality.label,
                    heroBmp = heroBmp,
                    petBmp = petBmp,
                    heartIcon = heartIcon,
                    shieldIcon = shieldIcon,
                    energyIcon = energyIcon,
                    modifier = Modifier
                        .weight(0.30f)
                        .fillMaxHeight()
                )

                // RIGHT COLUMN (70%): Header Tabs + Loadout / Reserve / Inspector OR Buffs
                Column(
                    modifier = Modifier
                        .weight(0.70f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header row: [背包] [Buff] tabs + compact run status + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RpgGameButton(
                                onClick = { selectedTab = 0 },
                                containerColor = if (selectedTab == 0) AmberGold else RpgTier.SLOT.bg,
                                contentColor = if (selectedTab == 0) SpireVoid else TextPrimary,
                                modifier = Modifier.height(42.dp).testTag("bag_tab_weapons")
                            ) {
                                Image(
                                    bitmap = bagIcon,
                                    contentDescription = "背包",
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text("背包", fontWeight = FontWeight.Black)
                            }
                            RpgGameButton(
                                onClick = { selectedTab = 1 },
                                containerColor = if (selectedTab == 1) CyberCyan else RpgTier.SLOT.bg,
                                contentColor = if (selectedTab == 1) SpireVoid else TextPrimary,
                                modifier = Modifier.height(42.dp).testTag("bag_tab_buffs")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "Buff", modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Buff (${hud.relicsOwned.size})", fontWeight = FontWeight.Black)
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = Color(0xFF17132B),
                                border = BorderStroke(1.dp, Color(0xFF473F6E)),
                                shape = CutCornerShape(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "F${hud.floor}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyberCyan,
                                        fontWeight = FontWeight.Black
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Image(
                                            bitmap = coinIcon,
                                            contentDescription = "金币",
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "${hud.gold}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "击杀${hud.kills}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(36.dp).testTag("close_bag_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "关闭", tint = TextSecondary)
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        // UPPER ROW: 3 Horizontal Loadout Cards (主武器 / 副武器 1 / 副武器 2)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val roleLabels = listOf("主武器", "副武器 1", "副武器 2")
                            for (slotIdx in 0 until 3) {
                                val wpn = hud.weapons.getOrNull(slotIdx)
                                val isEquipped = wpn != null && slotIdx == hud.activeWeaponIndex
                                val isSelected = wpn != null && slotIdx == safeSelectedIdx
                                val unlocked = slotIdx < hud.maxBagSlots
                                QuickLoadoutWeaponCard(
                                    roleLabel = roleLabels[slotIdx],
                                    slotIndex = slotIdx,
                                    weapon = wpn,
                                    isEquipped = isEquipped,
                                    isSelected = isSelected,
                                    unlocked = unlocked,
                                    onClick = {
                                        quickSwapHint = null
                                        if (wpn != null) {
                                            if (selectedIdx == slotIdx) {
                                                onSelectWeapon(slotIdx)
                                            } else {
                                                selectedIdx = slotIdx
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }

                        // LOWER SPLIT: 2×3 Reserve Grid (45%) | Weapon Detail Inspector (55%)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReserveBackpackGridPane(
                                hud = hud,
                                selectedIdx = safeSelectedIdx,
                                hintText = quickSwapHint,
                                onSelectSlot = { slotIdx ->
                                    quickSwapHint = null
                                    selectedIdx = slotIdx
                                },
                                onTapLocked = {
                                    quickSwapHint = "可在营地升级「战术行囊」解锁更多备战格"
                                },
                                modifier = Modifier
                                    .weight(0.45f)
                                    .fillMaxHeight()
                            )

                            WeaponDetailInspectorPane(
                                weapon = selectedWeapon,
                                selectedIdx = safeSelectedIdx,
                                hud = hud,
                                onEquip = {
                                    if (safeSelectedIdx in hud.weapons.indices) {
                                        onSelectWeapon(safeSelectedIdx)
                                    }
                                },
                                onSwapToQuickSlot = { targetQuickSlot ->
                                    if (safeSelectedIdx >= 3 && safeSelectedIdx in hud.weapons.indices) {
                                        onSwapWeaponSlots(safeSelectedIdx, targetQuickSlot)
                                        selectedIdx = targetQuickSlot
                                    }
                                },
                                onDrop = {
                                    if (safeSelectedIdx in hud.weapons.indices) {
                                        onDropWeapon(safeSelectedIdx)
                                    }
                                },
                                modifier = Modifier
                                    .weight(0.55f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
                        // BUFF TAB: Active Skills + Aggregated Bonus Strip + 2-Column Relic Grid
                        BuffTabPane(
                            hud = hud,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroDossierColumn(
    hud: HudSnapshot,
    skinAccent: Color,
    skinQualityLabel: String,
    heroBmp: androidx.compose.ui.graphics.ImageBitmap,
    petBmp: androidx.compose.ui.graphics.ImageBitmap,
    heartIcon: androidx.compose.ui.graphics.ImageBitmap,
    shieldIcon: androidx.compose.ui.graphics.ImageBitmap,
    energyIcon: androidx.compose.ui.graphics.ImageBitmap,
    modifier: Modifier = Modifier
) {
    PixelRpgFrame(
        modifier = modifier,
        tier = RpgTier.SECTION,
        borderColor = skinAccent.copy(alpha = 0.72f),
        backgroundColor = Color(0xEC141128),
        cutSize = 5.dp,
        showRivets = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "角色信息",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberCyan,
                    fontWeight = FontWeight.Black
                )
                Surface(
                    color = skinAccent.copy(alpha = 0.18f),
                    border = BorderStroke(0.8.dp, skinAccent.copy(alpha = 0.75f)),
                    shape = CutCornerShape(3.dp)
                ) {
                    Text(
                        text = skinQualityLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.5.sp,
                        color = skinAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                Text(
                    text = hud.hero.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.5.sp,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = hud.hero.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Full-body Hero Sprite Showcase with Radial Glow + Companion Badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(CutCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF0A0817), Color(0xFF1A1534), Color(0xFF0C0A18))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(skinAccent.copy(alpha = 0.30f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.54f),
                            radius = size.minDimension * 0.62f
                        )
                    )
                    // Pedestal ring beneath boots
                    drawOval(
                        color = skinAccent.copy(alpha = 0.45f),
                        topLeft = Offset(size.width * 0.22f, size.height * 0.80f),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.10f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                    // Subtle scanlines for crisp arcade depth
                    var y = 6.dp.toPx()
                    while (y < size.height) {
                        drawLine(Color(0x0DFFFFFF), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += 8.dp.toPx()
                    }
                }
                Image(
                    bitmap = heroBmp,
                    contentDescription = hud.hero.name,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 10.dp)
                )
                // Companion Pet Badge
                Surface(
                    color = Color(0xDC0D0A1B),
                    border = BorderStroke(1.dp, hud.petSpec.accentColor.copy(alpha = 0.8f)),
                    shape = CutCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Image(
                            bitmap = petBmp,
                            contentDescription = hud.petSpec.name,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Lv.${hud.petLevel}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 8.5.sp,
                            color = hud.petSpec.accentColor,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            // 3 Shared Pixel Vital Bars
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PixelVitalBar(heartIcon, "生命", hud.hp, hud.maxHp, CrimsonMoon, valueWidth = 48.dp)
                PixelVitalBar(shieldIcon, "护盾", hud.shield, hud.maxShield, AmberGold, valueWidth = 48.dp)
                PixelVitalBar(energyIcon, "能量", hud.energy, hud.maxEnergy, CyberCyan, valueWidth = 48.dp)
            }

            // Compact Live Combat Telemetry Chips (2×2)
            Surface(
                color = Color(0xFF0E0B1C),
                border = BorderStroke(1.dp, Color(0xFF393259)),
                shape = CutCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DossierStatChip("攻击", "${(hud.atkMultiplier * 100f).roundToInt()}%", AmberGold)
                        DossierStatChip("暴击", "${(hud.critRate * 100f).roundToInt()}%", CrimsonMoon)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DossierStatChip("攻速", "${(hud.fireRateMult * 100f).roundToInt()}%", CyberCyan)
                        DossierStatChip("移速", "${(hud.moveSpeedMult * 100f).roundToInt()}%", EmeraldVital)
                    }
                }
            }
        }
    }
}

@Composable
private fun DossierStatChip(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.5.sp,
            color = color,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun QuickLoadoutWeaponCard(
    roleLabel: String,
    slotIndex: Int,
    weapon: WeaponInstance?,
    isEquipped: Boolean,
    isSelected: Boolean,
    unlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lockIcon = remember { PixelSpriteAtlas.hudIcon("lock") }
    val borderColor = when {
        weapon != null && isSelected -> weapon.rarity.color
        weapon != null && isEquipped -> weapon.rarity.color.copy(alpha = 0.88f)
        weapon != null -> weapon.rarity.color.copy(alpha = 0.50f)
        unlocked -> Color(0xFF423B66)
        else -> Color(0xFF2D2842)
    }
    val bgColor = when {
        weapon != null && isSelected -> weapon.rarity.color.copy(alpha = 0.20f)
        weapon != null -> Color(0xFF19152E)
        unlocked -> Color(0xFF120F22)
        else -> Color(0xAA0C0A16)
    }

    PixelRpgFrame(
        onClick = if (weapon != null) onClick else null,
        tier = RpgTier.SLOT,
        borderColor = borderColor,
        accentStripeColor = if (isSelected && weapon != null) weapon.rarity.color else null,
        backgroundColor = bgColor,
        cutSize = 5.dp,
        showRivets = isEquipped,
        modifier = if (weapon != null) modifier.testTag("bag_weapon_$slotIndex") else modifier
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (weapon != null) {
                    val wpnBmp = remember(weapon.template.id) { PixelSpriteAtlas.weaponSprite(weapon.template) }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Image(
                                bitmap = wpnBmp,
                                contentDescription = weapon.displayName,
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.fillMaxSize().padding(2.dp)
                            )
                            if (weapon.isSignature) {
                                Surface(
                                    color = Color(0xE01A1205),
                                    border = BorderStroke(0.8.dp, AmberGold.copy(alpha = 0.85f)),
                                    shape = RoundedCornerShape(3.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .testTag("signature_lock_badge_$slotIndex")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Image(
                                            bitmap = lockIcon,
                                            contentDescription = "专属绑定",
                                            filterQuality = FilterQuality.None,
                                            modifier = Modifier.size(9.dp)
                                        )
                                        Text(
                                            text = "专属",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.sp,
                                            color = AmberGold,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            } else if (isEquipped) {
                                Surface(
                                    color = EmeraldVital.copy(alpha = 0.25f),
                                    border = BorderStroke(0.8.dp, EmeraldVital),
                                    shape = RoundedCornerShape(3.dp),
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Text(
                                        text = "出战",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 8.sp,
                                        color = EmeraldVital,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "[${weapon.rarity.label}] ${weapon.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.5.sp,
                            color = weapon.rarity.color,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!unlocked) {
                            Icon(Icons.Default.Lock, contentDescription = "未解锁", tint = TextSecondary.copy(alpha = 0.55f), modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = if (unlocked) "空槽位" else "未解锁",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.5.sp,
                            color = TextSecondary.copy(alpha = 0.6f)
                        )
                    }
                }
            }
            // Bottom Role Ribbon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        when {
                            isEquipped -> (weapon?.rarity?.color ?: AmberGold).copy(alpha = 0.34f)
                            weapon != null -> Color(0xFF231F3D)
                            else -> Color(0xFF171329)
                        }
                    )
                    .padding(vertical = 2.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isEquipped) "$roleLabel · 使用中" else roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = if (isEquipped) Color.White else TextSecondary,
                    fontWeight = if (isEquipped) FontWeight.Black else FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ReserveBackpackGridPane(
    hud: HudSnapshot,
    selectedIdx: Int,
    hintText: String?,
    onSelectSlot: (Int) -> Unit,
    onTapLocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reserveCap = (hud.maxBagSlots - 3).coerceAtLeast(0)
    val reserveUsed = (hud.weapons.size - 3).coerceAtLeast(0)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // 2 rows × 3 columns = 6 cells (indices 3..7 map to reserve weapons; 6th cell is SpireBlade map-event note)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (rowIdx in 0 until 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (colIdx in 0 until 3) {
                        val cellNum = rowIdx * 3 + colIdx
                        if (cellNum < 5) {
                            val weaponIdx = 3 + cellNum
                            val unlocked = weaponIdx < hud.maxBagSlots
                            val wpn = hud.weapons.getOrNull(weaponIdx)
                            val isSelected = wpn != null && weaponIdx == selectedIdx
                            val isEquipped = wpn != null && weaponIdx == hud.activeWeaponIndex
                            ReserveGridCell(
                                weaponIdx = weaponIdx,
                                weapon = wpn,
                                unlocked = unlocked,
                                isSelected = isSelected,
                                isEquipped = isEquipped,
                                onClick = {
                                    if (wpn != null) onSelectSlot(weaponIdx)
                                    else if (!unlocked) onTapLocked()
                                },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        } else {
                            // 6th Cell: Crisp tactical reminder that forging/merchant appear in the map
                            PixelRpgFrame(
                                tier = RpgTier.CANVAS,
                                borderColor = Color(0xFF3E385C),
                                backgroundColor = Color(0xC8120F22),
                                cutSize = 4.dp,
                                showRivets = false,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Default.Handyman,
                                        contentDescription = "地图奇遇",
                                        tint = AmberGold.copy(alpha = 0.72f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "星炉/行商\n地图偶遇",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 8.sp,
                                        lineHeight = 10.sp,
                                        color = TextSecondary.copy(alpha = 0.85f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Capacity Footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "背包容量: ${hud.weapons.size}/${hud.maxBagSlots}",
                style = MaterialTheme.typography.labelSmall,
                color = if (hud.weapons.size >= hud.maxBagSlots) AmberGold else CyberCyan,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "备战格 $reserveUsed/$reserveCap",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = TextSecondary
            )
        }
        if (!hintText.isNullOrBlank()) {
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = AmberGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReserveGridCell(
    weaponIdx: Int,
    weapon: WeaponInstance?,
    unlocked: Boolean,
    isSelected: Boolean,
    isEquipped: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        weapon != null && isSelected -> weapon.rarity.color
        weapon != null -> weapon.rarity.color.copy(alpha = 0.58f)
        unlocked -> Color(0xFF3E385D)
        else -> Color(0xFF28233A)
    }
    PixelRpgFrame(
        onClick = if (weapon != null || !unlocked) onClick else null,
        tier = RpgTier.SLOT,
        borderColor = borderColor,
        backgroundColor = when {
            weapon != null && isSelected -> weapon.rarity.color.copy(alpha = 0.22f)
            weapon != null -> Color(0xFF1A1631)
            unlocked -> Color(0xFF120F22)
            else -> Color(0x990B0914)
        },
        cutSize = 4.dp,
        showRivets = false,
        modifier = if (weapon != null) modifier.testTag("bag_weapon_$weaponIdx") else modifier
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                weapon != null -> {
                    val bmp = remember(weapon.template.id) { PixelSpriteAtlas.weaponSprite(weapon.template) }
                    Image(
                        bitmap = bmp,
                        contentDescription = weapon.displayName,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.fillMaxSize().padding(7.dp)
                    )
                    if (isEquipped) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(EmeraldVital)
                        )
                    }
                }
                !unlocked -> {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "未解锁备战格",
                        tint = TextSecondary.copy(alpha = 0.42f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WeaponDetailInspectorPane(
    weapon: WeaponInstance?,
    selectedIdx: Int,
    hud: HudSnapshot,
    onEquip: () -> Unit,
    onSwapToQuickSlot: (Int) -> Unit,
    onDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    PixelRpgFrame(
        modifier = modifier,
        tier = RpgTier.SECTION,
        borderColor = weapon?.rarity?.color?.copy(alpha = 0.80f) ?: SpireBorder,
        accentStripeColor = weapon?.rarity?.color,
        backgroundColor = Color(0xEC131026),
        cutSize = 5.dp,
        showRivets = false
    ) {
        if (weapon == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("选择任意武器查看详情", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            return@PixelRpgFrame
        }

        val isEquipped = selectedIdx == hud.activeWeaponIndex
        val estDps = ((weapon.effectiveDamage * weapon.effectiveProjectileCount) /
            weapon.effectiveFireInterval.coerceAtLeast(0.05f) * hud.atkMultiplier * hud.fireRateMult).roundToInt()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Scrollable stat body so compact phones never clip details
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "[${weapon.rarity.label}] ${weapon.displayName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = weapon.rarity.color,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isEquipped) {
                        Surface(
                            color = EmeraldVital.copy(alpha = 0.22f),
                            border = BorderStroke(0.8.dp, EmeraldVital),
                            shape = CutCornerShape(3.dp)
                        ) {
                            Text(
                                text = "装备中",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.5.sp,
                                color = EmeraldVital,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "品质: ${weapon.rarity.label}  |  强化: +${weapon.upgradeLevel}  |  类型: ${weapon.template.type.label}",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.5.sp,
                    color = TextSecondary
                )

                // 2-Column Live Computed Stat Grid
                Surface(
                    color = Color(0xFF0C0A18),
                    border = BorderStroke(1.dp, Color(0xFF332D52)),
                    shape = CutCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            InspectorStatPair("单发攻击", "${weapon.effectiveDamage}", AmberGold, Modifier.weight(1f))
                            InspectorStatPair("预估秒伤", "$estDps", CrimsonMoon, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            InspectorStatPair("攻速频率", String.format(Locale.US, "%.2f/s", 1f / weapon.effectiveFireInterval.coerceAtLeast(0.05f)), CyberCyan, Modifier.weight(1f))
                            InspectorStatPair("单发弹体", "${weapon.effectiveProjectileCount}", EmeraldVital, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            InspectorStatPair("能量消耗", "${weapon.effectiveEnergyCost}", Color(0xFF7DD3FC), Modifier.weight(1f))
                            InspectorStatPair("有效射程", "${weapon.template.range.roundToInt()}", TextPrimary, Modifier.weight(1f))
                        }
                    }
                }

                Text(
                    text = "${weapon.template.trajectory.label} · ${weapon.template.trajectory.shortHint}",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.5.sp,
                    color = CyberCyan.copy(alpha = 0.92f)
                )

                // Color-coded Affix Chips
                if (weapon.affixes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        weapon.affixes.forEach { affix ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Surface(
                                    color = affix.color.copy(alpha = 0.20f),
                                    border = BorderStroke(0.8.dp, affix.color.copy(alpha = 0.78f)),
                                    shape = RoundedCornerShape(3.dp)
                                ) {
                                    Text(
                                        text = affix.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 8.5.sp,
                                        color = affix.color,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = affix.shortDesc,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.5.sp,
                                    color = TextPrimary.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (weapon.isSignature) {
                    Text(
                        text = "✦ 专属绑定武器：不可丢弃或作为锻造祭品",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = AmberGold
                    )
                }
            }

            // Bottom Action Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEquipped) {
                    Surface(
                        color = EmeraldVital.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, EmeraldVital.copy(alpha = 0.75f)),
                        shape = CutCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "使用中", tint = EmeraldVital, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("当前使用中", style = MaterialTheme.typography.labelSmall, color = EmeraldVital, fontWeight = FontWeight.Black)
                        }
                    }
                } else {
                    RpgGameButton(
                        onClick = onEquip,
                        containerColor = AmberGold,
                        contentColor = SpireVoid,
                        modifier = Modifier.weight(1f).height(34.dp)
                    ) {
                        Text("切换出战", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                    }
                }

                // Reserve weapons can swap straight into Quick Slot 2 (index 1) or 3 (index 2)
                if (selectedIdx >= 3 && !weapon.isSignature) {
                    val targetSlot = if (hud.weapons.getOrNull(1)?.isSignature == false) 1 else 2
                    val targetAllowed = hud.weapons.size > targetSlot && hud.weapons[targetSlot].isSignature.not()
                    if (targetAllowed) {
                        OutlinedButton(
                            onClick = { onSwapToQuickSlot(targetSlot) },
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.85f)),
                            shape = CutCornerShape(4.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "装入快捷栏", tint = CyberCyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("入副武$targetSlot", style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (!weapon.isSignature && hud.weapons.size > 1) {
                    OutlinedButton(
                        onClick = onDrop,
                        border = BorderStroke(1.dp, CrimsonMoon.copy(alpha = 0.85f)),
                        shape = CutCornerShape(4.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp).testTag("drop_weapon_$selectedIdx")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "丢弃武器", tint = CrimsonMoon, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("丢弃", style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp, color = CrimsonMoon, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorStatPair(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.5.sp,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = color,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun BuffTabPane(hud: HudSnapshot, modifier: Modifier = Modifier) {
    val scrollState = rememberScrollState()
    val groupedRelics = remember(hud.relicsOwned) {
        val map = LinkedHashMap<String, Pair<RoguelikeRelic, Int>>()
        for (r in hud.relicsOwned) {
            val prev = map[r.id]
            map[r.id] = if (prev == null) r to 1 else prev.first to (prev.second + 1)
        }
        map.values.toList()
    }

    Column(
        modifier = modifier.verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Active Equipped Skills Band
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActiveSkillSummaryCard("技能", hud.equippedSkill1, CyberCyan, hud.skillCooldownTotal, Modifier.weight(1f))
            ActiveSkillSummaryCard("奥义", hud.equippedSkill2, AmberGold, hud.skill2CooldownTotal, Modifier.weight(1f))
        }

        // Aggregated Run Bonuses Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BonusSummaryPill("攻", "${(hud.atkMultiplier * 100f).roundToInt()}%", AmberGold, Modifier.weight(1f))
            BonusSummaryPill("暴", "${(hud.critRate * 100f).roundToInt()}%", CrimsonMoon, Modifier.weight(1f))
            BonusSummaryPill("爆伤", "${(hud.critDamageMult * 100f).roundToInt()}%", Color(0xFFFF8C42), Modifier.weight(1f))
            BonusSummaryPill("CD减", "${(hud.skillCdrReduction * 100f).roundToInt()}%", ArcaneViolet, Modifier.weight(1f))
            BonusSummaryPill("移速", "${(hud.moveSpeedMult * 100f).roundToInt()}%", EmeraldVital, Modifier.weight(1f))
        }

        if (groupedRelics.isEmpty()) {
            PixelRpgFrame(
                tier = RpgTier.SECTION,
                borderColor = Color(0xFF3F3860),
                backgroundColor = Color(0xC8141126),
                cutSize = 5.dp,
                showRivets = false,
                modifier = Modifier.fillMaxWidth().height(120.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "暂未获得增益 Buff，通关每层传送门即可三选一获取！",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            // 2-column grid of collected relics
            val rows = groupedRelics.chunked(2)
            rows.forEachIndexed { rowIdx, pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEachIndexed { colIdx, (relic, count) ->
                        val flatIdx = rowIdx * 2 + colIdx
                        PixelRpgFrame(
                            tier = RpgTier.SLOT,
                            borderColor = relic.accentColor.copy(alpha = 0.70f),
                            accentStripeColor = relic.accentColor,
                            backgroundColor = SpireSurfaceElevated,
                            cutSize = 4.dp,
                            showRivets = false,
                            modifier = Modifier.weight(1f).testTag("owned_buff_$flatIdx")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            color = relic.accentColor.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(3.dp)
                                        ) {
                                            Text(
                                                text = relic.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 8.5.sp,
                                                color = relic.accentColor,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                        Text(
                                            text = relic.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = relic.accentColor,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (count > 1) {
                                        Text(
                                            text = "×$count",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AmberGold,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                                Text(
                                    text = relic.desc,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.5.sp,
                                    color = TextPrimary.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveSkillSummaryCard(
    slotLabel: String,
    skill: SkillSpec,
    accent: Color,
    effectiveCd: Float,
    modifier: Modifier = Modifier
) {
    PixelRpgFrame(
        tier = RpgTier.SLOT,
        borderColor = accent.copy(alpha = 0.72f),
        accentStripeColor = accent,
        backgroundColor = Color(0xFF17132E),
        cutSize = 4.dp,
        showRivets = false,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$slotLabel · ${skill.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = String.format(Locale.US, "%.1fs", effectiveCd),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = TextSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = skill.desc,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = TextPrimary.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BonusSummaryPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xFF120F24),
        border = BorderStroke(1.dp, color.copy(alpha = 0.48f)),
        shape = CutCornerShape(3.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp, color = color, fontWeight = FontWeight.Black)
        }
    }
}
