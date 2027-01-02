package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CodexProgressState
import com.example.game.catalog.CodexCatalog
import com.example.game.catalog.MonsterCodexEntry
import com.example.game.catalog.MonsterTier
import com.example.game.catalog.WeaponCatalog
import com.example.game.catalog.WeaponRarity
import com.example.game.catalog.WeaponTemplate
import com.example.game.catalog.WeaponType
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireBorder
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Out-of-run Codex (图鉴) panel:
 * - Tab 0: 武器锻造树图鉴 (120 weapons across 6 families in draggable/zoomable inverted tree)
 * - Tab 1: 怪物图鉴 (all 38 EnemyKinds with encounter status, silhouettes, kill counts & attack guides)
 */
@Composable
fun CodexPanel(codexProgress: CodexProgressState) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = weapons inverted tree, 1 = monsters
    val discoveredWeaponCount = remember(codexProgress.discoveredWeapons) {
        WeaponCatalog.templates.count { codexProgress.isWeaponDiscovered(it.id) }
    }
    val discoveredMonsterCount = remember(codexProgress.discoveredMonsters) {
        CodexCatalog.monsters.count { codexProgress.isMonsterDiscovered(it.kind.name) }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RpgGameButton(
                    onClick = { subTab = 0 },
                    containerColor = if (subTab == 0) AmberGold else RpgTier.SLOT.bg,
                    contentColor = if (subTab == 0) SpireVoid else TextPrimary,
                    modifier = Modifier.height(42.dp).testTag("codex_tab_weapons")
                ) {
                    Text(
                        "武器锻造树 ($discoveredWeaponCount/${CodexCatalog.totalWeaponCount()})",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
                RpgGameButton(
                    onClick = { subTab = 1 },
                    containerColor = if (subTab == 1) ArcaneViolet else RpgTier.SLOT.bg,
                    contentColor = if (subTab == 1) Color.White else TextPrimary,
                    modifier = Modifier.height(42.dp).testTag("codex_tab_monsters")
                ) {
                    Text(
                        "怪物图鉴 ($discoveredMonsterCount/${CodexCatalog.monsters.size})",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp
                    )
                }
            }
            Text(
                text = if (subTab == 0) "拖动平移 · 双指缩放 · 顶层为太初神兵" else "遭遇或击败怪物后自动解锁详情",
                style = MaterialTheme.typography.labelSmall,
                color = CyberCyan
            )
        }

        if (subTab == 0) {
            WeaponTreeCodexView(codexProgress = codexProgress)
        } else {
            MonsterCodexView(codexProgress = codexProgress)
        }
    }
}

