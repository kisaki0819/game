package com.example.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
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
import androidx.compose.ui.unit.sp
import com.example.data.HeroSkinPrefsState
import com.example.data.SkillProgressState
import com.example.data.UserProfile
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.SkillCatalog
import com.example.game.catalog.SkillRarity
import com.example.game.catalog.SkillSlotType
import com.example.game.catalog.SkillSpec
import com.example.game.render.PixelSpriteAtlas
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.EmeraldVital
import com.example.ui.theme.SpireBorder
import com.example.ui.theme.SpireSurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Out-of-run permanent Skill Loadout & Library panel.
 * Once a Skill Book drops or is purchased in-run, it unlocks permanently here and can be
 * swapped strictly by slot type (ACTIVE -> Slot 1, ULTIMATE -> Slot 2) per hero.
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

    val signatureSkills = remember(hero.id) {
        listOf(SkillCatalog.defaultSkill1ForHero(hero.id), SkillCatalog.defaultSkill2ForHero(hero.id))
    }
    val heroExclusiveBooks = remember(hero.id) {
        SkillCatalog.bookExclusiveSkills.filter { it.heroId == hero.id }
    }
    val universalBooks = remember {
        SkillCatalog.bookExclusiveSkills.filter { it.heroId == null }
    }
    val unlockedBookCount = remember(skillProgress.unlockedSkillIds) {
        SkillCatalog.bookExclusiveSkills.count { it.id in skillProgress.unlockedSkillIds }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Hero Selector Strip + Collection Progress
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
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
                        borderColor = if (selected) h.accentColor else SpireBorder,
                        backgroundColor = if (selected) h.accentColor.copy(alpha = 0.22f) else RpgTier.CANVAS.bg,
                        cutSize = 4.dp,
                        showRivets = false,
                        modifier = Modifier.height(44.dp).testTag("skill_panel_hero_${h.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = h.name,
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.None,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = h.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) h.accentColor else TextPrimary,
                                fontWeight = if (selected) FontWeight.Black else FontWeight.Bold
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                color = Color(0xFF141126),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
                shape = CutCornerShape(4.dp)
            ) {
                Text(
                    text = "已收录秘籍 $unlockedBookCount/${SkillCatalog.bookExclusiveSkills.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }

        // Current Equipped 2-Slot Loadout Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EquippedSkillBanner(
                slotLabel = "技能槽 1 · 主动",
                skill = equipped1,
                accent = CyberCyan,
                icon = Icons.Default.AutoAwesome,
                modifier = Modifier.weight(1f)
            )
            EquippedSkillBanner(
                slotLabel = "奥义槽 2 · 终极",
                skill = equipped2,
                accent = AmberGold,
                icon = Icons.Default.Whatshot,
                modifier = Modifier.weight(1f)
            )
        }

        // Scrollable Skill Library (Signature / Hero-Exclusive / Universal)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SkillSectionBlock(
                title = "本命技能（初始永久拥有）",
                accent = CyberCyan,
                skills = signatureSkills,
                skillProgress = skillProgress,
                equipped1Id = equipped1.id,
                equipped2Id = equipped2.id,
                onEquip = { onEquipSkill(hero.id, it.id) }
            )
            SkillSectionBlock(
                title = "${hero.name}专属秘籍（局内极稀掉落 / 永久解锁）",
                accent = AmberGold,
                skills = heroExclusiveBooks,
                skillProgress = skillProgress,
                equipped1Id = equipped1.id,
                equipped2Id = equipped2.id,
                onEquip = { onEquipSkill(hero.id, it.id) }
            )
            SkillSectionBlock(
                title = "全角色通用技能书（分槽装配）",
                accent = Color(0xFFC084FC),
                skills = universalBooks,
                skillProgress = skillProgress,
                equipped1Id = equipped1.id,
                equipped2Id = equipped2.id,
                onEquip = { onEquipSkill(hero.id, it.id) }
            )
        }
    }
}

