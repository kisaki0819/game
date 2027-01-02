package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EquipmentStorageState
import com.example.data.UserProfile
import com.example.game.catalog.EquipAffixRoll
import com.example.game.catalog.EquipRarity
import com.example.game.catalog.EquipSetKind
import com.example.game.catalog.EquipSlot
import com.example.game.catalog.EquipmentCatalog
import com.example.game.catalog.EquipmentItem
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

/**
 * Out-of-run rare equipment & affix-farming panel:
 * 4 gear slots (Helmet / Armor / Ring / Core), affix rerolling with 1-line lock,
 * +0..+10 enhancement, dismantling, Mystery Gear Box, and rotating Black Market shop.
 */
@Composable
fun EquipmentPanel(
    profile: UserProfile,
    equipmentState: EquipmentStorageState,
    viewModel: MainViewModel
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = 装备仓库/词条洗炼, 1 = 秘境黑市
    var selectedUid by remember { mutableStateOf<String?>(null) }
    var slotFilter by remember { mutableStateOf<EquipSlot?>(null) }
    var sortByRarity by remember { mutableStateOf(false) }
    var pendingDismantleItem by remember { mutableStateOf<EquipmentItem?>(null) }
    var showBulkConfirm by remember { mutableStateOf(false) }
    val filteredStash = remember(equipmentState.stash, slotFilter, sortByRarity) {
        val base = if (slotFilter == null) equipmentState.stash else equipmentState.stash.filter { it.slot == slotFilter }
        if (sortByRarity) {
            base.sortedWith(compareByDescending<EquipmentItem> { it.rarity.ordinal }.thenByDescending { it.powerScore() })
        } else {
            base.sortedByDescending { it.powerScore() }
        }
    }
    val selectedItem = filteredStash.firstOrNull { it.uid == selectedUid }
        ?: equipmentState.stash.firstOrNull { it.uid == selectedUid }
        ?: filteredStash.firstOrNull()
        ?: equipmentState.stash.firstOrNull()
    val totals = remember(equipmentState.equippedBySlot, equipmentState.stash) {
        EquipmentCatalog.aggregateTotals(equipmentState.equippedItems())
    }
    val bulkRareCandidates = remember(equipmentState.stash, equipmentState.equippedBySlot, equipmentState.lockedUids) {
        val equippedUids = equipmentState.equippedBySlot.values.toSet()
        equipmentState.stash.filter {
            it.rarity == EquipRarity.RARE && it.uid !in equippedUids && it.uid !in equipmentState.lockedUids
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Header row: Sub-tabs + total equipment stat summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RpgGameButton(
                    onClick = { subTab = 0 },
                    containerColor = if (subTab == 0) AmberGold else RpgTier.SLOT.bg,
                    contentColor = if (subTab == 0) SpireVoid else TextPrimary,
                    modifier = Modifier.height(48.dp).testTag("equip_subtab_stash")
                ) {
                    Icon(Icons.Default.Shield, contentDescription = "装备仓库", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("装备仓库 (${equipmentState.stash.size}/${EquipmentCatalog.MAX_STASH_SIZE})", fontWeight = FontWeight.Bold)
                }
                RpgGameButton(
                    onClick = { subTab = 1 },
                    containerColor = if (subTab == 1) ArcaneViolet else RpgTier.SLOT.bg,
                    contentColor = if (subTab == 1) Color.White else TextPrimary,
                    modifier = Modifier.height(48.dp).testTag("equip_subtab_shop")
                ) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = "秘境黑市", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("秘境黑市", fontWeight = FontWeight.Bold)
                }
            }

            val statParts = buildList {
                if (totals.atkPct > 0f) add("攻击 +${String.format(java.util.Locale.US, "%.1f", totals.atkPct)}%")
                if (totals.bonusHp > 0) add("血量 +${totals.bonusHp}")
                if (totals.bonusShield > 0) add("护盾 +${totals.bonusShield}")
                if (totals.critRatePct > 0f) add("暴击率 +${String.format(java.util.Locale.US, "%.1f", totals.critRatePct)}%")
                if (totals.critDmgPct > 0f) add("暴击伤害 +${String.format(java.util.Locale.US, "%.1f", totals.critDmgPct)}%")
                if (totals.fireRatePct > 0f) add("攻速 +${String.format(java.util.Locale.US, "%.1f", totals.fireRatePct)}%")
                if (totals.moveSpeedPct > 0f) add("移速 +${String.format(java.util.Locale.US, "%.1f", totals.moveSpeedPct)}%")
                if (totals.skillCdrPct > 0f) add("技能冷却 -${String.format(java.util.Locale.US, "%.1f", totals.skillCdrPct)}%")
                if (totals.energyRegenPct > 0f) add("回蓝 +${String.format(java.util.Locale.US, "%.1f", totals.energyRegenPct)}%")
                if (totals.vampOnKill > 0) add("击杀回血 +${totals.vampOnKill}")
                if (totals.shardBonusPct > 0f) add("魂晶 +${String.format(java.util.Locale.US, "%.1f", totals.shardBonusPct)}%")
                if (totals.luckPct > 0f) add("幸运 +${String.format(java.util.Locale.US, "%.1f", totals.luckPct)}%")
                if (totals.damageReductionPct > 0f) add("减伤 +${String.format(java.util.Locale.US, "%.1f", totals.damageReductionPct)}%")
                if (totals.skillDmgPct > 0f) add("技能伤 +${String.format(java.util.Locale.US, "%.1f", totals.skillDmgPct)}%")
                if (totals.bossDmgPct > 0f) add("首领伤 +${String.format(java.util.Locale.US, "%.1f", totals.bossDmgPct)}%")
                if (totals.dashCdrPct > 0f) add("闪避冷却 -${String.format(java.util.Locale.US, "%.1f", totals.dashCdrPct)}%")
                if (totals.goldGainPct > 0f) add("金币 +${String.format(java.util.Locale.US, "%.1f", totals.goldGainPct)}%")
                if (totals.bonusEnergy > 0) add("蓝量 +${totals.bonusEnergy}")
                if (totals.shieldRegenPct > 0f) add("回盾 +${String.format(java.util.Locale.US, "%.1f", totals.shieldRegenPct)}%")
                if (totals.elementalDmgPct > 0f) add("元素伤 +${String.format(java.util.Locale.US, "%.1f", totals.elementalDmgPct)}%")
            }
            val setParts = totals.activeSets.map { s ->
                "${s.setKind.label}${if (s.has4pc) "4件" else "2件"}"
            }
            val headerSummary = buildList {
                if (statParts.isNotEmpty()) add("装备加成 ${statParts.joinToString(" · ")}")
                if (setParts.isNotEmpty()) add("套装 ${setParts.joinToString("、")}")
            }
            Surface(
                color = SpireVoid.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f, fill = false).padding(start = 10.dp)
            ) {
                Text(
                    text = if (headerSummary.isEmpty()) "暂未穿戴装备" else headerSummary.joinToString("  |  "),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = CyberCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        if (subTab == 0) {
            // Image 3 Layout: Col 1 (4 vertical equipped slots) | Col 2 (2-column stash grid) | Col 3 (Inspector + 2x2 big buttons)
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                // Col 1: 4 Vertical Equipped Slots
                Column(
                    modifier = Modifier.width(136.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    EquipSlot.entries.forEach { slot ->
                        val eq = equipmentState.equippedForSlot(slot)
                        val isSelected = eq != null && eq.uid == selectedItem?.uid
                        val iconRarity = eq?.rarity ?: EquipRarity.RARE
                        val slotBmp = remember(slot, iconRarity) { PixelSpriteAtlas.equipSlotIcon(slot, iconRarity) }
                        PixelRpgFrame(
                            onClick = { if (eq != null) selectedUid = eq.uid },
                            tier = RpgTier.SLOT,
                            backgroundColor = if (isSelected) ArcaneViolet.copy(alpha = 0.28f) else RpgTier.CANVAS.bg,
                            borderColor = eq?.rarity?.color ?: SpireBorder,
                            accentStripeColor = eq?.rarity?.color,
                            cutSize = 4.dp,
                            showRivets = false,
                            modifier = Modifier.fillMaxWidth().weight(1f).testTag("equip_slot_${slot.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background((eq?.rarity?.color ?: Color(0xFF475569)).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = slotBmp,
                                        contentDescription = slot.label,
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.None,
                                        alpha = if (eq != null) 1f else 0.35f,
                                        modifier = Modifier.fillMaxSize().padding(2.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                                    Text(
                                        text = slot.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = eq?.rarity?.color ?: TextSecondary,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = eq?.displayName ?: "空槽",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp,
                                        color = if (eq != null) TextPrimary else TextSecondary.copy(alpha = 0.6f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (eq != null) {
                                        Text(
                                            text = eq.primaryDisplayText(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.5.sp,
                                            color = CyberCyan,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Col 2: Filter/Sort Bar + 2-Column Equipment Stash Grid
                Column(modifier = Modifier.weight(1.06f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val filterItems: List<Pair<EquipSlot?, String>> = listOf(null to "全部") + EquipSlot.entries.map { it to it.label }
                            filterItems.forEach { (slot, label) ->
                                val active = slotFilter == slot
                                Surface(
                                    onClick = { slotFilter = slot },
                                    color = if (active) CyberCyan.copy(alpha = 0.25f) else SpireVoid.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, if (active) CyberCyan else SpireBorder),
                                    shape = RoundedCornerShape(5.dp),
                                    modifier = Modifier.weight(1f).height(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Text(
                                            text = label,
                                            fontSize = 10.sp,
                                            color = if (active) CyberCyan else TextSecondary,
                                            fontWeight = if (active) FontWeight.Black else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { sortByRarity = !sortByRarity },
                                color = AmberGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier.weight(1f).height(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = if (sortByRarity) "排序：按品质" else "排序：按评分",
                                        fontSize = 9.5.sp,
                                        color = AmberGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                onClick = { if (bulkRareCandidates.isNotEmpty()) showBulkConfirm = true },
                                color = if (bulkRareCandidates.isNotEmpty()) CrimsonMoon.copy(alpha = 0.20f) else SpireVoid.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, if (bulkRareCandidates.isNotEmpty()) CrimsonMoon else SpireBorder),
                                shape = RoundedCornerShape(5.dp),
                                modifier = Modifier.weight(1.15f).height(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = "一键分解精良 (${bulkRareCandidates.size}件)",
                                        fontSize = 9.5.sp,
                                        color = if (bulkRareCandidates.isNotEmpty()) CrimsonMoon else TextSecondary.copy(alpha = 0.55f),
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (filteredStash.isEmpty()) {
                        Surface(
                            color = SpireVoid.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, SpireBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(16.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    if (equipmentState.stash.isEmpty()) "装备仓库空空如也" else "当前筛选无装备",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AmberGold,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "战斗中击败敌人可掉落装备，也可在秘境黑市获取。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Spacer(Modifier.height(10.dp))
                                RpgGameButton(
                                    onClick = { subTab = 1 },
                                    containerColor = ArcaneViolet,
                                    contentColor = Color.White,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("前往秘境黑市 →", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            gridItems(filteredStash, key = { it.uid }) { item ->
                                val isEquipped = equipmentState.equippedBySlot[item.slot] == item.uid
                                val isItemLocked = item.uid in equipmentState.lockedUids
                                val isSelected = item.uid == selectedItem?.uid
                                val itemBmp = remember(item.slot, item.rarity) { PixelSpriteAtlas.equipSlotIcon(item.slot, item.rarity) }
                                PixelRpgFrame(
                                    tier = RpgTier.SLOT,
                                    backgroundColor = if (isSelected) item.rarity.color.copy(alpha = 0.22f) else RpgTier.SLOT.bg,
                                    borderColor = if (isSelected) item.rarity.color else item.rarity.color.copy(alpha = 0.55f),
                                    accentStripeColor = item.rarity.color,
                                    cutSize = 4.dp,
                                    showRivets = false,
                                    onClick = { selectedUid = item.uid },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("stash_item_${item.uid}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .background(item.rarity.color.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Image(
                                                    bitmap = itemBmp,
                                                    contentDescription = item.slot.label,
                                                    contentScale = ContentScale.Fit,
                                                    filterQuality = FilterQuality.None,
                                                    modifier = Modifier.fillMaxSize().padding(3.dp)
                                                )
                                                if (isItemLocked) {
                                                    Icon(
                                                        Icons.Default.Lock,
                                                        contentDescription = "已锁定",
                                                        tint = AmberGold,
                                                        modifier = Modifier.align(Alignment.TopEnd).size(13.dp)
                                                    )
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "评分 ${item.powerScore()}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.5.sp,
                                                    color = AmberGold,
                                                    fontWeight = FontWeight.Black
                                                )
                                                if (isEquipped) {
                                                    Surface(
                                                        color = EmeraldVital.copy(alpha = 0.24f),
                                                        shape = RoundedCornerShape(3.dp)
                                                    ) {
                                                        Text(
                                                            text = "穿戴中",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 8.5.sp,
                                                            color = EmeraldVital,
                                                            fontWeight = FontWeight.Black,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = "[${item.rarity.label}] ${item.displayName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = item.rarity.color,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                color = SpireVoid,
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = item.slot.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 8.5.sp,
                                                    color = TextSecondary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            if (item.setKind != EquipSetKind.NONE) {
                                                Surface(
                                                    color = item.setKind.accentColor.copy(alpha = 0.20f),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = item.setKind.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 8.sp,
                                                        color = item.setKind.accentColor,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${item.primaryDisplayText()}  ·  ${item.affixes.joinToString("  ") { it.displayText() }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.sp,
                                            lineHeight = 12.sp,
                                            color = TextPrimary.copy(alpha = 0.90f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                // Col 3: Selected Equipment Inspector & 2x2 Action Grid
                PixelRpgFrame(
                    tier = RpgTier.CANVAS,
                    borderColor = selectedItem?.rarity?.color ?: SpireBorder,
                    accentStripeColor = selectedItem?.rarity?.color,
                    cutSize = 5.dp,
                    modifier = Modifier.weight(1.02f).fillMaxHeight()
                ) {
                    if (selectedItem == null) {
                        Box(modifier = Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "选择一件装备即可查看词条、锁定重铸与强化。",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    } else {
                        val isLocked = selectedItem.uid in equipmentState.lockedUids
                        val equippedInSlot = equipmentState.equippedForSlot(selectedItem.slot)
                        EquipmentInspectorPane(
                            item = selectedItem,
                            equippedInSlot = equippedInSlot,
                            isEquipped = equippedInSlot?.uid == selectedItem.uid,
                            isItemLocked = isLocked,
                            playerShards = profile.soulShards,
                            onEquipToggle = {
                                if (equipmentState.equippedBySlot[selectedItem.slot] == selectedItem.uid) {
                                    viewModel.unequipSlot(selectedItem.slot)
                                } else {
                                    viewModel.equipItem(selectedItem.uid)
                                }
                            },
                            onEnhance = { viewModel.enhanceEquipment(selectedItem.uid) },
                            onToggleLock = { idx -> viewModel.toggleLockAffix(selectedItem.uid, idx) },
                            onToggleItemLock = { viewModel.toggleLockEquipment(selectedItem.uid) },
                            onReroll = { viewModel.rerollEquipmentAffixes(selectedItem.uid) },
                            onDismantle = { pendingDismantleItem = selectedItem }
                        )
                    }
                }
            }
        } else {
            // Sub-tab 1: Black Market & Mystery Gear Box
            BlackMarketShopPane(
                profile = profile,
                equipmentState = equipmentState,
                onBuyMysteryBox = {
                    viewModel.buyMysteryGearBox { obtained ->
                        selectedUid = obtained.uid
                    }
                },
                onBuyOffer = { offerId ->
                    viewModel.buyShopEquipment(offerId) { obtained ->
                        selectedUid = obtained.uid
                    }
                },
                onRefreshMarket = { viewModel.refreshBlackMarket() }
            )
        }
    }

    pendingDismantleItem?.let { target ->
        val refund = target.rarity.dismantleShards + target.enhanceLevel * 20L
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingDismantleItem = null },
            containerColor = Color(0xFF141028),
            title = { Text("确认分解装备？", color = CrimsonMoon, fontWeight = FontWeight.Black) },
            text = {
                Text(
                    "确定要分解 [${target.rarity.label}] ${target.displayName} 吗？\n预计返还 +$refund 魂晶，分解后无法找回。",
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                RpgGameButton(
                    onClick = {
                        viewModel.dismantleEquipment(target.uid)
                        if (selectedUid == target.uid) selectedUid = null
                        pendingDismantleItem = null
                    },
                    containerColor = CrimsonMoon,
                    contentColor = Color.White,
                    modifier = Modifier.height(42.dp)
                ) { Text("确认分解", fontWeight = FontWeight.Black) }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDismantleItem = null }) { Text("取消", color = TextSecondary) }
            }
        )
    }

    if (showBulkConfirm) {
        val totalRefund = bulkRareCandidates.sumOf { it.rarity.dismantleShards + it.enhanceLevel * 20L }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showBulkConfirm = false },
            containerColor = Color(0xFF141028),
            title = { Text("一键分解精良装备", color = AmberGold, fontWeight = FontWeight.Black) },
            text = {
                Text(
                    "将分解 ${bulkRareCandidates.size} 件未穿戴且未锁定的【精良】装备，\n共计获得 +$totalRefund 魂晶。",
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                RpgGameButton(
                    onClick = {
                        viewModel.dismantleAllUnlockedRare()
                        showBulkConfirm = false
                    },
                    containerColor = AmberGold,
                    contentColor = SpireVoid,
                    modifier = Modifier.height(42.dp)
                ) { Text("确认一键分解", fontWeight = FontWeight.Black) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showBulkConfirm = false }) { Text("取消", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun EquipmentInspectorPane(
    item: EquipmentItem,
    equippedInSlot: EquipmentItem?,
    isEquipped: Boolean,
    isItemLocked: Boolean,
    playerShards: Long,
    onEquipToggle: () -> Unit,
    onEnhance: () -> Unit,
    onToggleLock: (Int) -> Unit,
    onToggleItemLock: () -> Unit,
    onReroll: () -> Unit,
    onDismantle: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val insBmp = remember(item.slot, item.rarity) { PixelSpriteAtlas.equipSlotIcon(item.slot, item.rarity) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(item.rarity.color.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = insBmp,
                        contentDescription = item.slot.label,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.fillMaxSize().padding(3.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "[${item.rarity.label}] ${item.displayName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = item.rarity.color,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val nextHint = if (item.enhanceLevel < EquipmentItem.MAX_ENHANCE_LEVEL) {
                        " → 强化后 ${item.primaryValueText(item.nextEnhancePrimaryValue())}"
                    } else "（已满级）"
                    Text(
                        text = "${item.slot.label} · ${item.primaryDisplayText()}${nextHint}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "评分 ${item.powerScore()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberCyan,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        onClick = onToggleItemLock,
                        color = if (isItemLocked) AmberGold.copy(alpha = 0.22f) else SpireVoid,
                        border = BorderStroke(1.dp, if (isItemLocked) AmberGold else SpireBorder),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                if (isItemLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (isItemLocked) "解锁装备" else "锁定装备",
                                tint = if (isItemLocked) AmberGold else TextSecondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(if (isItemLocked) "已锁定" else "锁定", fontSize = 8.5.sp, color = if (isItemLocked) AmberGold else TextSecondary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (!isEquipped && equippedInSlot != null) {
                val primaryDiff = item.effectivePrimary - equippedInSlot.effectivePrimary
                val scoreDiff = item.powerScore() - equippedInSlot.powerScore()
                val pColor = if (primaryDiff > 0.05f) EmeraldVital else if (primaryDiff < -0.05f) CrimsonMoon else TextSecondary
                val sColor = if (scoreDiff > 0) EmeraldVital else if (scoreDiff < 0) CrimsonMoon else TextSecondary
                val pText = if (primaryDiff >= 0f) "↑+${String.format(java.util.Locale.US, "%.1f", primaryDiff)}" else "↓${String.format(java.util.Locale.US, "%.1f", primaryDiff)}"
                val sText = if (scoreDiff >= 0) "↑+$scoreDiff" else "↓$scoreDiff"
                Surface(
                    color = SpireVoid.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, SpireBorder),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val affixDiffs = buildList {
                        val types = (item.affixes.map { it.type } + equippedInSlot.affixes.map { it.type }).distinct()
                        for (t in types) {
                            val a = item.affixes.filter { it.type == t }.sumOf { it.value.toDouble() }.toFloat()
                            val b = equippedInSlot.affixes.filter { it.type == t }.sumOf { it.value.toDouble() }.toFloat()
                            val d = a - b
                            if (kotlin.math.abs(d) >= 0.1f) {
                                val sign = if (d > 0f) "+" else ""
                                val valStr = if (t.isPercent) "${sign}${String.format(java.util.Locale.US, "%.1f", d)}%" else "${sign}${kotlin.math.round(d).toInt()}"
                                add("${t.label}$valStr")
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("对比当前穿戴：", fontSize = 9.sp, color = TextSecondary)
                            Text("${item.slot.primaryLabel} $pText", fontSize = 9.5.sp, color = pColor, fontWeight = FontWeight.Black)
                            Text("评分 $sText", fontSize = 9.5.sp, color = sColor, fontWeight = FontWeight.Black)
                        }
                        if (affixDiffs.isNotEmpty()) {
                            Text(
                                text = "词条净差：${affixDiffs.joinToString(" · ")}",
                                fontSize = 8.5.sp,
                                color = CyberCyan,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (item.setKind != EquipSetKind.NONE) {
                Surface(
                    color = item.setKind.accentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, item.setKind.accentColor.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)) {
                        Text("套装：${item.setKind.label}", fontSize = 9.5.sp, color = item.setKind.accentColor, fontWeight = FontWeight.Black)
                        Text(item.setKind.twoPieceDesc, fontSize = 8.5.sp, color = TextPrimary.copy(alpha = 0.88f))
                        Text(item.setKind.fourPieceDesc, fontSize = 8.5.sp, color = TextSecondary)
                    }
                }
            }

            val canLock = item.affixes.size > 1
            Text(
                text = if (canLock) "随机词条（可锁定 1 条后重铸）" else "随机词条（单词条装备无需锁定，直接重铸）",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(item.affixes.indices.toList()) { idx ->
                    val af = item.affixes[idx]
                    val locked = canLock && item.lockedAffixIndex == idx
                    AffixRowCard(
                        affix = af,
                        locked = locked,
                        canLock = canLock,
                        onToggleLock = { onToggleLock(idx) },
                        index = idx
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RpgGameButton(
                    onClick = onEquipToggle,
                    containerColor = if (isEquipped) RpgTier.SLOT.bg else EmeraldVital,
                    contentColor = if (isEquipped) TextPrimary else SpireVoid,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("equip_toggle_button")
                ) {
                    Icon(Icons.Default.Checkroom, contentDescription = "穿戴", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isEquipped) "卸下" else "穿戴", fontWeight = FontWeight.Bold)
                }

                val enhanceCost = item.enhanceCost()
                val canEnhance = item.enhanceLevel < EquipmentItem.MAX_ENHANCE_LEVEL && playerShards >= enhanceCost
                RpgGameButton(
                    onClick = onEnhance,
                    enabled = item.enhanceLevel < EquipmentItem.MAX_ENHANCE_LEVEL && canEnhance,
                    containerColor = CyberCyan,
                    contentColor = SpireVoid,
                    modifier = Modifier.weight(1.15f).height(48.dp).testTag("equip_enhance_button")
                ) {
                    Icon(Icons.Default.Upgrade, contentDescription = "强化", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        if (item.enhanceLevel >= EquipmentItem.MAX_ENHANCE_LEVEL) "已满级" else "强化 ($enhanceCost◆)",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val rerollCost = item.rerollCost()
                RpgGameButton(
                    onClick = onReroll,
                    enabled = playerShards >= rerollCost,
                    containerColor = AmberGold,
                    contentColor = SpireVoid,
                    modifier = Modifier.weight(1.35f).height(48.dp).testTag("equip_reroll_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "洗炼词条", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("洗词条 ($rerollCost◆)", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDismantle,
                    enabled = !isItemLocked,
                    border = BorderStroke(1.dp, if (isItemLocked) SpireBorder else CrimsonMoon),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(0.85f).height(48.dp).testTag("equip_dismantle_button")
                ) {
                    Icon(
                        if (isItemLocked) Icons.Default.Lock else Icons.Default.DeleteOutline,
                        contentDescription = if (isItemLocked) "已锁定" else "分解",
                        tint = if (isItemLocked) TextSecondary else CrimsonMoon,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(if (isItemLocked) "已锁" else "分解", color = if (isItemLocked) TextSecondary else CrimsonMoon, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AffixRowCard(
    affix: EquipAffixRoll,
    locked: Boolean,
    canLock: Boolean,
    onToggleLock: () -> Unit,
    index: Int
) {
    val tierColor = when (affix.tier) {
        4 -> AmberGold
        3 -> ArcaneViolet
        2 -> CyberCyan
        else -> TextSecondary
    }
    Surface(
        onClick = onToggleLock,
        enabled = canLock,
        color = if (locked) AmberGold.copy(alpha = 0.14f) else SpireSurfaceElevated,
        border = BorderStroke(1.dp, if (locked) AmberGold else tierColor.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(7.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("affix_lock_row_$index")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = tierColor.copy(alpha = 0.22f), shape = RoundedCornerShape(4.dp)) {
                    Text(
                        text = if (affix.tier >= 4) "★T4" else "T${affix.tier}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tierColor,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = affix.displayText(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (affix.tier >= 4) AmberGold else TextPrimary,
                    fontWeight = if (affix.tier >= 3) FontWeight.Bold else FontWeight.Medium
                )
            }
            if (canLock) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (locked) "已锁定" else "锁定词条",
                        tint = if (locked) AmberGold else TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (locked) "已锁" else "锁定",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (locked) AmberGold else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun BlackMarketShopPane(
    profile: UserProfile,
    equipmentState: EquipmentStorageState,
    onBuyMysteryBox: () -> Unit,
    onBuyOffer: (String) -> Unit,
    onRefreshMarket: () -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Left: Abyss Mystery Gear Box
        PixelRpgFrame(
            tier = RpgTier.CANVAS,
            borderColor = ArcaneViolet,
            accentStripeColor = AmberGold,
            modifier = Modifier.weight(0.78f).fillMaxHeight()
        ) {
            val boxBmp = remember { PixelSpriteAtlas.hudIcon("mystery_box") }
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(ArcaneViolet.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = boxBmp,
                                contentDescription = "深渊秘匣",
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.fillMaxSize().padding(4.dp)
                            )
                        }
                        Column {
                            Text(
                                "深渊秘匣",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberGold,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                "随机品质装备与词条",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("精良 83.34%", style = MaterialTheme.typography.labelSmall, color = com.example.game.catalog.EquipRarity.RARE.color)
                            Text("史诗 16.0%", style = MaterialTheme.typography.labelSmall, color = com.example.game.catalog.EquipRarity.EPIC.color)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("传说 0.60%", style = MaterialTheme.typography.labelSmall, color = com.example.game.catalog.EquipRarity.LEGENDARY.color)
                            Text("神话 0.06%", style = MaterialTheme.typography.labelSmall, color = com.example.game.catalog.EquipRarity.MYTHIC.color, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                RpgGameButton(
                    onClick = onBuyMysteryBox,
                    enabled = profile.soulShards >= EquipmentCatalog.MYSTERY_BOX_PRICE,
                    containerColor = AmberGold,
                    contentColor = SpireVoid,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("buy_mystery_box_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "开启秘匣", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("开启秘匣 (${EquipmentCatalog.MYSTERY_BOX_PRICE}◆)", fontWeight = FontWeight.Black)
                }
            }
        }

        // Right: Rotating Black Market Direct-Buy Showcase
        Column(
            modifier = Modifier.weight(1.32f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "黑市商品",
                    style = MaterialTheme.typography.titleSmall,
                    color = CyberCyan,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = onRefreshMarket,
                    border = BorderStroke(1.dp, AmberGold),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(48.dp).testTag("refresh_black_market_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新黑市", tint = AmberGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("刷新 (${EquipmentCatalog.SHOP_REFRESH_PRICE}◆)", color = AmberGold, fontWeight = FontWeight.Bold)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(equipmentState.shopOffers, key = { it.offerId }) { offer ->
                    val item = offer.item
                    val offerBmp = remember(item.slot, item.rarity) { PixelSpriteAtlas.equipSlotIcon(item.slot, item.rarity) }
                    PixelRpgFrame(
                        tier = RpgTier.SLOT,
                        borderColor = if (offer.sold) SpireBorder else item.rarity.color,
                        accentStripeColor = if (offer.sold) null else item.rarity.color,
                        cutSize = 4.dp,
                        showRivets = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(item.rarity.color.copy(alpha = if (offer.sold) 0.08f else 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = offerBmp,
                                    contentDescription = item.slot.label,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    alpha = if (offer.sold) 0.4f else 1f,
                                    modifier = Modifier.fillMaxSize().padding(3.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "[${item.rarity.label}] ${item.name} (${item.slot.label})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (offer.sold) TextSecondary else item.rarity.color,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = item.primaryDisplayText(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberGold
                                )
                                Text(
                                    text = item.affixes.joinToString("  ") { "T${it.tier} ${it.displayText()}" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            RpgGameButton(
                                onClick = { onBuyOffer(offer.offerId) },
                                enabled = !offer.sold && profile.soulShards >= offer.priceShards,
                                containerColor = EmeraldVital,
                                contentColor = SpireVoid,
                                modifier = Modifier.height(48.dp).testTag("buy_shop_offer_${offer.offerId}")
                            ) {
                                Text(
                                    text = if (offer.sold) "已售罄" else if (offer.priceShards >= 10_000L) {
                                        "${String.format(java.util.Locale.US, "%.1f", offer.priceShards / 10_000f)}万◆"
                                    } else {
                                        "${offer.priceShards}◆"
                                    },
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