@Composable
private fun WeaponTreeCodexView(codexProgress: CodexProgressState) {
    var selectedFamily by remember { mutableStateOf(WeaponType.BLADE) }
    val layout = remember(selectedFamily) { CodexCatalog.buildWeaponTree(selectedFamily) }
    var selectedWeaponId by remember(selectedFamily) {
        mutableStateOf(layout.nodes.firstOrNull { it.tierRow == 0 }?.template?.id ?: layout.nodes.first().template.id)
    }
    var panX by remember(selectedFamily) { mutableFloatStateOf(0f) }
    var panY by remember(selectedFamily) { mutableFloatStateOf(0f) }
    var zoom by remember(selectedFamily) { mutableFloatStateOf(0.88f) }

    val selectedTemplate = remember(selectedWeaponId) { WeaponCatalog.templateById(selectedWeaponId) }
    val relatedEdges = remember(layout, selectedWeaponId) {
        layout.edges.filter { it.fromWeaponId == selectedWeaponId || it.toWeaponId == selectedWeaponId }
    }
    val relatedNodeIds = remember(relatedEdges, selectedWeaponId) {
        buildSet {
            add(selectedWeaponId)
            relatedEdges.forEach {
                add(it.fromWeaponId)
                add(it.toWeaponId)
            }
        }
    }

    val canvasW = 640.dp
    val canvasH = 540.dp
    val density = LocalDensity.current
    val nodeW = 104.dp
    val nodeH = 66.dp

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // 6 Family tabs
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeaponType.entries.forEach { fam ->
                val active = fam == selectedFamily
                Surface(
                    onClick = { selectedFamily = fam },
                    color = if (active) CyberCyan.copy(alpha = 0.25f) else SpireVoid.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, if (active) CyberCyan else SpireBorder),
                    shape = CutCornerShape(5.dp),
                    modifier = Modifier.weight(1f).height(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = fam.label,
                            fontSize = 10.5.sp,
                            color = if (active) CyberCyan else TextSecondary,
                            fontWeight = if (active) FontWeight.Black else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Left: Draggable & Zoomable Inverted Tree Canvas
            PixelRpgFrame(
                tier = RpgTier.CANVAS,
                borderColor = AmberGold.copy(alpha = 0.65f),
                cutSize = 5.dp,
                showRivets = false,
                modifier = Modifier.weight(1.42f).fillMaxHeight()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B0816))
                        .clipToBounds()
                        .pointerInput(selectedFamily) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(0.55f, 1.8f)
                                zoom = nextZoom
                                panX = (panX + pan.x).coerceIn(-460f, 460f)
                                panY = (panY + pan.y).coerceIn(-420f, 420f)
                            }
                        }
                        .testTag("codex_weapon_tree_canvas"),
                    contentAlignment = Alignment.Center
                ) {
                    val canvasWPx = with(density) { canvasW.toPx() }
                    val canvasHPx = with(density) { canvasH.toPx() }
                    val nodeWPx = with(density) { nodeW.toPx() }
                    val nodeHPx = with(density) { nodeH.toPx() }

                    fun centerOf(nodeColNorm: Float, tierRow: Int): Offset {
                        val x = canvasWPx * (0.09f + nodeColNorm * 0.82f)
                        val y = canvasHPx * (0.09f + tierRow * 0.162f)
                        return Offset(x, y)
                    }

                    val nodeMap = remember(layout) { layout.nodes.associateBy { it.template.id } }

                    Box(
                        modifier = Modifier
                            .size(canvasW, canvasH)
                            .graphicsLayer(
                                translationX = panX,
                                translationY = panY,
                                scaleX = zoom,
                                scaleY = zoom
                            )
                    ) {
                        // Subtle tier guides + connecting recipe curves
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            for (row in 0..5) {
                                val gy = canvasHPx * (0.09f + row * 0.162f)
                                drawLine(
                                    color = Color(0x18FFFFFF),
                                    start = Offset(12f, gy),
                                    end = Offset(size.width - 12f, gy),
                                    strokeWidth = 1f
                                )
                            }
                            for (edge in layout.edges) {
                                val fromNode = nodeMap[edge.fromWeaponId] ?: continue
                                val toNode = nodeMap[edge.toWeaponId] ?: continue
                                val p1 = centerOf(fromNode.colNorm, fromNode.tierRow) - Offset(0f, nodeHPx * 0.42f)
                                val p2 = centerOf(toNode.colNorm, toNode.tierRow) + Offset(0f, nodeHPx * 0.42f)
                                val midY = (p1.y + p2.y) * 0.5f
                                val highlighted = edge.fromWeaponId == selectedWeaponId || edge.toWeaponId == selectedWeaponId
                                val lineColor = if (highlighted) {
                                    toNode.template.baseRarity.color.copy(alpha = 0.95f)
                                } else {
                                    toNode.template.baseRarity.color.copy(alpha = 0.28f)
                                }
                                val path = Path().apply {
                                    moveTo(p1.x, p1.y)
                                    cubicTo(p1.x, midY, p2.x, midY, p2.x, p2.y)
                                }
                                drawPath(
                                    path = path,
                                    color = lineColor,
                                    style = Stroke(width = if (highlighted) 3.2f else 1.5f)
                                )
                            }
                        }

                        // Rarity nodes
                        layout.nodes.forEach { node ->
                            val tpl = node.template
                            val discovered = codexProgress.isWeaponDiscovered(tpl.id)
                            val selected = tpl.id == selectedWeaponId
                            val related = tpl.id in relatedNodeIds
                            val isSupreme = tpl.baseRarity == WeaponRarity.SUPREME
                            val c = centerOf(node.colNorm, node.tierRow)
                            val bmp = remember(tpl.id) { PixelSpriteAtlas.weaponSprite(tpl) }
                            val dimFilter = if (!discovered) ColorFilter.tint(Color(0xCC110E1E), BlendMode.SrcAtop) else null

                            Surface(
                                onClick = { selectedWeaponId = tpl.id },
                                color = when {
                                    selected && isSupreme -> Color(0xEE352008)
                                    selected -> tpl.baseRarity.color.copy(alpha = 0.26f)
                                    isSupreme -> Color(0xDC241508)
                                    else -> Color(0xDC141028)
                                },
                                border = BorderStroke(
                                    width = if (selected) 2.dp else if (related) 1.4.dp else 1.dp,
                                    color = when {
                                        selected -> tpl.baseRarity.color
                                        related -> tpl.baseRarity.color.copy(alpha = 0.85f)
                                        else -> tpl.baseRarity.color.copy(alpha = 0.42f)
                                    }
                                ),
                                shape = CutCornerShape(6.dp),
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (c.x - nodeWPx * 0.5f).roundToInt(),
                                            (c.y - nodeHPx * 0.5f).roundToInt()
                                        )
                                    }
                                    .size(nodeW, nodeH)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = tpl.name,
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.None,
                                        colorFilter = dimFilter,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = if (discovered) tpl.name else "???",
                                        fontSize = 8.sp,
                                        color = if (discovered) tpl.baseRarity.color else TextSecondary,
                                        fontWeight = if (selected || isSupreme) FontWeight.Black else FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = tpl.baseRarity.label,
                                        fontSize = 6.5.sp,
                                        color = tpl.baseRarity.color.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    // Reset view pill
                    Surface(
                        onClick = {
                            panX = 0f
                            panY = 0f
                            zoom = 0.88f
                        },
                        color = Color(0xCC120E24),
                        border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = "重置视角", tint = CyberCyan, modifier = Modifier.size(12.dp))
                            Text("居中", fontSize = 8.5.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Right: Selected Weapon Details & Direct Crafting Recipes
            WeaponCodexInspector(
                template = selectedTemplate,
                discovered = codexProgress.isWeaponDiscovered(selectedTemplate.id),
                onJumpWeapon = { id -> selectedWeaponId = id },
                modifier = Modifier.weight(0.92f).fillMaxHeight()
            )
        }
    }
}

