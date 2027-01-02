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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HeroSkinPrefsState
import com.example.data.SkillProgressState
import com.example.data.UserProfile
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.SkillCatalog
import com.example.game.catalog.SkillRoleTag
import com.example.game.catalog.SkillSlotType
import com.example.game.catalog.SkillSpec
import com.example.game.catalog.SkillUnlockSource
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireBorder
import com.example.ui.theme.SpireSurfaceElevated
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Clean 3-column RPG Skill Library & Loadout panel aligned with Hero, Equipment, and Pet panels:
 * - Col 1 (24%): Hero Switcher + Equipped Slot 1 / Slot 2 cards + Unlock Progress
 * - Col 2 (42%): Compact 2-row full-width Slot & Role filters + 2-column uniform Skill Grid
 * - Col 3 (34%): Structured Skill Inspector with 2×2 numeric spec grid & Equip CTA
 */
@Composable
fun SkillLoadoutPanel(
    profile: UserProfile,
    skillProgress: SkillProgressState,
    onEquipSkill: (heroId: String, skillId: String) -> Unit,
    heroSkinPrefs: HeroSkinPrefsState = HeroSkinPrefsState()
) {
    var inspectingHeroId by remember(profile.selectedHeroId) { mutableStateOf(profile.selectedHeroId) }
    val hero = remember(inspectingHeroId) { HeroCatalog.heroById(inspectingHeroId) }
    val equipped1 = skillProgress.equippedSkill1For(hero.id)
    val equipped2 = skillProgress.equippedSkill2For(hero.id)

    var slotFilter by remember { mutableIntStateOf(0) } // 0=全部 1=主动 2=奥义 3=已解锁
    var roleFilter by remember { mutableStateOf<SkillRoleTag?>(null) }
    var inspectingSkillId by remember(hero.id) { mutableStateOf(equipped1.id) }

    val availableForHero = remember(hero.id) {
        SkillCatalog.allSkills.filter { SkillCatalog.canHeroEquip(it, hero.id) }.sortedWith(
            compareBy<SkillSpec>(
                {
                    when (it.unlockSource) {
                        SkillUnlockSource.SIGNATURE -> 0
                        SkillUnlockSource.TALENT_TREE -> 1
                        SkillUnlockSource.BOOK_DROP -> 2
                    }
                },
                { it.slotType.ordinal },
                { -it.rarity.ordinal }
            )
        )
    }

    val filteredSkills = remember(availableForHero, slotFilter, roleFilter, skillProgress.unlockedSkillIds) {
        availableForHero.filter { sk ->
            val matchSlot = when (slotFilter) {
                1 -> sk.slotType == SkillSlotType.ACTIVE
                2 -> sk.slotType == SkillSlotType.ULTIMATE
                3 -> skillProgress.isUnlocked(sk)
                else -> true
            }
            val matchRole = roleFilter == null || sk.roleTag == roleFilter
            matchSlot && matchRole
        }
    }

    val inspectingSkill = remember(inspectingSkillId, filteredSkills, equipped1) {
        SkillCatalog.allSkills.firstOrNull { it.id == inspectingSkillId }
            ?.takeIf { SkillCatalog.canHeroEquip(it, hero.id) }
            ?: filteredSkills.firstOrNull()
            ?: equipped1
    }

    val totalUnlocked = remember(skillProgress.unlockedSkillIds) {
        SkillCatalog.allSkills.count { skillProgress.isUnlocked(it) }
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Col 1: Hero Switcher + Equipped Slot 1 / Slot 2 + Collection Progress
        PixelRpgFrame(
            tier = RpgTier.CANVAS,
            borderColor = Color(0xFF4F4478),
            cutSize = 5.dp,
            showRivets = false,
            modifier = Modifier.weight(0.24f).fillMaxHeight()
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("角色技能", style = MaterialTheme.typography.titleSmall, color = AmberGold, fontWeight = FontWeight.Black)
                    Text(
                        "$totalUnlocked/${SkillCatalog.allSkills.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyberCyan,
                        fontWeight = FontWeight.Black
                    )
                }

                // Compact Hero List
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(HeroCatalog.heroes, key = { it.id }) { h ->
                        val selected = h.id == hero.id
                        val resolvedSkinId = remember(h.id, heroSkinPrefs.equippedSkinByHero, profile.unlockedSkinIds, profile.selectedSkinId) {
                            heroSkinPrefs.equippedSkinIdFor(h.id, profile.unlockedSkinIds, if (profile.selectedHeroId == h.id) profile.selectedSkinId else null)
                        }
                        val bmp = remember(h.id, resolvedSkinId) { PixelSpriteAtlas.heroineSprite(h.id, resolvedSkinId) }
                        PixelRpgFrame(
                            onClick = { inspectingHeroId = h.id },
                            tier = RpgTier.SLOT,
                            borderColor = if (selected) h.accentColor else Color(0xFF4C4172),
                            backgroundColor = if (selected) h.accentColor.copy(alpha = 0.22f) else RpgTier.SLOT.bg,
                            accentStripeColor = if (selected) h.accentColor else null,
                            cutSize = 4.dp,
                            showRivets = selected,
                            modifier = Modifier.fillMaxWidth().testTag("skill_panel_hero_${h.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = h.name,
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.size(34.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(h.name, style = MaterialTheme.typography.labelLarge, color = h.accentColor, fontWeight = FontWeight.Black, maxLines = 1)
                                    Text(h.title, style = MaterialTheme.typography.labelSmall, fontSize = 8.5.sp, color = TextSecondary, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Current Equipped Loadout Cards (clickable to inspect)
                EquippedMiniCard(
                    slotTitle = "技能槽 1 · 主动",
                    skill = equipped1,
                    accent = CyberCyan,
                    icon = Icons.Default.AutoAwesome,
                    selected = inspectingSkill.id == equipped1.id,
                    onClick = { inspectingSkillId = equipped1.id }
                )
                EquippedMiniCard(
                    slotTitle = "奥义槽 2 · 终极",
                    skill = equipped2,
                    accent = AmberGold,
                    icon = Icons.Default.Whatshot,
                    selected = inspectingSkill.id == equipped2.id,
                    onClick = { inspectingSkillId = equipped2.id }
                )
            }
        }

        // Col 2: Compact 2-Row Filter Bar + Uniform 2-Column Skill Grid
        Column(
            modifier = Modifier.weight(0.42f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Row 1: Slot Filter Chips (full-width equal weights)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("全部", "主动", "奥义", "已解锁").forEachIndexed { idx, label ->
                    val active = slotFilter == idx
                    Surface(
                        onClick = { slotFilter = idx },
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
            // Row 2: Role Filter Chips (伤害型 / 增益型 / 辅助型)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val roleItems: List<Pair<SkillRoleTag?, String>> = listOf(null to "全部类型") +
                    SkillRoleTag.entries.map { it to it.label }
                roleItems.forEach { (role, label) ->
                    val active = roleFilter == role
                    val col = role?.color ?: AmberGold
                    Surface(
                        onClick = { roleFilter = role },
                        color = if (active) col.copy(alpha = 0.22f) else SpireVoid.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, if (active) col else SpireBorder),
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier.weight(1f).height(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = label,
                                fontSize = 9.5.sp,
                                color = if (active) col else TextSecondary,
                                fontWeight = if (active) FontWeight.Black else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (filteredSkills.isEmpty()) {
                Surface(
                    color = SpireVoid.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, SpireBorder),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().weight(1f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("当前筛选下暂无技能", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredSkills, key = { it.id }) { sk ->
                        val unlocked = skillProgress.isUnlocked(sk)
                        val isEquipped = sk.id == equipped1.id || sk.id == equipped2.id
                        val isSelected = sk.id == inspectingSkill.id
                        val iconBmp = remember(sk.isBookExclusive, sk.rarity, sk.slotType) {
                            if (sk.isBookExclusive) PixelSpriteAtlas.skillBookSprite(sk.rarity)
                            else PixelSpriteAtlas.hudIcon(if (sk.slotType == SkillSlotType.ULTIMATE) "btn_skill2" else "btn_skill1")
                        }
                        PixelRpgFrame(
                            onClick = { inspectingSkillId = sk.id },
                            tier = RpgTier.SLOT,
                            borderColor = when {
                                isSelected -> CyberCyan
                                isEquipped -> EmeraldVital
                                unlocked -> sk.rarity.color.copy(alpha = 0.72f)
                                else -> Color(0xFF3A3554)
                            },
                            accentStripeColor = sk.rarity.color,
                            backgroundColor = when {
                                isSelected -> sk.accentColor.copy(alpha = 0.22f)
                                unlocked -> SpireSurfaceElevated
                                else -> Color(0xB00E0B1A)
                            },
                            cutSize = 4.dp,
                            showRivets = isSelected,
                            modifier = Modifier.fillMaxWidth().height(70.dp).testTag("skill_card_${sk.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(sk.rarity.color.copy(alpha = if (unlocked) 0.22f else 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = iconBmp,
                                        contentDescription = sk.name,
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.None,
                                        alpha = if (unlocked) 1f else 0.38f,
                                        modifier = Modifier.fillMaxSize().padding(3.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = sk.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (unlocked) sk.accentColor else TextSecondary,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = sk.roleTag.color.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(3.dp)
                                        ) {
                                            Text(
                                                text = sk.roleTag.label,
                                                fontSize = 8.sp,
                                                color = sk.roleTag.color,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                            )
                                        }
                                        Text(
                                            text = sk.slotType.label,
                                            fontSize = 8.sp,
                                            color = if (sk.slotType == SkillSlotType.ULTIMATE) AmberGold else CyberCyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = when {
                                            isEquipped -> "★ 已装配"
                                            unlocked -> "蓝量${sk.energyCost} · ${String.format(Locale.US, "%.1f", sk.cooldown)}s"
                                            else -> sk.unlockSource.label
                                        },
                                        fontSize = 8.sp,
                                        color = if (isEquipped) EmeraldVital else if (unlocked) TextSecondary else Color(0xFF7C7699),
                                        fontWeight = if (isEquipped) FontWeight.Black else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Col 3: Structured Skill Inspector Panel
        val insp = inspectingSkill
        val inspUnlocked = skillProgress.isUnlocked(insp)
        val inspEquipped = insp.id == equipped1.id || insp.id == equipped2.id
        val inspIcon = remember(insp.isBookExclusive, insp.rarity, insp.slotType) {
            if (insp.isBookExclusive) PixelSpriteAtlas.skillBookSprite(insp.rarity)
            else PixelSpriteAtlas.hudIcon(if (insp.slotType == SkillSlotType.ULTIMATE) "btn_skill2" else "btn_skill1")
        }
        PixelRpgFrame(
            tier = RpgTier.CANVAS,
            borderColor = insp.accentColor.copy(alpha = 0.85f),
            accentStripeColor = insp.rarity.color,
            cutSize = 5.dp,
            showRivets = true,
            modifier = Modifier.weight(0.34f).fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(insp.accentColor.copy(alpha = 0.14f), Color(0xFF0E0B1D))))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.radialGradient(listOf(insp.rarity.color.copy(alpha = 0.35f), SpireVoid))),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = inspIcon,
                            contentDescription = insp.name,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.None,
                            alpha = if (inspUnlocked) 1f else 0.45f,
                            modifier = Modifier.fillMaxSize().padding(5.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = insp.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = insp.accentColor,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(color = insp.rarity.color.copy(alpha = 0.22f), shape = RoundedCornerShape(4.dp)) {
                                Text(insp.rarity.label, fontSize = 8.5.sp, color = insp.rarity.color, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                            }
                            Surface(color = insp.roleTag.color.copy(alpha = 0.22f), shape = RoundedCornerShape(4.dp)) {
                                Text(insp.roleTag.label, fontSize = 8.5.sp, color = insp.roleTag.color, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                            }
                            Surface(color = Color(0xFF1F1A36), shape = RoundedCornerShape(4.dp)) {
                                Text(insp.unlockSource.label, fontSize = 8.5.sp, color = TextSecondary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                            }
                        }
                    }
                }

                // 2x2 Numeric Spec Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpecMetricBox("蓝量消耗", "${insp.energyCost}", CyberCyan, Modifier.weight(1f))
                    SpecMetricBox("冷却时间", "${String.format(Locale.US, "%.1f", insp.cooldown)} 秒", AmberGold, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpecMetricBox("装配槽位", if (insp.slotType == SkillSlotType.ULTIMATE) "奥义槽 2" else "技能槽 1", insp.roleTag.color, Modifier.weight(1f))
                    SpecMetricBox(
                        "适用角色",
                        insp.heroId?.let { HeroCatalog.heroById(it).name } ?: "全角色通用",
                        EmeraldVital,
                        Modifier.weight(1f)
                    )
                }

                // Scrollable Detailed Mechanics Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (insp.specSummary.isNotBlank()) {
                        Surface(
                            color = insp.accentColor.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, insp.accentColor.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("核心数值摘要", fontSize = 9.sp, color = insp.accentColor, fontWeight = FontWeight.Black)
                                Text(insp.specSummary, fontSize = 10.sp, lineHeight = 14.sp, color = TextPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Surface(
                        color = SpireVoid.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, SpireBorder),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("规范技能效果", fontSize = 9.sp, color = CyberCyan, fontWeight = FontWeight.Black)
                            Text(
                                text = insp.desc,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 10.5.sp,
                                lineHeight = 15.5.sp,
                                color = TextPrimary.copy(alpha = 0.92f)
                            )
                        }
                    }
                }

                // Bottom Action CTA
                RpgGameButton(
                    onClick = { onEquipSkill(hero.id, insp.id) },
                    enabled = inspUnlocked && !inspEquipped,
                    containerColor = when {
                        inspEquipped -> EmeraldVital.copy(alpha = 0.25f)
                        !inspUnlocked -> Color(0xFF28223D)
                        insp.slotType == SkillSlotType.ULTIMATE -> AmberGold
                        else -> CyberCyan
                    },
                    contentColor = if (inspUnlocked && !inspEquipped) SpireVoid else TextSecondary,
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("equip_selected_skill_button")
                ) {
                    when {
                        inspEquipped -> {
                            Icon(Icons.Default.CheckCircle, contentDescription = "已装配", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("当前已装配", fontWeight = FontWeight.Black)
                        }
                        !inspUnlocked -> {
                            Icon(Icons.Default.Lock, contentDescription = "未解锁", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (insp.unlockSource == SkillUnlockSource.TALENT_TREE) "前往星塔天赋树点亮解锁"
                                else "局内怪物 / 行商极稀掉落解锁",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        else -> {
                            Text(
                                text = if (insp.slotType == SkillSlotType.ULTIMATE) "装配至 奥义槽 2" else "装配至 技能槽 1",
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EquippedMiniCard(
    slotTitle: String,
    skill: SkillSpec,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    PixelRpgFrame(
        onClick = onClick,
        tier = RpgTier.SLOT,
        borderColor = if (selected) Color.White else accent.copy(alpha = 0.80f),
        backgroundColor = accent.copy(alpha = 0.14f),
        accentStripeColor = accent,
        cutSize = 4.dp,
        showRivets = false,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = slotTitle, tint = accent, modifier = Modifier.size(12.dp))
                Text(slotTitle, fontSize = 8.5.sp, color = accent, fontWeight = FontWeight.Black)
            }
            Text(skill.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("蓝量${skill.energyCost} · ${String.format(Locale.US, "%.1f", skill.cooldown)}s · ${skill.roleTag.label}", fontSize = 8.sp, color = TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun SpecMetricBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = SpireVoid.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(label, fontSize = 8.5.sp, color = TextSecondary)
            Text(value, fontSize = 11.sp, color = accent, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