@Composable
private fun EquippedSkillBanner(
    slotLabel: String,
    skill: SkillSpec,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    PixelRpgFrame(
        tier = RpgTier.SECTION,
        borderColor = accent.copy(alpha = 0.85f),
        accentStripeColor = accent,
        backgroundColor = Color(0xEC16122B),
        cutSize = 5.dp,
        showRivets = true,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(icon, contentDescription = slotLabel, tint = accent, modifier = Modifier.size(14.dp))
                    Text(slotLabel, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Black)
                }
                Text(
                    text = "蓝量消耗 ${skill.energyCost} · 冷却 ${String.format(Locale.US, "%.1f", skill.cooldown)}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyberCyan,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = skill.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = skill.rarity.color.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(3.dp)
                ) {
                    Text(
                        text = skill.rarity.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.5.sp,
                        color = skill.rarity.color,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = skill.desc,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.5.sp,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SkillSectionBlock(
    title: String,
    accent: Color,
    skills: List<SkillSpec>,
    skillProgress: SkillProgressState,
    equipped1Id: String,
    equipped2Id: String,
    onEquip: (SkillSpec) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            fontWeight = FontWeight.Black
        )
        skills.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { sk ->
                    val unlocked = skillProgress.isUnlocked(sk)
                    val isEquipped = sk.id == equipped1Id || sk.id == equipped2Id
                    val slotAccent = if (sk.slotType == SkillSlotType.ULTIMATE) AmberGold else CyberCyan
                    PixelRpgFrame(
                        onClick = if (unlocked && !isEquipped) ({ onEquip(sk) }) else null,
                        tier = RpgTier.SLOT,
                        borderColor = when {
                            isEquipped -> EmeraldVital
                            unlocked -> sk.rarity.color.copy(alpha = 0.78f)
                            else -> Color(0xFF3A3554)
                        },
                        accentStripeColor = if (unlocked) sk.rarity.color else null,
                        backgroundColor = if (unlocked) SpireSurfaceElevated else Color(0xB80E0B1A),
                        cutSize = 4.dp,
                        showRivets = false,
                        modifier = Modifier.weight(1f).testTag("skill_card_${sk.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    val iconBmp = remember(sk.isBookExclusive, sk.rarity, sk.slotType) {
                                        if (sk.isBookExclusive) PixelSpriteAtlas.skillBookSprite(sk.rarity)
                                        else PixelSpriteAtlas.hudIcon(if (sk.slotType == SkillSlotType.ULTIMATE) "btn_skill2" else "btn_skill1")
                                    }
                                    Image(
                                        bitmap = iconBmp,
                                        contentDescription = sk.name,
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.None,
                                        alpha = if (unlocked) 1f else 0.45f,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Surface(
                                        color = slotAccent.copy(alpha = 0.20f),
                                        shape = RoundedCornerShape(3.dp)
                                    ) {
                                        Text(
                                            text = sk.slotType.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 8.5.sp,
                                            color = slotAccent,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = sk.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (unlocked) sk.accentColor else TextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "蓝量消耗 ${sk.energyCost} · 冷却 ${String.format(Locale.US, "%.1f", sk.cooldown)}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    color = if (unlocked) AmberGold else TextSecondary
                                )
                            }
                            Text(
                                text = sk.desc,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = if (unlocked) TextPrimary.copy(alpha = 0.88f) else TextSecondary.copy(alpha = 0.65f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (unlocked) sk.rarity.label else {
                                        if (sk.rarity == SkillRarity.EPIC) "局内怪物极稀掉落 / F3+行商"
                                        else "精英/Boss极稀掉落 / F3+行商"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 8.5.sp,
                                    color = if (unlocked) sk.rarity.color else TextSecondary.copy(alpha = 0.7f)
                                )
                                when {
                                    isEquipped -> Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "已装备", tint = EmeraldVital, modifier = Modifier.size(12.dp))
                                        Text("已装配", style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = EmeraldVital, fontWeight = FontWeight.Black)
                                    }
                                    unlocked -> Text(
                                        text = "点击装配 →",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        color = slotAccent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    else -> Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(Icons.Default.Lock, contentDescription = "未解锁", tint = TextSecondary.copy(alpha = 0.6f), modifier = Modifier.size(11.dp))
                                        Text("未解锁", style = MaterialTheme.typography.labelSmall, fontSize = 8.5.sp, color = TextSecondary.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
