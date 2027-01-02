package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
 * Redesigned 2-column landscape in-run backpack modal with:
 * - Enlarged Pet Companion card moved up above vital bars showing live passive & ability info
 * - Drag-and-drop weapon swapping across all non-signature slots (0 is locked signature)
 * - Scrollable weapon detail inspector with visible vertical scrollbar indicator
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

    // Drag-and-drop state across all non-signature weapon slots
    val slotBounds = remember { mutableStateMapOf<Int, Rect>() }
    var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var draggingFromIdx by remember { mutableStateOf<Int?>(null) }
    var dragPointerRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredDropIdx by remember { mutableStateOf<Int?>(null) }
    val latestWeapons by rememberUpdatedState(hud.weapons)
    val latestOnSwap by rememberUpdatedState(onSwapWeaponSlots)

    LaunchedEffect(hud.weapons.size) {
        if (hud.weapons.isNotEmpty() && selectedIdx !in hud.weapons.indices) {
            selectedIdx = hud.activeWeaponIndex.coerceIn(0, hud.weapons.lastIndex)
        }
    }

    fun updateDragHover(pointerRoot: Offset, fromIdx: Int) {
        dragPointerRoot = pointerRoot
        hoveredDropIdx = slotBounds.entries.firstOrNull { (idx, rect) ->
            idx != fromIdx && idx in 1 until latestWeapons.size &&
                !latestWeapons[idx].isSignature && rect.contains(pointerRoot)
        }?.key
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
            .onGloballyPositioned { rootOriginInWindow = it.positionInRoot() }
            .background(Color(0xD806040D))
            .consumeAllPointerEvents()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        PixelRpgFrame(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 860.dp)
                .fillMaxHeight(0.92f)
                .heightIn(max = 472.dp),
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
                // LEFT COLUMN (31%): Hero Tactical Dossier + Enlarged Companion Card above Vitals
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
                        .weight(0.31f)
                        .fillMaxHeight()
                )

                // RIGHT COLUMN (69%): Header Tabs + Loadout / Reserve / Scrollable Inspector OR Buffs
                Column(
                    modifier = Modifier
                        .weight(0.69f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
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
                                modifier = Modifier.height(40.dp).testTag("bag_tab_weapons")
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
                                modifier = Modifier.height(40.dp).testTag("bag_tab_buffs")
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
                                    Text("F${hud.floor}", style = MaterialTheme.typography.labelSmall, color = CyberCyan, fontWeight = FontWeight.Black)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Image(bitmap = coinIcon, contentDescription = "金币", filterQuality = FilterQuality.None, modifier = Modifier.size(12.dp))
                                        Text("${hud.gold}", style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.Bold)
                                    }
                                    Text("击杀${hud.kills}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(34.dp).testTag("close_bag_button")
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
                                .height(102.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val roleLabels = listOf("主武器", "副武器 1", "副武器 2")
                            for (slotIdx in 0 until 3) {
                                val wpn = hud.weapons.getOrNull(slotIdx)
                                val isEquipped = wpn != null && slotIdx == hud.activeWeaponIndex
                                val isSelected = wpn != null && slotIdx == safeSelectedIdx
                                val unlocked = slotIdx < hud.maxBagSlots
                                val canDrag = wpn != null && slotIdx != 0 && !wpn.isSignature
                                val dragMod = if (canDrag) {
                                    Modifier.pointerInput(slotIdx, wpn.uid) {
                                        detectDragGestures(
                                            onDragStart = { startOffset ->
                                                val origin = slotBounds[slotIdx]?.topLeft ?: Offset.Zero
                                                draggingFromIdx = slotIdx
                                                updateDragHover(origin + startOffset, slotIdx)
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                updateDragHover(dragPointerRoot + dragAmount, slotIdx)
                                            },
                                            onDragEnd = {
                                                val from = draggingFromIdx
                                                val to = hoveredDropIdx
                                                if (from != null && to != null && from != to) {
                                                    latestOnSwap(from, to)
                                                    selectedIdx = to
                                                }
                                                draggingFromIdx = null
                                                hoveredDropIdx = null
                                            },
                                            onDragCancel = {
                                                draggingFromIdx = null
                                                hoveredDropIdx = null
                                            }
                                        )
                                    }
                                } else Modifier

                                QuickLoadoutWeaponCard(
                                    roleLabel = roleLabels[slotIdx],
                                    slotIndex = slotIdx,
                                    weapon = wpn,
                                    isEquipped = isEquipped,
                                    isSelected = isSelected,
                                    isDropHovered = hoveredDropIdx == slotIdx,
                                    isDraggingSource = draggingFromIdx == slotIdx,
                                    unlocked = unlocked,
                                    onClick = {
                                        quickSwapHint = null
                                        if (wpn != null) {
                                            if (selectedIdx == slotIdx) onSelectWeapon(slotIdx)
                                            else selectedIdx = slotIdx
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .onGloballyPositioned { slotBounds[slotIdx] = it.boundsInRoot() }
                                        .then(dragMod)
                                )
                            }
                        }

                        // LOWER SPLIT: 2×5 Reserve Grid (56%) | Narrowed Scrollable Weapon Detail Inspector (44%)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            ReserveBackpackGridPane(
                                hud = hud,
                                selectedIdx = safeSelectedIdx,
                                hoveredDropIdx = hoveredDropIdx,
                                draggingFromIdx = draggingFromIdx,
                                hintText = quickSwapHint,
                                onRegisterBounds = { idx, rect -> slotBounds[idx] = rect },
                                onStartDrag = { idx, pos ->
                                    draggingFromIdx = idx
                                    updateDragHover(pos, idx)
                                },
                                onDragDelta = { idx, delta -> updateDragHover(dragPointerRoot + delta, idx) },
                                onEndDrag = {
                                    val from = draggingFromIdx
                                    val to = hoveredDropIdx
                                    if (from != null && to != null && from != to) {
                                        latestOnSwap(from, to)
                                        selectedIdx = to
                                    }
                                    draggingFromIdx = null
                                    hoveredDropIdx = null
                                },
                                onCancelDrag = {
                                    draggingFromIdx = null
                                    hoveredDropIdx = null
                                },
                                onSelectSlot = { slotIdx ->
                                    quickSwapHint = null
                                    selectedIdx = slotIdx
                                },
                                onTapLocked = {
                                    quickSwapHint = "营地升级「次元行囊」解锁永久格（最后2格仅限局内奇遇临时解锁）"
                                },
                                modifier = Modifier
                                    .weight(0.56f)
                                    .fillMaxHeight()
                            )

                            WeaponDetailInspectorPane(
                                weapon = selectedWeapon,
                                selectedIdx = safeSelectedIdx,
                                hud = hud,
                                onEquip = {
                                    if (safeSelectedIdx in hud.weapons.indices) {
                                        if (safeSelectedIdx >= 3) {
                                            val swapSlot = if (hud.weapons.getOrNull(2)?.isSignature == false) 2 else 1
                                            if (hud.weapons.size > swapSlot && !hud.weapons[swapSlot].isSignature) {
                                                onSwapWeaponSlots(safeSelectedIdx, swapSlot)
                                                onSelectWeapon(swapSlot)
                                                selectedIdx = swapSlot
                                            }
                                        } else {
                                            onSelectWeapon(safeSelectedIdx)
                                        }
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
                                    .weight(0.44f)
                                    .fillMaxHeight()
                            )
                        }
                    } else {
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

        // Floating dragged weapon ghost sprite
        val dragIdx = draggingFromIdx
        val dragWpn = dragIdx?.let { hud.weapons.getOrNull(it) }
        if (dragWpn != null) {
            val ghostBmp = remember(dragWpn.template.id) { PixelSpriteAtlas.weaponSprite(dragWpn.template) }
            val localX = (dragPointerRoot.x - rootOriginInWindow.x).roundToInt() - 32
            val localY = (dragPointerRoot.y - rootOriginInWindow.y).roundToInt() - 32
            Surface(
                color = dragWpn.rarity.color.copy(alpha = 0.28f),
                border = BorderStroke(1.8.dp, dragWpn.rarity.color),
                shape = CutCornerShape(6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(localX, localY) }
                    .size(56.dp)
                    .zIndex(20f)
            ) {
                Image(
                    bitmap = ghostBmp,
                    contentDescription = dragWpn.displayName,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize().padding(6.dp)
                )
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
    val petPassive = remember(hud.petSpec.id, hud.petLevel) {
        HeroCatalog.petPassiveSummary(hud.petSpec, hud.petLevel)
    }
    val petDmg = remember(hud.petSpec.id, hud.petLevel) {
        HeroCatalog.petScaledDamage(hud.petSpec, hud.petLevel)
    }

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
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(hud.hero.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Black)
                    Text(hud.hero.title, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = TextSecondary, maxLines = 1)
                }
                Surface(
                    color = skinAccent.copy(alpha = 0.18f),
                    border = BorderStroke(0.8.dp, skinAccent.copy(alpha = 0.75f)),
                    shape = CutCornerShape(3.dp)
                ) {
                    Text(
                        text = skinQualityLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.sp,
                        color = skinAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            // Full-body Hero Sprite Showcase (compact yet crisp to make room for enlarged Pet card)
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
                            center = Offset(size.width * 0.5f, size.height * 0.52f),
                            radius = size.minDimension * 0.60f
                        )
                    )
                    drawOval(
                        color = skinAccent.copy(alpha = 0.45f),
                        topLeft = Offset(size.width * 0.22f, size.height * 0.80f),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.11f),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
                Image(
                    bitmap = heroBmp,
                    contentDescription = hud.hero.name,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // MOVED UP & ENLARGED: Dedicated Companion Pet Card showing live attack, passive & ability function
            Surface(
                color = Color(0xEE110E22),
                border = BorderStroke(1.2.dp, hud.petSpec.accentColor.copy(alpha = 0.78f)),
                shape = CutCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CutCornerShape(4.dp))
                            .background(hud.petSpec.accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = petBmp,
                            contentDescription = hud.petSpec.name,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize().padding(2.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${hud.petSpec.name} · Lv.${hud.petLevel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.5.sp,
                                color = hud.petSpec.accentColor,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "攻击 $petDmg",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.5.sp,
                                color = AmberGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = petPassive,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 8.5.sp,
                            color = CyberCyan,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = hud.petSpec.desc,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 8.sp,
                            lineHeight = 10.sp,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hud.petLevel >= 5) {
                            Text(
                                text = when {
                                    hud.petLevel >= 15 -> "★ Lv.15 金色进化光环"
                                    hud.petLevel >= 10 -> "★ Lv.10 奥义协同已解锁"
                                    else -> "★ Lv.5 强化形态已解锁"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.sp,
                                color = AmberGold,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 3 Shared Pixel Vital Bars
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                PixelVitalBar(heartIcon, "血量", hud.hp, hud.maxHp, CrimsonMoon, valueWidth = 46.dp)
                PixelVitalBar(shieldIcon, "护盾", hud.shield, hud.maxShield, AmberGold, valueWidth = 46.dp)
                PixelVitalBar(energyIcon, "蓝量", hud.energy, hud.maxEnergy, CyberCyan, valueWidth = 46.dp)
            }

            // Compact Live Combat Telemetry Chips (3×2 full names)
            Surface(
                color = Color(0xFF0E0B1C),
                border = BorderStroke(1.dp, Color(0xFF393259)),
                shape = CutCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DossierStatChip("攻击力", "${(hud.atkMultiplier * 100f).roundToInt()}%", AmberGold)
                        DossierStatChip("暴击率", "${(hud.critRate * 100f).roundToInt()}%", CrimsonMoon)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DossierStatChip("暴击伤害", "${(hud.critDamageMult * 100f).roundToInt()}%", Color(0xFFFF8C42))
                        DossierStatChip("攻击速度", "${(hud.fireRateMult * 100f).roundToInt()}%", CyberCyan)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DossierStatChip("移动速度", "${(hud.moveSpeedMult * 100f).roundToInt()}%", EmeraldVital)
                        DossierStatChip("冷却缩减", "${(hud.skillCdrReduction * 100f).roundToInt()}%", ArcaneViolet)
                    }
                    if (hud.critOverflowPct > 0.1f) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DossierStatChip("超暴击溢出", "+${hud.critOverflowPct.roundToInt()}%", Color(0xFFFF4D6D))
                            DossierStatChip("溢出暴伤加成", "+${hud.critOverflowCritDmgBonus.roundToInt()}%", AmberGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DossierStatChip(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 8.5.sp, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp, color = color, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun QuickLoadoutWeaponCard(
    roleLabel: String,
    slotIndex: Int,
    weapon: WeaponInstance?,
    isEquipped: Boolean,
    isSelected: Boolean,
    isDropHovered: Boolean,
    isDraggingSource: Boolean,
    unlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lockIcon = remember { PixelSpriteAtlas.hudIcon("lock") }
    val rarity = weapon?.rarity
    val isSupreme = rarity == com.example.game.catalog.WeaponRarity.SUPREME
    val borderColor = when {
        isDropHovered -> CyberCyan
        weapon != null && isSupreme -> Color(0xFFFFE066)
        weapon != null && isSelected -> weapon.rarity.color
        weapon != null && isEquipped -> weapon.rarity.color
        weapon != null -> weapon.rarity.color.copy(alpha = 0.85f)
        unlocked -> Color(0xFF423B66)
        else -> Color(0xFF2D2842)
    }
    val bgColor = when {
        isDropHovered -> CyberCyan.copy(alpha = 0.28f)
        isDraggingSource -> Color(0x66120F22)
        weapon != null && isSelected -> weapon.rarity.color.copy(alpha = 0.34f)
        weapon != null -> weapon.rarity.color.copy(alpha = 0.22f)
        unlocked -> Color(0xFF120F22)
        else -> Color(0xAA0C0A16)
    }
    val rarityPip = when (rarity) {
        com.example.game.catalog.WeaponRarity.COMMON -> "普"
        com.example.game.catalog.WeaponRarity.RARE -> "良"
        com.example.game.catalog.WeaponRarity.EPIC -> "史"
        com.example.game.catalog.WeaponRarity.LEGENDARY -> "传"
        com.example.game.catalog.WeaponRarity.MYTHIC -> "神"
        com.example.game.catalog.WeaponRarity.SUPREME -> "太初"
        null -> ""
    }

    PixelRpgFrame(
        onClick = if (weapon != null) onClick else null,
        tier = RpgTier.SLOT,
        borderColor = borderColor,
        accentStripeColor = weapon?.rarity?.color,
        backgroundColor = bgColor,
        cutSize = 5.dp,
        showRivets = weapon != null && (isEquipped || weapon.rarity.ordinal >= 2),
        modifier = if (weapon != null) modifier.testTag("bag_weapon_$slotIndex") else modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (weapon != null) {
                val cardBrush = if (isSupreme) {
                    Brush.linearGradient(
                        listOf(
                            Color(0x66FFE066),
                            Color(0x44C084FC),
                            Color(0x5500F0FF)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            weapon.rarity.color.copy(alpha = if (isSelected) 0.42f else 0.28f),
                            weapon.rarity.color.copy(alpha = if (isSelected) 0.20f else 0.12f),
                            Color(0xCC120E24)
                        )
                    )
                }
                Box(modifier = Modifier.fillMaxSize().background(cardBrush))
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                weapon.rarity.color.copy(alpha = if (isSelected) 0.46f else 0.30f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.42f),
                            radius = size.minDimension * 0.62f
                        )
                    )
                }
            }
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
                                    alpha = if (isDraggingSource) 0.3f else 1f,
                                    modifier = Modifier.fillMaxSize().padding(2.dp)
                                )
                                // Crisp top-left rarity badge pip
                                Surface(
                                    color = if (isSupreme) Color(0xEE3A2204) else Color(0xE60B0816),
                                    border = BorderStroke(1.dp, weapon.rarity.color),
                                    shape = RoundedCornerShape(3.dp),
                                    modifier = Modifier.align(Alignment.TopStart)
                                ) {
                                    Text(
                                        text = rarityPip,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 7.5.sp,
                                        color = weapon.rarity.color,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                    )
                                }
                                if (weapon.isSignature) {
                                    Surface(
                                        color = Color(0xE01A1205),
                                        border = BorderStroke(0.8.dp, AmberGold.copy(alpha = 0.85f)),
                                        shape = RoundedCornerShape(3.dp),
                                        modifier = Modifier.align(Alignment.TopEnd).testTag("signature_lock_badge_$slotIndex")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Image(bitmap = lockIcon, contentDescription = "专属绑定", filterQuality = FilterQuality.None, modifier = Modifier.size(9.dp))
                                            Text("专属", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = AmberGold, fontWeight = FontWeight.Black)
                                        }
                                    }
                                } else if (isEquipped) {
                                    Surface(
                                        color = EmeraldVital.copy(alpha = 0.28f),
                                        border = BorderStroke(0.8.dp, EmeraldVital),
                                        shape = RoundedCornerShape(3.dp),
                                        modifier = Modifier.align(Alignment.TopEnd)
                                    ) {
                                        Text("出战", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = EmeraldVital, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
                                    }
                                }
                            }
                            Text(
                                text = "[${weapon.rarityDisplayLabel}] ${weapon.displayName}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = weapon.rarity.color,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (!unlocked) {
                                Icon(Icons.Default.Lock, contentDescription = "未解锁", tint = TextSecondary.copy(alpha = 0.55f), modifier = Modifier.size(16.dp))
                            }
                            Text(if (unlocked) "空槽位" else "未解锁", style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp, color = TextSecondary.copy(alpha = 0.6f))
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            when {
                                isEquipped -> (weapon?.rarity?.color ?: AmberGold).copy(alpha = 0.45f)
                                weapon != null -> weapon.rarity.color.copy(alpha = 0.26f)
                                else -> Color(0xFF171329)
                            }
                        )
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isEquipped) "$roleLabel · 使用中" else roleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.5.sp,
                        color = if (weapon != null) Color.White else TextSecondary,
                        fontWeight = if (isEquipped) FontWeight.Black else FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ReserveBackpackGridPane(
    hud: HudSnapshot,
    selectedIdx: Int,
    hoveredDropIdx: Int?,
    draggingFromIdx: Int?,
    hintText: String?,
    onRegisterBounds: (Int, Rect) -> Unit,
    onStartDrag: (Int, Offset) -> Unit,
    onDragDelta: (Int, Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit,
    onSelectSlot: (Int) -> Unit,
    onTapLocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reserveCap = (hud.maxBagSlots - 3).coerceAtLeast(0)
    val reserveUsed = (hud.weapons.size - 3).coerceAtLeast(0)
    val localBounds = remember { mutableStateMapOf<Int, Rect>() }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (rowIdx in 0 until 2) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (colIdx in 0 until 5) {
                        val cellNum = rowIdx * 5 + colIdx
                        val weaponIdx = 3 + cellNum
                        val unlocked = weaponIdx < hud.maxBagSlots
                        val isActiveTemp = unlocked && weaponIdx >= hud.permanentBagSlots
                        val isEventOnlyLocked = !unlocked && weaponIdx >= 11
                        val wpn = hud.weapons.getOrNull(weaponIdx)
                        val isSelected = wpn != null && weaponIdx == selectedIdx
                        val isEquipped = wpn != null && weaponIdx == hud.activeWeaponIndex
                        val canDrag = wpn != null && !wpn.isSignature
                        val dragMod = if (canDrag) {
                            Modifier.pointerInput(weaponIdx, wpn.uid) {
                                detectDragGestures(
                                    onDragStart = { startOffset ->
                                        val origin = localBounds[weaponIdx]?.topLeft ?: Offset.Zero
                                        onStartDrag(weaponIdx, origin + startOffset)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onDragDelta(weaponIdx, dragAmount)
                                    },
                                    onDragEnd = onEndDrag,
                                    onDragCancel = onCancelDrag
                                )
                            }
                        } else Modifier

                        ReserveGridCell(
                            weaponIdx = weaponIdx,
                            weapon = wpn,
                            unlocked = unlocked,
                            isActiveTemp = isActiveTemp,
                            isEventOnlyLocked = isEventOnlyLocked,
                            isSelected = isSelected,
                            isEquipped = isEquipped,
                            isDropHovered = hoveredDropIdx == weaponIdx,
                            isDraggingSource = draggingFromIdx == weaponIdx,
                            onClick = {
                                if (wpn != null) onSelectSlot(weaponIdx)
                                else if (!unlocked) onTapLocked()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .onGloballyPositioned { coords ->
                                    val rect = coords.boundsInRoot()
                                    localBounds[weaponIdx] = rect
                                    onRegisterBounds(weaponIdx, rect)
                                }
                                .then(dragMod)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val capText = if (hud.tempBagSlots > 0) {
                "容量 ${hud.weapons.size}/${hud.permanentBagSlots}+${hud.tempBagSlots}"
            } else {
                "容量 ${hud.weapons.size}/${hud.maxBagSlots}"
            }
            Text(
                text = capText,
                style = MaterialTheme.typography.labelSmall,
                color = if (hud.weapons.size >= hud.maxBagSlots) AmberGold else CyberCyan,
                fontWeight = FontWeight.Bold
            )
            Text("备战格 $reserveUsed/$reserveCap (2×5)", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = TextSecondary)
        }
        Text(
            text = hintText ?: "拖动任意非专属武器可交换槽位",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 8.5.sp,
            color = if (hintText != null) AmberGold else TextSecondary.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ReserveGridCell(
    weaponIdx: Int,
    weapon: WeaponInstance?,
    unlocked: Boolean,
    isActiveTemp: Boolean = false,
    isEventOnlyLocked: Boolean = false,
    isSelected: Boolean,
    isEquipped: Boolean,
    isDropHovered: Boolean,
    isDraggingSource: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSupreme = weapon?.rarity == com.example.game.catalog.WeaponRarity.SUPREME
    val borderColor = when {
        isDropHovered -> CyberCyan
        weapon != null && isSupreme -> Color(0xFFFFE066)
        weapon != null && isSelected -> weapon.rarity.color
        weapon != null -> weapon.rarity.color.copy(alpha = 0.85f)
        isActiveTemp -> Color(0xFFC084FC)
        isEventOnlyLocked -> Color(0x66C084FC)
        unlocked -> Color(0xFF3E385D)
        else -> Color(0xFF28233A)
    }
    val rarityPip = when (weapon?.rarity) {
        com.example.game.catalog.WeaponRarity.COMMON -> "普"
        com.example.game.catalog.WeaponRarity.RARE -> "良"
        com.example.game.catalog.WeaponRarity.EPIC -> "史"
        com.example.game.catalog.WeaponRarity.LEGENDARY -> "传"
        com.example.game.catalog.WeaponRarity.MYTHIC -> "神"
        com.example.game.catalog.WeaponRarity.SUPREME -> "太初"
        null -> ""
    }
    PixelRpgFrame(
        onClick = if (weapon != null || !unlocked) onClick else null,
        tier = RpgTier.SLOT,
        borderColor = borderColor,
        accentStripeColor = weapon?.rarity?.color,
        backgroundColor = when {
            isDropHovered -> CyberCyan.copy(alpha = 0.28f)
            isDraggingSource -> Color(0x55120F22)
            weapon != null && isSelected -> weapon.rarity.color.copy(alpha = 0.34f)
            weapon != null -> weapon.rarity.color.copy(alpha = 0.22f)
            unlocked -> Color(0xFF120F22)
            else -> Color(0x990B0914)
        },
        cutSize = 4.dp,
        showRivets = weapon != null && weapon.rarity.ordinal >= 2,
        modifier = if (weapon != null) modifier.testTag("bag_weapon_$weaponIdx") else modifier
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (weapon != null) {
                val cellBrush = if (isSupreme) {
                    Brush.linearGradient(listOf(Color(0x66FFE066), Color(0x44C084FC), Color(0x5500F0FF)))
                } else {
                    Brush.verticalGradient(
                        listOf(
                            weapon.rarity.color.copy(alpha = if (isSelected) 0.44f else 0.30f),
                            weapon.rarity.color.copy(alpha = if (isSelected) 0.22f else 0.14f),
                            Color(0xCC110D22)
                        )
                    )
                }
                Box(modifier = Modifier.fillMaxSize().background(cellBrush))
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(weapon.rarity.color.copy(alpha = 0.38f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            radius = size.minDimension * 0.60f
                        )
                    )
                }
            }
            when {
                weapon != null -> {
                    val bmp = remember(weapon.template.id) { PixelSpriteAtlas.weaponSprite(weapon.template) }
                    Image(
                        bitmap = bmp,
                        contentDescription = weapon.displayName,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        alpha = if (isDraggingSource) 0.28f else 1f,
                        modifier = Modifier.fillMaxSize().padding(6.dp)
                    )
                    Surface(
                        color = if (isSupreme) Color(0xEE3A2204) else Color(0xE60B0816),
                        border = BorderStroke(0.9.dp, weapon.rarity.color),
                        shape = RoundedCornerShape(2.dp),
                        modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
                    ) {
                        Text(
                            text = rarityPip,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 6.5.sp,
                            lineHeight = 7.5.sp,
                            color = weapon.rarity.color,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                        )
                    }
                    if (isActiveTemp) {
                        Surface(
                            color = Color(0xDC2A1245),
                            border = BorderStroke(0.8.dp, Color(0xFFC084FC)),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
                        ) {
                            Text(
                                text = "临时",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 6.sp,
                                lineHeight = 7.sp,
                                color = Color(0xFFE9D5FF),
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                            )
                        }
                    }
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
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = if (isEventOnlyLocked) "局内临时格" else "未解锁备战格",
                            tint = if (isEventOnlyLocked) Color(0x99C084FC) else TextSecondary.copy(alpha = 0.42f),
                            modifier = Modifier.size(13.dp)
                        )
                        if (isEventOnlyLocked) {
                            Text("临时", fontSize = 6.5.sp, color = Color(0xFFC084FC))
                        }
                    }
                }
                isActiveTemp -> {
                    Text("临时", fontSize = 7.sp, color = Color(0xFFC084FC))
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
        val detailScroll = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Scrollable stat body with crisp right-edge vertical scrollbar indicator
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(detailScroll),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CutCornerShape(4.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        weapon.rarity.color.copy(alpha = 0.34f),
                                        weapon.rarity.color.copy(alpha = 0.12f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "[${weapon.rarityDisplayLabel}] ${weapon.displayName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = weapon.rarity.color,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isActiveTemp) {
                        Surface(
                            color = Color(0xDC2A1245),
                            border = BorderStroke(0.8.dp, Color(0xFFC084FC)),
                            shape = RoundedCornerShape(2.dp),
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
                        ) {
                            Text(
                                text = "临时",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 6.sp,
                                lineHeight = 7.sp,
                                color = Color(0xFFE9D5FF),
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                            )
                        }
                    }
                    if (isEquipped) {
                            Surface(
                                color = EmeraldVital.copy(alpha = 0.22f),
                                border = BorderStroke(0.8.dp, EmeraldVital),
                                shape = CutCornerShape(3.dp)
                            ) {
                                Text("装备中", style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = EmeraldVital, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                            }
                        }
                    }

                    Text(
                        text = "品质: ${weapon.rarityDisplayLabel}  |  强化: +${weapon.upgradeLevel}  |  类型: ${weapon.template.type.label}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = TextSecondary
                    )

                    Surface(
                        color = Color(0xFF0C0A18),
                        border = BorderStroke(1.dp, Color(0xFF332D52)),
                        shape = CutCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                InspectorStatPair("单发攻击", "${weapon.effectiveDamage}", AmberGold, Modifier.weight(1f))
                                InspectorStatPair("预估每秒伤害", "$estDps", CrimsonMoon, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                InspectorStatPair("攻击频率", String.format(Locale.US, "%.2f/s", 1f / weapon.effectiveFireInterval.coerceAtLeast(0.05f)), CyberCyan, Modifier.weight(1f))
                                InspectorStatPair("单发弹体", "${weapon.effectiveProjectileCount}", EmeraldVital, Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                InspectorStatPair("蓝量消耗", "${weapon.effectiveEnergyCost}", Color(0xFF7DD3FC), Modifier.weight(1f))
                                InspectorStatPair("有效射程", "${weapon.template.range.roundToInt()}", TextPrimary, Modifier.weight(1f))
                            }
                        }
                    }

                    Text(
                        text = "${weapon.template.trajectory.label} · ${weapon.template.trajectory.shortHint}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = CyberCyan.copy(alpha = 0.92f)
                    )
                    if (weapon.template.supremePassiveDesc.isNotBlank()) {
                        Surface(
                            color = Color(0x33FFE066),
                            border = BorderStroke(1.2.dp, Color(0xFFFFE066)),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✦ 太初权能：${weapon.template.supremePassiveDesc}",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                lineHeight = 12.5.sp,
                                color = Color(0xFFFFE066),
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (weapon.template.signatureTraitDesc.isNotBlank()) {
                        Surface(
                            color = AmberGold.copy(alpha = 0.14f),
                            border = BorderStroke(0.9.dp, AmberGold.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = weapon.template.signatureTraitDesc,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                lineHeight = 12.5.sp,
                                color = AmberGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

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
                                        fontSize = 9.sp,
                                        color = TextPrimary.copy(alpha = 0.92f)
                                    )
                                }
                            }
                        }
                    }

                    if (weapon.isSignature) {
                        val awakeLabel = weapon.awakeningLabel
                        Text(
                            text = if (awakeLabel != null) {
                                "✦ 专属已觉醒【$awakeLabel】：不可拖动换位、丢弃或作为锻造祭品"
                            } else {
                                "✦ 专属绑定武器：不可拖动换位、丢弃或作为锻造祭品"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 8.5.sp,
                            color = AmberGold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }

                // Visible Scrollbar Track when content overflows
                if (detailScroll.maxValue > 0) {
                    Canvas(modifier = Modifier.width(3.5.dp).fillMaxHeight().padding(vertical = 2.dp)) {
                        drawRect(color = Color(0x33FFFFFF), size = size)
                        val total = (detailScroll.maxValue + size.height).coerceAtLeast(1f)
                        val thumbH = (size.height * (size.height / total)).coerceIn(22f, size.height)
                        val ratio = detailScroll.value.toFloat() / detailScroll.maxValue.coerceAtLeast(1).toFloat()
                        drawRect(
                            color = weapon.rarity.color.copy(alpha = 0.85f),
                            topLeft = Offset(0f, (size.height - thumbH) * ratio),
                            size = androidx.compose.ui.geometry.Size(size.width, thumbH)
                        )
                    }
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

                if (selectedIdx >= 3 && !weapon.isSignature) {
                    val targetSlot = if (hud.weapons.getOrNull(1)?.isSignature == false) 1 else 2
                    val targetAllowed = hud.weapons.size > targetSlot && !hud.weapons[targetSlot].isSignature
                    if (targetAllowed) {
                        OutlinedButton(
                            onClick = { onSwapToQuickSlot(targetSlot) },
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.85f)),
                            shape = CutCornerShape(4.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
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
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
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
    Row(modifier = modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = color, fontWeight = FontWeight.Black)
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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActiveSkillSummaryCard("技能", hud.equippedSkill1, CyberCyan, hud.skillCooldownTotal, Modifier.weight(1f))
            ActiveSkillSummaryCard("奥义", hud.equippedSkill2, AmberGold, hud.skill2CooldownTotal, Modifier.weight(1f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BonusSummaryPill("攻击力", "${(hud.atkMultiplier * 100f).roundToInt()}%", AmberGold, Modifier.weight(1f))
                BonusSummaryPill("暴击率", "${(hud.critRate * 100f).roundToInt()}%", CrimsonMoon, Modifier.weight(1f))
                BonusSummaryPill("暴击伤害", "${(hud.critDamageMult * 100f).roundToInt()}%", Color(0xFFFF8C42), Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BonusSummaryPill("技能冷却缩减", "${(hud.skillCdrReduction * 100f).roundToInt()}%", ArcaneViolet, Modifier.weight(1f))
                BonusSummaryPill("移动速度", "${(hud.moveSpeedMult * 100f).roundToInt()}%", EmeraldVital, Modifier.weight(1f))
            }
        }

        if (hud.activeResonances.isNotEmpty() || hud.activeSetSummaries.isNotEmpty()) {
            PixelRpgFrame(
                tier = RpgTier.SLOT,
                borderColor = AmberGold.copy(alpha = 0.72f),
                accentStripeColor = AmberGold,
                backgroundColor = Color(0xEC18122E),
                cutSize = 4.dp,
                showRivets = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("共鸣与套装激活", style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.Black)
                    hud.activeResonances.forEach { res ->
                        Text(
                            text = "★ ${res.title} (${res.count}件${res.category})：${res.desc}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = Color(res.accentHex)
                        )
                    }
                    if (hud.activeSetSummaries.isNotEmpty()) {
                        Text(
                            text = "装备套装：${hud.activeSetSummaries.joinToString(" · ")}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = CyberCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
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
                    Text("暂未获得增益 Buff，通关每层传送门即可三选一获取！", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        } else {
            groupedRelics.chunked(2).forEachIndexed { rowIdx, pair ->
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
                            Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Surface(color = relic.accentColor.copy(alpha = 0.22f), shape = RoundedCornerShape(3.dp)) {
                                            Text(relic.category, style = MaterialTheme.typography.labelSmall, fontSize = 8.5.sp, color = relic.accentColor, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                        }
                                        Text(relic.name, style = MaterialTheme.typography.labelMedium, color = relic.accentColor, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (count > 1) {
                                        Text("×$count", style = MaterialTheme.typography.labelSmall, color = AmberGold, fontWeight = FontWeight.Black)
                                    }
                                }
                                Text(relic.desc, style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp, color = TextPrimary.copy(alpha = 0.9f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ActiveSkillSummaryCard(slotLabel: String, skill: SkillSpec, accent: Color, effectiveCd: Float, modifier: Modifier = Modifier) {
    PixelRpgFrame(
        tier = RpgTier.SLOT,
        borderColor = accent.copy(alpha = 0.72f),
        accentStripeColor = accent,
        backgroundColor = Color(0xFF17132E),
        cutSize = 4.dp,
        showRivets = false,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("$slotLabel · ${skill.name}", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(String.format(Locale.US, "%.1fs", effectiveCd), style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = TextSecondary, fontWeight = FontWeight.Bold)
            }
            Text(skill.desc, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = TextPrimary.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BonusSummaryPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(color = Color(0xFF120F24), border = BorderStroke(1.dp, color.copy(alpha = 0.48f)), shape = CutCornerShape(3.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, fontSize = 8.sp, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp, color = color, fontWeight = FontWeight.Black)
        }
    }
}