@Composable
private fun WeaponCodexInspector(
    template: WeaponTemplate,
    discovered: Boolean,
    onJumpWeapon: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val bmp = remember(template.id) { PixelSpriteAtlas.weaponSprite(template) }
    val producers = remember(template.id) { WeaponCatalog.recipesProducing(template.id) }
    val consumers = remember(template.id) { WeaponCatalog.recipesUsing(template.id) }
    val scroll = rememberScrollState()

    PixelRpgFrame(
        tier = RpgTier.SECTION,
        borderColor = template.baseRarity.color,
        accentStripeColor = template.baseRarity.color,
        cutSize = 5.dp,
        showRivets = false,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(9.dp).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CutCornerShape(6.dp))
                        .background(template.baseRarity.color.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp,
                        contentDescription = template.name,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        colorFilter = if (!discovered) ColorFilter.tint(Color(0xCC110E1E), BlendMode.SrcAtop) else null,
                        modifier = Modifier.fillMaxSize().padding(4.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "[${template.baseRarity.label}] ${if (discovered) template.name else "未收录神兵"}",
                        style = MaterialTheme.typography.titleSmall,
                        color = template.baseRarity.color,
                        fontWeight = FontWeight.Black,
                        maxLines = 2
                    )
                    Text(
                        text = "${template.type.label} · ${template.trajectory.label} · ${if (discovered) "已解锁" else "未获得"}",
                        fontSize = 9.sp,
                        color = if (discovered) EmeraldVital else TextSecondary
                    )
                }
            }

            Surface(
                color = Color(0xFF0E0B1A),
                border = BorderStroke(1.dp, SpireBorder),
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(7.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val dmg = (template.baseDamage * template.baseRarity.damageMult).roundToInt()
                    Text("基础攻击：$dmg（含品质系数）", fontSize = 9.5.sp, color = AmberGold, fontWeight = FontWeight.Bold)
                    Text("攻击频率：${String.format(Locale.US, "%.2f/s", 1f / template.fireInterval.coerceAtLeast(0.05f))}  ·  弹体：${template.projectileCount}", fontSize = 9.sp, color = CyberCyan)
                    Text("蓝量消耗：${template.energyCost}  ·  射程：${template.range.roundToInt()}", fontSize = 9.sp, color = TextPrimary)
                    Text("词条容量：${template.baseRarity.affixCount} 条  ·  满熟练度：${template.baseRarity.masteryCap}", fontSize = 9.sp, color = TextSecondary)
                }
            }

            if (template.supremePassiveDesc.isNotBlank()) {
                Surface(
                    color = Color(0x33FFE066),
                    border = BorderStroke(1.dp, Color(0xFFFFE066)),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "✦ 太初权能：${template.supremePassiveDesc}",
                        fontSize = 9.sp,
                        lineHeight = 12.5.sp,
                        color = Color(0xFFFFE066),
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(6.dp)
                    )
                }
            }
            if (template.signatureTraitDesc.isNotBlank()) {
                Text(
                    text = template.signatureTraitDesc,
                    fontSize = 9.sp,
                    lineHeight = 12.sp,
                    color = AmberGold
                )
            }

            if (producers.isNotEmpty()) {
                Text("合成来源（点击跳转）：", fontSize = 9.5.sp, color = EmeraldVital, fontWeight = FontWeight.Black)
                producers.forEach { rec ->
                    val a = WeaponCatalog.templateById(rec.ingredientA)
                    val b = WeaponCatalog.templateById(rec.ingredientB)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RecipeChip(a, onClick = { onJumpWeapon(a.id) }, modifier = Modifier.weight(1f))
                        Text("+", color = AmberGold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        RecipeChip(b, onClick = { onJumpWeapon(b.id) }, modifier = Modifier.weight(1f))
                    }
                }
            } else {
                Text("获取方式：地牢掉落 / 宝箱 / 行商", fontSize = 9.sp, color = TextSecondary)
            }

            if (consumers.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text("可锻造晋阶至：", fontSize = 9.5.sp, color = CyberCyan, fontWeight = FontWeight.Black)
                consumers.forEach { rec ->
                    val otherId = if (rec.ingredientA == template.id) rec.ingredientB else rec.ingredientA
                    val other = WeaponCatalog.templateById(otherId)
                    val res = WeaponCatalog.templateById(rec.resultWeaponId)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RecipeChip(other, prefix = "+", onClick = { onJumpWeapon(other.id) }, modifier = Modifier.weight(1f))
                        Text("→", color = res.baseRarity.color, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        RecipeChip(res, onClick = { onJumpWeapon(res.id) }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipeChip(
    tpl: WeaponTemplate,
    prefix: String = "",
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = tpl.baseRarity.color.copy(alpha = 0.16f),
        border = BorderStroke(0.9.dp, tpl.baseRarity.color.copy(alpha = 0.72f)),
        shape = RoundedCornerShape(4.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = "${prefix}${tpl.name}",
            fontSize = 8.5.sp,
            color = tpl.baseRarity.color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MonsterCodexView(codexProgress: CodexProgressState) {
    var tierFilter by remember { mutableStateOf<MonsterTier?>(null) }
    val filtered = remember(tierFilter) {
        if (tierFilter == null) CodexCatalog.monsters else CodexCatalog.monsters.filter { it.tier == tierFilter }
    }
    var selectedEntry by remember(filtered) { mutableStateOf(filtered.firstOrNull()) }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val filters: List<Pair<MonsterTier?, String>> = listOf(null to "全部 (${CodexCatalog.monsters.size})") +
                MonsterTier.entries.map { t -> t to "${t.label} (${CodexCatalog.monsters.count { it.tier == t }})" }
            filters.forEach { (tier, label) ->
                val active = tierFilter == tier
                val col = tier?.color ?: CyberCyan
                Surface(
                    onClick = { tierFilter = tier },
                    color = if (active) col.copy(alpha = 0.24f) else SpireVoid.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, if (active) col else SpireBorder),
                    shape = CutCornerShape(5.dp),
                    modifier = Modifier.weight(1f).height(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, fontSize = 10.sp, color = if (active) col else TextSecondary, fontWeight = if (active) FontWeight.Black else FontWeight.Medium)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                contentPadding = PaddingValues(2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1.38f).fillMaxHeight()
            ) {
                items(filtered, key = { it.kind.name }) { entry ->
                    val discovered = codexProgress.isMonsterDiscovered(entry.kind.name)
                    val killCount = codexProgress.killCountOf(entry.kind.name)
                    val selected = selectedEntry?.kind == entry.kind
                    val bmp = remember(entry.kind) { PixelSpriteAtlas.enemySprite(entry.kind) }
                    PixelRpgFrame(
                        onClick = { selectedEntry = entry },
                        tier = RpgTier.SLOT,
                        borderColor = if (selected) entry.tier.color else entry.tier.color.copy(alpha = 0.45f),
                        backgroundColor = if (selected) entry.tier.color.copy(alpha = 0.22f) else Color(0xCC131026),
                        cutSize = 4.dp,
                        showRivets = false,
                        modifier = Modifier.fillMaxWidth().height(88.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = entry.name,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    colorFilter = if (!discovered) ColorFilter.tint(Color(0xDD0A0714), BlendMode.SrcAtop) else null,
                                    modifier = Modifier.fillMaxSize().padding(2.dp)
                                )
                                if (!discovered) {
                                    Icon(Icons.Default.Lock, contentDescription = "未遭遇", tint = TextSecondary.copy(alpha = 0.65f), modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(
                                text = if (discovered) entry.name else "???",
                                fontSize = 8.5.sp,
                                color = if (discovered) entry.tier.color else TextSecondary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (discovered) "击杀 $killCount" else entry.tier.label,
                                fontSize = 7.sp,
                                color = if (discovered) EmeraldVital else TextSecondary.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }

            selectedEntry?.let { entry ->
                val discovered = codexProgress.isMonsterDiscovered(entry.kind.name)
                val kills = codexProgress.killCountOf(entry.kind.name)
                val bmp = remember(entry.kind) { PixelSpriteAtlas.enemySprite(entry.kind) }
                PixelRpgFrame(
                    tier = RpgTier.SECTION,
                    borderColor = entry.tier.color,
                    accentStripeColor = entry.tier.color,
                    cutSize = 5.dp,
                    showRivets = false,
                    modifier = Modifier.weight(0.92f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CutCornerShape(8.dp))
                                .background(entry.tier.color.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = entry.name,
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                colorFilter = if (!discovered) ColorFilter.tint(Color(0xDD0A0714), BlendMode.SrcAtop) else null,
                                modifier = Modifier.fillMaxSize().padding(8.dp)
                            )
                        }
                        Surface(
                            color = entry.tier.color.copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, entry.tier.color),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "${entry.tier.label} · ${if (discovered) entry.trait else "尚未遭遇"}",
                                fontSize = 9.5.sp,
                                color = entry.tier.color,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = if (discovered) entry.name else "未解锁怪物",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Black
                        )
                        Surface(
                            color = Color(0xFF0E0B1A),
                            border = BorderStroke(1.dp, SpireBorder),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("出没层级：${entry.firstFloorHint}", fontSize = 9.5.sp, color = CyberCyan, fontWeight = FontWeight.Bold)
                                Text("累计击败：${kills} 只", fontSize = 9.5.sp, color = EmeraldVital, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (discovered) "战斗特性：${entry.attackDesc}" else "进入对应层数遭遇后即可揭晓完整攻击机制。",
                                    fontSize = 9.5.sp,
                                    lineHeight = 14.sp,
                                    color = TextPrimary.copy(alpha = 0.92f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
