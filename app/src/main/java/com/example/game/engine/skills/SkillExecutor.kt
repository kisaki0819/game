package com.example.game.engine.skills

import androidx.compose.ui.graphics.toArgb
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.SkillSpec
import com.example.game.engine.BulletVisualKind
import com.example.game.engine.LightningBoltFx
import com.example.game.engine.Projectile
import com.example.game.engine.ProjectileMotionKind
import com.example.game.engine.RoguelikeEngine
import com.example.game.engine.SignatureSpecialTag
import com.example.game.engine.SkillFxTheme
import com.example.game.engine.SlashArc
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Modular active skill execution engine for all 48 skills:
 * - 8 hero signature skills (4 actives + 4 buffed high-impact ultimates)
 * - 18 universal Skill Books (6 original + 12 new DAMAGE / BUFF / SUPPORT)
 * - 16 hero-exclusive Skill Books (8 original + 8 new: 2 per hero)
 * - 6 Talent Tree milestone exclusive skills
 */
object SkillExecutor {

    fun execute(engine: RoguelikeEngine, skill: SkillSpec, isSlot2: Boolean) {
        val glow = HeroCatalog.skinById(engine.skinId).palette.glow
        val accent = skill.accentColor.toArgb()
        val atkMult = engine.totalAtkMultiplierInternal() * engine.skillCritDmgMultiplierInternal()

        fun setActive(duration: Float) {
            if (isSlot2) {
                engine.skill2ActiveTimer = max(engine.skill2ActiveTimer, duration)
            } else {
                engine.skillActiveTimer = max(engine.skillActiveTimer, duration)
            }
        }

        fun clearEnemyBullets(radius: Float = Float.MAX_VALUE): Int {
            return if (radius == Float.MAX_VALUE) {
                val n = engine.projectiles.count { !it.fromPlayer }
                engine.projectiles.removeAll { !it.fromPlayer }
                n
            } else {
                val n = engine.projectiles.count { !it.fromPlayer && hypot(it.x - engine.playerX, it.y - engine.playerY) <= radius }
                engine.projectiles.removeAll { !it.fromPlayer && hypot(it.x - engine.playerX, it.y - engine.playerY) <= radius }
                n
            }
        }

        when (skill.id) {
            // --- 4 DEFAULT ACTIVES ---
            "sk_phantom_slash" -> {
                setActive(0.55f)
                engine.invulnTimer = max(engine.invulnTimer, 0.72f)
                engine.dashDirX = cos(engine.playerAimAngle)
                engine.dashDirY = sin(engine.playerAimAngle)
                engine.dashActiveTimer = 0.25f
                val dmg = (96 * atkMult).toInt()
                for (i in -2..2) {
                    val angle = engine.playerAimAngle + i * 0.24f
                    engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, angle, 166f, glow, 0.30f, 0.30f))
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(angle) * 860f, vy = sin(angle) * 860f,
                            radius = 17f, damage = dmg, fromPlayer = true,
                            colorHex = glow, life = 0.62f, piercing = true, frost = true, crit = true,
                            visualKind = BulletVisualKind.SWORD_WAVE
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 185f, dmg, glow, true)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 210f, glow, 0xFF67E8F9.toInt(), SkillFxTheme.ICE_BLADE, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(12f, cos(engine.playerAimAngle) * 11f, sin(engine.playerAimAngle) * 11f)
                engine.showBannerInternal("幻影闪斩 五重瞬杀！")
            }

            "sk_bullet_storm" -> {
                setActive(5.5f)
                val dmg = (56 * atkMult).toInt()
                for (k in 0 until 12) {
                    val a = k * (PI.toFloat() * 2f / 12f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 680f, vy = sin(a) * 680f,
                            radius = 10f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFFB830.toInt(), life = 1.05f, homing = true, crit = k % 2 == 0,
                            visualKind = BulletVisualKind.HOMING_MISSILE
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 185f, 0xFFFF4D6D.toInt(), 0xFFFFB830.toInt(), SkillFxTheme.BULLET_OVERDRIVE, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(8f)
                engine.showBannerInternal("火力倾泻 12连追踪导弹！")
            }

            "sk_starfall_thunder" -> {
                setActive(1.6f)
                val dmg = (118 * atkMult).toInt()
                var hitCount = 0
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    val d = hypot(enemy.x - engine.playerX, enemy.y - engine.playerY)
                    if (d <= 390f) {
                        val hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX)
                        engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = true, ignite = false, vampiric = false, hitAngle = hitAngle, knockForce = 280f, accentColorHex = 0xFFB366FF.toInt())
                        engine.lightningBolts.add(LightningBoltFx(engine.playerX, engine.playerY, enemy.x, enemy.y, 0xFFB366FF.toInt(), 0.38f))
                        hitCount++
                    }
                }
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, 0f, 275f, 0xFFB366FF.toInt(), 0.38f, 0.38f))
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 310f, 0xFFB366FF.toInt(), 0xFF67E8F9.toInt(), SkillFxTheme.THUNDER_STORM, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(13f)
                engine.showBannerInternal(if (hitCount > 0) "星陨雷狱 雷击 $hitCount 敌！" else "星陨雷狱！")
            }

            "sk_crimson_aegis" -> {
                setActive(5.0f)
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.70f).toInt())
                val removedBullets = clearEnemyBullets(320f)
                val dmg = (84 * atkMult).toInt()
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 245f, dmg, 0xFFFF2E63.toInt(), true)
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, 0f, 245f, 0xFFFF2E63.toInt(), 0.34f, 0.34f))
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 285f, 0xFFFF2E63.toInt(), 0xFFFFB830.toInt(), SkillFxTheme.BLOOD_MOON, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(11f)
                engine.showBannerInternal("猩红庇护 震碎 $removedBullets 弹幕！")
            }

            // --- 4 BUFFED DEFAULT ULTIMATES (22-24s CD, High Impact) ---
            "sk_sword_domain" -> {
                setActive(5.0f)
                engine.invulnTimer = max(engine.invulnTimer, 0.90f)
                val cleared = clearEnemyBullets(360f)
                val dmg = (192 * atkMult).toInt()
                for (k in 0 until 18) {
                    val angle = engine.playerAimAngle + k * (PI.toFloat() * 2f / 18f)
                    engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, angle, 245f, glow, 0.44f, 0.44f))
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(angle) * 26f,
                            y = engine.playerY + sin(angle) * 26f,
                            vx = cos(angle) * 940f,
                            vy = sin(angle) * 940f,
                            radius = 18f,
                            damage = dmg,
                            fromPlayer = true,
                            colorHex = glow,
                            life = 0.85f,
                            piercing = true,
                            frost = true,
                            crit = true,
                            visualKind = BulletVisualKind.SWORD_WAVE
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 290f, (dmg * 1.15f).toInt(), glow, true)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 340f, glow, 0xFF38BDF8.toInt(), SkillFxTheme.ICE_BLADE, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(17f)
                engine.showBannerInternal("剑域裁决！18剑灭阵 清弹$cleared！")
            }

            "sk_orbital_barrage" -> {
                setActive(2.8f)
                val dmg = (210 * atkMult).toInt()
                val spreads = floatArrayOf(-0.64f, -0.48f, -0.32f, -0.16f, 0f, 0.16f, 0.32f, 0.48f, 0.64f)
                val dists = floatArrayOf(180f, 230f, 280f, 215f, 305f, 215f, 280f, 230f, 180f)
                for (i in spreads.indices) {
                    val ang = engine.playerAimAngle + spreads[i]
                    val tx = (engine.playerX + cos(ang) * dists[i]).coerceIn(engine.wallThickness + 28f, engine.worldWidth - engine.wallThickness - 28f)
                    val ty = (engine.playerY + sin(ang) * dists[i]).coerceIn(engine.wallThickness + 28f, engine.worldHeight - engine.wallThickness - 28f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = (tx - engine.playerX) / 0.50f,
                            vy = (ty - engine.playerY) / 0.50f,
                            radius = 17f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFF6B35.toInt(), life = 0.50f, maxLife = 0.50f,
                            ignite = true, crit = true,
                            motionKind = ProjectileMotionKind.LOB_ARC,
                            startX = engine.playerX, startY = engine.playerY,
                            targetX = tx, targetY = ty,
                            explosionRadius = 175f,
                            visualKind = BulletVisualKind.MORTAR_SHELL
                        )
                    )
                }
                for (k in 0 until 8) {
                    val a = k * (PI.toFloat() * 2f / 8f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 650f, vy = sin(a) * 650f,
                            radius = 11f, damage = (dmg * 0.58f).toInt(), fromPlayer = true,
                            colorHex = 0xFFFFD166.toInt(), life = 1.25f, homing = true, ignite = true, crit = true,
                            visualKind = BulletVisualKind.HOMING_MISSILE
                        )
                    )
                }
                engine.applySkillBuffsInternal(zeroManaDur = 2.8f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 330f, 0xFFFF6B35.toInt(), 0xFFFFD166.toInt(), SkillFxTheme.FIRE_NOVA, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(16f, -cos(engine.playerAimAngle) * 12f, -sin(engine.playerAimAngle) * 12f)
                engine.showBannerInternal("轨道炮轰！九连核爆空袭！")
            }

            "sk_blackhole_singularity" -> {
                setActive(2.8f)
                val cx = (engine.playerX + cos(engine.playerAimAngle) * 205f).coerceIn(engine.wallThickness + 44f, engine.worldWidth - engine.wallThickness - 44f)
                val cy = (engine.playerY + sin(engine.playerAimAngle) * 205f).coerceIn(engine.wallThickness + 44f, engine.worldHeight - engine.wallThickness - 44f)
                val dmg = (228 * atkMult).toInt()
                var pulled = 0
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    val dx = cx - enemy.x
                    val dy = cy - enemy.y
                    val dist = hypot(dx, dy)
                    if (dist <= 440f) {
                        if (!enemy.isBoss && dist > 18f) {
                            val nx = (enemy.x + dx * 0.80f).coerceIn(engine.wallThickness + 24f, engine.worldWidth - engine.wallThickness - 24f)
                            val ny = (enemy.y + dy * 0.80f).coerceIn(engine.wallThickness + 24f, engine.worldHeight - engine.wallThickness - 24f)
                            if (!engine.collidesObstacleInternal(nx, ny, enemy.radius)) {
                                enemy.x = nx
                                enemy.y = ny
                            }
                        }
                        engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = true, ignite = false, vampiric = false, hitAngle = atan2(enemy.y - cy, enemy.x - cx), knockForce = 110f, accentColorHex = 0xFFB366FF.toInt())
                        engine.lightningBolts.add(LightningBoltFx(cx, cy, enemy.x, enemy.y, 0xFFE879F9.toInt(), 0.52f))
                        pulled++
                    }
                }
                for (k in 0 until 12) {
                    val a = k * (PI.toFloat() * 2f / 12f)
                    engine.projectiles.add(
                        Projectile(
                            x = cx, y = cy,
                            vx = cos(a) * 760f, vy = sin(a) * 760f,
                            radius = 15f, damage = (dmg * 0.65f).toInt(), fromPlayer = true,
                            colorHex = 0xFFE879F9.toInt(), life = 0.72f, piercing = true, frost = true, crit = true,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                engine.slashArcs.add(SlashArc(cx, cy, 0f, 270f, 0xFFB366FF.toInt(), 0.50f, 0.50f))
                engine.slashArcs.add(SlashArc(cx, cy, PI.toFloat(), 195f, 0xFF00F0FF.toInt(), 0.44f, 0.44f))
                engine.spawnSkillCastVfxInternal(cx, cy, 360f, 0xFFB366FF.toInt(), 0xFF00F0FF.toInt(), SkillFxTheme.VOID_SINGULARITY, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(18f)
                engine.showBannerInternal(if (pulled > 0) "黑洞奇点！引力坍缩 $pulled 敌！" else "黑洞奇点！")
            }

            "sk_blood_moon" -> {
                setActive(4.0f)
                val cleared = clearEnemyBullets(420f)
                val dmg = (205 * atkMult).toInt()
                var hits = 0
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    if (hypot(enemy.x - engine.playerX, enemy.y - engine.playerY) <= 370f) {
                        val hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX)
                        engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = false, ignite = true, vampiric = true, hitAngle = hitAngle, knockForce = 330f, accentColorHex = 0xFFFF2E63.toInt())
                        hits++
                    }
                }
                for (k in 0 until 16) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 16f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 740f, vy = sin(a) * 740f,
                            radius = 19f, damage = (dmg * 0.78f).toInt(), fromPlayer = true,
                            colorHex = 0xFFFF2E63.toInt(), life = 0.72f,
                            piercing = true, ignite = true, vampiric = true, crit = true,
                            visualKind = BulletVisualKind.SWORD_WAVE
                        )
                    )
                }
                val healHp = min(engine.maxHp - engine.hp, 32 + hits * 14)
                if (healHp > 0) engine.hp += healHp
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.50f).toInt())
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle, 340f, 0xFFFF2E63.toInt(), 0.46f, 0.46f))
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle + PI.toFloat(), 265f, 0xFFFFB830.toInt(), 0.40f, 0.40f))
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 360f, 0xFFFF2E63.toInt(), 0xFFFFB830.toInt(), SkillFxTheme.BLOOD_MOON, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(17f)
                engine.showBannerInternal("血月降临！清弹$cleared 血量+$healHp！")
            }

            // --- 6 ORIGINAL UNIVERSAL SKILL BOOKS ---
            "sk_astral_blades" -> {
                setActive(2.2f)
                val dmg = (92 * atkMult).toInt()
                for (k in 0 until 14) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 14f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(a) * 30f, y = engine.playerY + sin(a) * 30f,
                            vx = cos(a) * 760f, vy = sin(a) * 760f,
                            radius = 12f, damage = dmg, fromPlayer = true,
                            colorHex = accent, life = 1.15f, piercing = true, homing = true, frost = true, crit = true,
                            visualKind = BulletVisualKind.SWORD_WAVE
                        )
                    )
                }
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle, 210f, accent, 0.34f, 0.34f))
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 240f, accent, 0xFFE0F2FE.toInt(), SkillFxTheme.ICE_BLADE, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(12f)
                engine.showBannerInternal("万剑归宗 14剑齐发！")
            }

            "sk_dragon_breath" -> {
                setActive(2.0f)
                val dmg = (108 * atkMult).toInt()
                for (i in -5..5) {
                    val a = engine.playerAimAngle + i * 0.095f
                    val spd = 740f + (5 - kotlin.math.abs(i)) * 45f
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * spd, vy = sin(a) * spd,
                            radius = 16f, damage = dmg, fromPlayer = true,
                            colorHex = if (i % 2 == 0) 0xFFFF6B35.toInt() else 0xFFFFB830.toInt(),
                            life = 0.85f, piercing = true, ignite = true, crit = true,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle, 250f, 0xFFFF6B35.toInt(), 0.38f, 0.38f))
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 265f, 0xFFFF6B35.toInt(), 0xFFFFD166.toInt(), SkillFxTheme.FIRE_NOVA, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(13f, -cos(engine.playerAimAngle) * 10f, -sin(engine.playerAimAngle) * 10f)
                engine.showBannerInternal("赤龙吐息 焚灭前方！")
            }

            "sk_thunder_emperor" -> {
                setActive(3.5f)
                val dmg = (146 * atkMult).toInt()
                var hitCount = 0
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    engine.applyDamageToEnemyInternal(
                        enemy = enemy, dmg = dmg, isCrit = true, frost = false, ignite = false, vampiric = false,
                        hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX), knockForce = 240f, accentColorHex = 0xFFC084FC.toInt()
                    )
                    engine.lightningBolts.add(LightningBoltFx(enemy.x, enemy.y - 260f, enemy.x, enemy.y, 0xFFC084FC.toInt(), 0.45f))
                    hitCount++
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 340f, 0xFFC084FC.toInt(), 0xFF38BDF8.toInt(), SkillFxTheme.THUNDER_STORM, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(15f)
                engine.showBannerInternal("九霄神雷 天罚轰击 $hitCount 敌！")
            }

            "sk_time_fracture" -> {
                setActive(3.2f)
                engine.invulnTimer = max(engine.invulnTimer, 1.1f)
                engine.shield = engine.maxShield
                val cleared = clearEnemyBullets()
                val dmg = (165 * atkMult).toInt()
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    if (hypot(enemy.x - engine.playerX, enemy.y - engine.playerY) <= 420f) {
                        enemy.slowTimer = max(enemy.slowTimer, 4.0f)
                        engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = true, ignite = false, vampiric = false, hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX), knockForce = 120f, accentColorHex = 0xFF00F0FF.toInt())
                    }
                }
                for (k in 0 until 6) {
                    engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, k * (PI.toFloat() / 3f), 280f, 0xFF00F0FF.toInt(), 0.44f, 0.44f))
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 360f, 0xFF00F0FF.toInt(), 0xFFC084FC.toInt(), SkillFxTheme.TIME_FRACTURE, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(15f)
                engine.showBannerInternal("时停裂界 清除 $cleared 弹幕并回满护盾！")
            }

            "sk_phoenix_nova" -> {
                setActive(4.2f)
                val cleared = clearEnemyBullets()
                val heal = (engine.maxHp * 0.45f).toInt().coerceAtLeast(35)
                engine.hp = min(engine.maxHp, engine.hp + heal)
                val dmg = (210 * atkMult).toInt()
                for (k in 0 until 24) {
                    val a = k * (PI.toFloat() * 2f / 24f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 740f, vy = sin(a) * 740f,
                            radius = 16f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFFB830.toInt(), life = 1.0f,
                            piercing = k % 2 == 0, homing = k % 2 == 1, ignite = true, crit = true,
                            visualKind = if (k % 2 == 0) BulletVisualKind.CRYSTAL_ARROW else BulletVisualKind.HOMING_MISSILE
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 340f, (dmg * 1.1f).toInt(), 0xFFFFB830.toInt(), true)
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, 0f, 320f, 0xFFFFB830.toInt(), 0.48f, 0.48f))
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 390f, 0xFFFFB830.toInt(), 0xFFFF6B35.toInt(), SkillFxTheme.FIRE_NOVA, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(17f)
                engine.showBannerInternal("炽凰涅槃！清弹$cleared 血量+$heal！")
            }

            "sk_void_cataclysm" -> {
                setActive(4.5f)
                engine.invulnTimer = max(engine.invulnTimer, 1.5f)
                clearEnemyBullets()
                val cx = (engine.playerX + cos(engine.playerAimAngle) * 160f)
                    .coerceIn(engine.wallThickness + 44f, engine.worldWidth - engine.wallThickness - 44f)
                val cy = (engine.playerY + sin(engine.playerAimAngle) * 160f)
                    .coerceIn(engine.wallThickness + 44f, engine.worldHeight - engine.wallThickness - 44f)
                val dmg = (360 * atkMult).toInt()
                var victims = 0
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    if (!enemy.isBoss) {
                        val nx = (enemy.x + (cx - enemy.x) * 0.78f).coerceIn(engine.wallThickness + 24f, engine.worldWidth - engine.wallThickness - 24f)
                        val ny = (enemy.y + (cy - enemy.y) * 0.78f).coerceIn(engine.wallThickness + 24f, engine.worldHeight - engine.wallThickness - 24f)
                        if (!engine.collidesObstacleInternal(nx, ny, enemy.radius)) {
                            enemy.x = nx
                            enemy.y = ny
                        }
                    }
                    engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = true, ignite = true, vampiric = true, hitAngle = atan2(enemy.y - cy, enemy.x - cx), knockForce = 350f, accentColorHex = 0xFFFF2E63.toInt())
                    engine.lightningBolts.add(LightningBoltFx(cx, cy, enemy.x, enemy.y, 0xFFFF2E63.toInt(), 0.56f))
                    victims++
                }
                for (k in 0 until 18) {
                    val a = k * (PI.toFloat() * 2f / 18f)
                    engine.projectiles.add(
                        Projectile(
                            x = cx, y = cy,
                            vx = cos(a) * 860f, vy = sin(a) * 860f,
                            radius = 20f, damage = (dmg * 0.65f).toInt(), fromPlayer = true,
                            colorHex = 0xFFFF2E63.toInt(), life = 0.85f,
                            piercing = true, ignite = true, crit = true,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                engine.slashArcs.add(SlashArc(cx, cy, 0f, 360f, 0xFFFF2E63.toInt(), 0.54f, 0.54f))
                engine.slashArcs.add(SlashArc(cx, cy, PI.toFloat(), 270f, 0xFFFFB830.toInt(), 0.48f, 0.48f))
                engine.spawnSkillCastVfxInternal(cx, cy, 420f, 0xFFFF2E63.toInt(), 0xFFFFD166.toInt(), SkillFxTheme.VOID_SINGULARITY, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(20f)
                engine.showBannerInternal("终焉星爆！湮灭 $victims 敌！")
            }

            // --- 12 NEW UNIVERSAL SKILL BOOKS ---
            "sk_uni_battle_cry" -> {
                setActive(6.0f)
                val dmg = (55 * atkMult).toInt()
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 210f, dmg, accent, false)
                engine.applySkillBuffsInternal(atkDur = 6.0f, atkPct = 0.28f, fireRateDur = 6.0f, fireRatePct = 0.20f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 225f, accent, 0xFFFFD166.toInt(), SkillFxTheme.FIRE_NOVA, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(9f)
                engine.showBannerInternal("战吼沸腾！攻击力+28% 攻击速度+20%(6.0秒)")
            }

            "sk_uni_wind_veil" -> {
                setActive(6.0f)
                val cleared = clearEnemyBullets(220f)
                engine.applySkillBuffsInternal(moveDur = 6.0f, movePct = 0.32f, fireRateDur = 6.0f, fireRatePct = 0.25f)
                engine.resetDashCooldownInternal()
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 225f, accent, 0xFF67E8F9.toInt(), SkillFxTheme.TIME_FRACTURE, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(6f)
                engine.showBannerInternal("疾风迅影！移速+32% 攻速+25% 清弹$cleared 重置闪避")
            }

            "sk_uni_mana_bloom" -> {
                setActive(2.5f)
                val gained = engine.restoreManaInternal(75)
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.25f).toInt())
                engine.reduceOtherSkillCooldownInternal(isSlot2, 2.5f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 200f, accent, 0xFFC084FC.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("星泉回涌！蓝量+$gained 护盾+25% 另槽冷却-2.5秒")
            }

            "sk_uni_vital_spring" -> {
                setActive(2.5f)
                val cleared = clearEnemyBullets(260f)
                val healHp = min(engine.maxHp - engine.hp, (engine.maxHp * 0.28f).toInt().coerceAtLeast(25))
                engine.hp += healHp
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.35f).toInt())
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 260f, accent, 0xFFA7F3D0.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("生命祈愿！血量+$healHp 护盾+35% 清弹$cleared")
            }

            "sk_uni_hawk_eye" -> {
                setActive(6.5f)
                engine.applySkillBuffsInternal(critDur = 6.5f, critPct = 0.32f, critDmgDur = 6.5f, critDmgPct = 0.45f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 210f, accent, 0xFFFF4D6D.toInt(), SkillFxTheme.BULLET_OVERDRIVE, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("鹰眼超频！暴击率+32% 暴击伤害+45%(6.5秒)")
            }

            "sk_uni_vuln_mark" -> {
                setActive(6.0f)
                val dmg = (88 * atkMult).toInt()
                for (k in 0 until 8) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 8f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 700f, vy = sin(a) * 700f,
                            radius = 12f, damage = dmg, fromPlayer = true,
                            colorHex = accent, life = 1.15f, homing = true, crit = k % 2 == 0,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                val marked = engine.applyEnemyVulnerabilityInternal(420f, 0.32f, 6.0f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 320f, accent, 0xFFFF4D6D.toInt(), SkillFxTheme.VOID_SINGULARITY, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("裂甲标记！$marked 名敌人易伤+32%(6.0秒)")
            }

            "sk_uni_sanctuary_domain" -> {
                setActive(8.0f)
                val cleared = clearEnemyBullets()
                val heal = min(engine.maxHp - engine.hp, (engine.maxHp * 0.40f).toInt().coerceAtLeast(35))
                engine.hp += heal
                engine.shield = engine.maxShield
                engine.applySkillBuffsInternal(drDur = 8.0f, drPct = 0.35f, moveDur = 8.0f, movePct = 0.22f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 380f, accent, 0xFFA7F3D0.toInt(), SkillFxTheme.TIME_FRACTURE, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(14f)
                engine.showBannerInternal("星辉圣域！清弹$cleared 血量+$heal 满盾 减伤35%")
            }

            "sk_uni_tri_element_aura" -> {
                setActive(8.0f)
                engine.applySkillBuffsInternal(atkDur = 8.0f, atkPct = 0.25f, triElemDur = 8.0f)
                val dmg = (135 * atkMult).toInt()
                for (k in 0 until 12) {
                    val a = k * (PI.toFloat() * 2f / 12f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 760f, vy = sin(a) * 760f,
                            radius = 15f, damage = dmg, fromPlayer = true,
                            colorHex = when (k % 3) { 0 -> 0xFF67E8F9.toInt(); 1 -> 0xFFFF7A45.toInt(); else -> 0xFFC084FC.toInt() },
                            life = 1.0f, piercing = true, frost = true, ignite = true, chainLightning = true, crit = true,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 350f, accent, 0xFF67E8F9.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(15f)
                engine.showBannerInternal("三元圣歌！冰火雷附魔 攻击力+25%(8.0秒)")
            }

            "sk_uni_god_mode_burst" -> {
                setActive(7.5f)
                val cleared = clearEnemyBullets(360f)
                engine.applySkillBuffsInternal(
                    atkDur = 7.5f, atkPct = 0.40f,
                    critDur = 7.5f, critPct = 0.35f,
                    critDmgDur = 7.5f, critDmgPct = 0.55f,
                    fireRateDur = 7.5f, fireRatePct = 0.35f,
                    zeroManaDur = 7.5f
                )
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 380f, accent, 0xFFFF4D6D.toInt(), SkillFxTheme.BULLET_OVERDRIVE, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(16f)
                engine.showBannerInternal("神格解放！清弹$cleared 全属性极限暴走7.5秒")
            }

            "sk_uni_genesis_pulse" -> {
                setActive(5.0f)
                val cleared = clearEnemyBullets()
                val mana = engine.restoreManaInternal(100)
                val heal = min(engine.maxHp - engine.hp, (engine.maxHp * 0.35f).toInt().coerceAtLeast(30))
                engine.hp += heal
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.70f).toInt())
                engine.skillCooldown = 0f
                engine.resetDashCooldownInternal()
                engine.applyEnemyVulnerabilityInternal(380f, 0.25f, 5.0f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 390f, accent, 0xFF38BDF8.toInt(), SkillFxTheme.TIME_FRACTURE, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(15f)
                engine.showBannerInternal("创世律动！清弹$cleared 蓝+$mana 血+$heal 重置槽1与闪避")
            }

            "sk_uni_mirror_barrage" -> {
                setActive(3.5f)
                val dmg = (175 * atkMult).toInt()
                for (k in 0 until 28) {
                    val a = k * (PI.toFloat() * 2f / 28f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * (720f + (k % 2) * 140f), vy = sin(a) * (720f + (k % 2) * 140f),
                            radius = 15f, damage = dmg, fromPlayer = true,
                            colorHex = if (k % 2 == 0) 0xFF67E8F9.toInt() else 0xFFFF4D6D.toInt(),
                            life = 1.1f, piercing = k % 2 == 0, homing = k % 2 == 1,
                            frost = true, ignite = true, crit = true,
                            visualKind = if (k % 2 == 0) BulletVisualKind.SWORD_WAVE else BulletVisualKind.HOMING_MISSILE
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 380f, accent, 0xFF67E8F9.toInt(), SkillFxTheme.FIRE_NOVA, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(17f)
                engine.showBannerInternal("万象弹幕！28道元素融化星弹齐射")
            }

            "sk_uni_aegis_reflect" -> {
                setActive(7.0f)
                val cleared = clearEnemyBullets(360f)
                engine.shield = engine.maxShield
                engine.applySkillBuffsInternal(drDur = 7.0f, drPct = 0.40f, reflectDur = 7.0f, reflectDmg = (160 * atkMult).toInt())
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 330f, accent, 0xFF38BDF8.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(14f)
                engine.showBannerInternal("反伤星环！满盾 清弹$cleared 减伤40% 受击反震")
            }

            // --- 8 ORIGINAL HERO-EXCLUSIVE SKILL BOOKS ---
            "sk_iceya_glacial_rift" -> {
                setActive(0.85f)
                engine.invulnTimer = max(engine.invulnTimer, 0.90f)
                engine.dashDirX = cos(engine.playerAimAngle)
                engine.dashDirY = sin(engine.playerAimAngle)
                engine.dashActiveTimer = 0.28f
                val dmg = (145 * atkMult).toInt()
                for (i in -4..4) {
                    val a = engine.playerAimAngle + i * 0.16f
                    engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, a, 200f, 0xFF38BDF8.toInt(), 0.36f, 0.36f))
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 900f, vy = sin(a) * 900f,
                            radius = 16f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFF67E8F9.toInt(), life = 0.78f, piercing = true, frost = true, crit = true,
                            visualKind = BulletVisualKind.SWORD_WAVE
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 240f, dmg, 0xFF38BDF8.toInt(), true)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 260f, 0xFF38BDF8.toInt(), 0xFFE0F2FE.toInt(), SkillFxTheme.ICE_BLADE, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(14f)
                engine.showBannerInternal("极冰次元斩！九刃冰裂！")
            }

            "sk_iceya_absolute_zero" -> {
                setActive(4.5f)
                engine.invulnTimer = max(engine.invulnTimer, 1.6f)
                val cleared = clearEnemyBullets()
                val dmg = (330 * atkMult).toInt()
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    enemy.slowTimer = max(enemy.slowTimer, 5.5f)
                    engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = true, ignite = false, vampiric = false, hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX), knockForce = 220f, accentColorHex = 0xFF67E8F9.toInt())
                    engine.lightningBolts.add(LightningBoltFx(engine.playerX, engine.playerY, enemy.x, enemy.y, 0xFF67E8F9.toInt(), 0.50f))
                }
                for (k in 0 until 20) {
                    val a = k * (PI.toFloat() * 2f / 20f)
                    engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, a, 320f, 0xFF67E8F9.toInt(), 0.52f, 0.52f))
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(a) * 28f, y = engine.playerY + sin(a) * 28f,
                            vx = cos(a) * 940f, vy = sin(a) * 940f,
                            radius = 18f, damage = (dmg * 0.7f).toInt(), fromPlayer = true,
                            colorHex = 0xFFBAE6FD.toInt(), life = 0.92f, piercing = true, frost = true, crit = true,
                            visualKind = BulletVisualKind.CRYSTAL_ARROW
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 410f, 0xFF67E8F9.toInt(), 0xFFFFFFFF.toInt(), SkillFxTheme.ICE_BLADE, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(19f)
                engine.showBannerInternal("霜月零度绝界！全屏冰封 清弹$cleared！")
            }

            "sk_lumina_drone_array" -> {
                setActive(6.0f)
                val dmg = (96 * atkMult).toInt()
                for (k in 0 until 14) {
                    val a = k * (PI.toFloat() * 2f / 14f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 760f, vy = sin(a) * 760f,
                            radius = 12f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFF7A45.toInt(), life = 1.25f, homing = true, ignite = k % 2 == 0, crit = true,
                            visualKind = BulletVisualKind.HOMING_MISSILE
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 240f, 0xFFFF7A45.toInt(), 0xFFFFD166.toInt(), SkillFxTheme.BULLET_OVERDRIVE, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(11f)
                engine.showBannerInternal("相位浮游炮阵！14连激光齐射！")
            }

            "sk_lumina_supernova_strike" -> {
                setActive(6.0f)
                val cleared = clearEnemyBullets()
                val dmg = (310 * atkMult).toInt()
                for (i in 0 until 10) {
                    val ang = engine.playerAimAngle + (i - 4.5f) * 0.24f
                    val dist = 160f + (i % 3) * 85f
                    val tx = (engine.playerX + cos(ang) * dist).coerceIn(engine.wallThickness + 30f, engine.worldWidth - engine.wallThickness - 30f)
                    val ty = (engine.playerY + sin(ang) * dist).coerceIn(engine.wallThickness + 30f, engine.worldHeight - engine.wallThickness - 30f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = (tx - engine.playerX) / 0.48f, vy = (ty - engine.playerY) / 0.48f,
                            radius = 20f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFFB830.toInt(), life = 0.48f, maxLife = 0.48f,
                            ignite = true, crit = true,
                            motionKind = ProjectileMotionKind.LOB_ARC,
                            startX = engine.playerX, startY = engine.playerY,
                            targetX = tx, targetY = ty,
                            explosionRadius = 195f,
                            visualKind = BulletVisualKind.MORTAR_SHELL
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 410f, 0xFFFFB830.toInt(), 0xFFFF4D6D.toInt(), SkillFxTheme.FIRE_NOVA, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(20f)
                engine.showBannerInternal("超新星轨道天罚！十连核爆 清弹$cleared！")
            }

            "sk_nova_astral_matrix" -> {
                setActive(2.4f)
                val dmg = (152 * atkMult).toInt()
                for (k in 0 until 12) {
                    val a = k * (PI.toFloat() * 2f / 12f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 740f, vy = sin(a) * 740f,
                            radius = 13f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFC084FC.toInt(), life = 1.05f, homing = true, frost = true, crit = true,
                            visualKind = BulletVisualKind.LIGHTNING_SPEAR
                        )
                    )
                }
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    if (hypot(enemy.x - engine.playerX, enemy.y - engine.playerY) <= 420f) {
                        engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = true, ignite = false, vampiric = false, hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX), knockForce = 200f, accentColorHex = 0xFFC084FC.toInt())
                        engine.lightningBolts.add(LightningBoltFx(engine.playerX, engine.playerY, enemy.x, enemy.y, 0xFFE879F9.toInt(), 0.42f))
                    }
                }
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.35f).toInt())
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 290f, 0xFFC084FC.toInt(), 0xFF67E8F9.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(14f)
                engine.showBannerInternal("星辰脉冲矩阵！星盾护体！")
            }

            "sk_nova_akashic_galaxy" -> {
                setActive(4.5f)
                engine.invulnTimer = max(engine.invulnTimer, 1.5f)
                val cleared = clearEnemyBullets()
                engine.shield = engine.maxShield
                val cx = engine.playerX
                val cy = engine.playerY
                val dmg = (340 * atkMult).toInt()
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    if (!enemy.isBoss) {
                        val nx = (enemy.x + (cx - enemy.x) * 0.55f).coerceIn(engine.wallThickness + 24f, engine.worldWidth - engine.wallThickness - 24f)
                        val ny = (enemy.y + (cy - enemy.y) * 0.55f).coerceIn(engine.wallThickness + 24f, engine.worldHeight - engine.wallThickness - 24f)
                        if (!engine.collidesObstacleInternal(nx, ny, enemy.radius)) {
                            enemy.x = nx
                            enemy.y = ny
                        }
                    }
                    engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = true, ignite = true, vampiric = false, hitAngle = atan2(enemy.y - cy, enemy.x - cx), knockForce = 220f, accentColorHex = 0xFFE879F9.toInt())
                    engine.lightningBolts.add(LightningBoltFx(enemy.x, enemy.y - 280f, enemy.x, enemy.y, 0xFFE879F9.toInt(), 0.55f))
                }
                for (k in 0 until 22) {
                    val a = k * (PI.toFloat() * 2f / 22f)
                    engine.projectiles.add(
                        Projectile(
                            x = cx, y = cy,
                            vx = cos(a) * 800f, vy = sin(a) * 800f,
                            radius = 16f, damage = (dmg * 0.65f).toInt(), fromPlayer = true,
                            colorHex = 0xFFE879F9.toInt(), life = 1.0f, piercing = true, homing = k % 2 == 0, frost = true, crit = true,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                engine.slashArcs.add(SlashArc(cx, cy, 0f, 360f, 0xFFE879F9.toInt(), 0.55f, 0.55f))
                engine.spawnSkillCastVfxInternal(cx, cy, 430f, 0xFFE879F9.toInt(), 0xFF67E8F9.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(20f)
                engine.showBannerInternal("阿卡西终焉星河！清弹$cleared 满盾！")
            }

            "sk_lilith_crimson_thorns" -> {
                setActive(4.5f)
                val cleared = clearEnemyBullets(350f)
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.55f).toInt())
                val dmg = (142 * atkMult).toInt()
                for (k in 0 until 10) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 10f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 760f, vy = sin(a) * 760f,
                            radius = 16f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFF2E63.toInt(), life = 0.78f,
                            piercing = true, ignite = true, vampiric = true, crit = true,
                            visualKind = BulletVisualKind.SWORD_WAVE
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 285f, dmg, 0xFFFF2E63.toInt(), true)
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle, 265f, 0xFFFF2E63.toInt(), 0.38f, 0.38f))
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 305f, 0xFFFF2E63.toInt(), 0xFFFFB830.toInt(), SkillFxTheme.BLOOD_MOON, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(13f)
                engine.showBannerInternal("绯红荆棘收割！震碎 $cleared 弹幕！")
            }

            "sk_lilith_eternal_requiem" -> {
                setActive(5.0f)
                engine.invulnTimer = max(engine.invulnTimer, 1.4f)
                val cleared = clearEnemyBullets()
                val heal = (engine.maxHp * 0.45f).toInt().coerceAtLeast(40)
                engine.hp = min(engine.maxHp, engine.hp + heal)
                engine.shield = engine.maxShield
                val dmg = (335 * atkMult).toInt()
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = false, ignite = true, vampiric = true, hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX), knockForce = 300f, accentColorHex = 0xFFFF1E56.toInt())
                    engine.lightningBolts.add(LightningBoltFx(engine.playerX, engine.playerY, enemy.x, enemy.y, 0xFFFF1E56.toInt(), 0.50f))
                }
                for (k in 0 until 20) {
                    val a = k * (PI.toFloat() * 2f / 20f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 800f, vy = sin(a) * 800f,
                            radius = 20f, damage = (dmg * 0.72f).toInt(), fromPlayer = true,
                            colorHex = 0xFFFF1E56.toInt(), life = 0.85f,
                            piercing = true, ignite = true, vampiric = true, crit = true,
                            visualKind = BulletVisualKind.SWORD_WAVE
                        )
                    )
                }
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, 0f, 360f, 0xFFFF1E56.toInt(), 0.52f, 0.52f))
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, PI.toFloat(), 280f, 0xFFFFB830.toInt(), 0.46f, 0.46f))
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 420f, 0xFFFF1E56.toInt(), 0xFFFFB830.toInt(), SkillFxTheme.BLOOD_MOON, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(20f)
                engine.showBannerInternal("永夜血月葬歌！清弹$cleared 血量+$heal 满盾！")
            }

            // --- 8 NEW HERO-EXCLUSIVE SKILL BOOKS ---
            "sk_iceya_frost_focus" -> {
                setActive(6.5f)
                val cleared = clearEnemyBullets(240f)
                engine.applySkillBuffsInternal(critDur = 6.5f, critPct = 0.38f, critDmgDur = 6.5f, critDmgPct = 0.40f, moveDur = 6.5f, movePct = 0.22f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 240f, accent, 0xFFE0F2FE.toInt(), SkillFxTheme.ICE_BLADE, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("冰心剑意！暴击+38% 暴伤+40% 移速+22% 清弹$cleared")
            }

            "sk_iceya_mirror_blossom" -> {
                setActive(7.0f)
                clearEnemyBullets()
                engine.shield = engine.maxShield
                engine.invulnTimer = max(engine.invulnTimer, 1.8f)
                engine.applySkillBuffsInternal(atkDur = 7.0f, atkPct = 0.32f, critDur = 7.0f, critPct = 0.30f)
                engine.applyEnemySlowRadiusInternal(420f, 4.5f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 390f, accent, 0xFFFFFFFF.toInt(), SkillFxTheme.ICE_BLADE, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(15f)
                engine.showBannerInternal("镜花水月界！无敌1.8秒 满盾 攻击+32% 暴击+30%")
            }

            "sk_lumina_ammo_overdrive" -> {
                setActive(6.0f)
                val gained = engine.restoreManaInternal(65)
                engine.applySkillBuffsInternal(zeroManaDur = 6.0f, fireRateDur = 6.0f, fireRatePct = 0.45f, atkDur = 6.0f, atkPct = 0.20f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 240f, accent, 0xFFFF4D6D.toInt(), SkillFxTheme.BULLET_OVERDRIVE, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("弹药精炼炉！蓝量+$gained 零耗蓝+攻速45%+弹体+1")
            }

            "sk_lumina_fortress_protocol" -> {
                setActive(7.5f)
                val cleared = clearEnemyBullets(380f)
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.85f).toInt())
                engine.applySkillBuffsInternal(drDur = 7.5f, drPct = 0.30f, fireRateDur = 7.5f, fireRatePct = 0.55f, zeroManaDur = 7.5f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 360f, accent, 0xFFFFD166.toInt(), SkillFxTheme.BULLET_OVERDRIVE, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(14f)
                engine.showBannerInternal("天盾火力协议！回盾85% 清弹$cleared 减伤30%+攻速55%")
            }

            "sk_nova_mana_well" -> {
                setActive(3.5f)
                val gained = engine.restoreManaInternal(85)
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.35f).toInt())
                engine.reduceOtherSkillCooldownInternal(isSlot2, 3.0f)
                val marked = engine.applyEnemyVulnerabilityInternal(320f, 0.22f, 5.0f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 260f, accent, 0xFF67E8F9.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("星界灵泉！蓝+$gained 盾+35% 冷却-3.0秒 易伤$marked 敌")
            }

            "sk_nova_star_blessing" -> {
                setActive(8.0f)
                clearEnemyBullets()
                engine.shield = engine.maxShield
                val heal = min(engine.maxHp - engine.hp, (engine.maxHp * 0.35f).toInt().coerceAtLeast(30))
                engine.hp += heal
                engine.applySkillBuffsInternal(triElemDur = 8.0f, critDmgDur = 8.0f, critDmgPct = 0.50f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 400f, accent, 0xFFFFD166.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(15f)
                engine.showBannerInternal("星穹加护！满盾 血+$heal 三元附魔+暴伤50%(8秒)")
            }

            "sk_lilith_blood_pact" -> {
                setActive(6.5f)
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.20f).toInt())
                engine.applySkillBuffsInternal(atkDur = 6.5f, atkPct = 0.35f, critDur = 6.5f, critPct = 0.25f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 240f, accent, 0xFFFFB830.toInt(), SkillFxTheme.BLOOD_MOON, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("血契狂热！攻击+35% 暴击+25% 强效吸血(6.5秒)")
            }

            "sk_lilith_crimson_sanctuary" -> {
                setActive(7.0f)
                clearEnemyBullets()
                val heal = min(engine.maxHp - engine.hp, (engine.maxHp * 0.50f).toInt().coerceAtLeast(40))
                engine.hp += heal
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.60f).toInt())
                engine.applyEnemyVulnerabilityInternal(Float.MAX_VALUE, 0.30f, 6.0f)
                engine.applyEnemyBurnAllInternal(6.0f)
                engine.applySkillBuffsInternal(drDur = 7.0f, drPct = 0.30f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 410f, accent, 0xFFFFB830.toInt(), SkillFxTheme.BLOOD_MOON, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(16f)
                engine.showBannerInternal("绯月挽歌界！血+$heal 盾+60% 全屏易伤灼烧 减伤30%")
            }

            // --- 6 TALENT TREE MILESTONE EXCLUSIVE SKILLS ---
            "sk_tree_crimson_execution" -> {
                setActive(2.0f)
                val baseDmg = (175 * atkMult).toInt()
                for (i in -3..4) {
                    val a = engine.playerAimAngle + (i - 0.5f) * 0.14f
                    engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, a, 220f, accent, 0.34f, 0.34f))
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 900f, vy = sin(a) * 900f,
                            radius = 17f, damage = baseDmg, fromPlayer = true,
                            colorHex = accent, life = 0.80f, piercing = true, executioner = true, crit = true,
                            visualKind = BulletVisualKind.SWORD_WAVE
                        )
                    )
                }
                engine.applyExecuteDamageInRadiusInternal(engine.playerX, engine.playerY, 260f, baseDmg, 0.45f, 0.50f, accent)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 270f, accent, 0xFFFFD166.toInt(), SkillFxTheme.BLOOD_MOON, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(15f)
                engine.showBannerInternal("天谴绝杀斩！低血目标额外+50%斩杀伤害")
            }

            "sk_tree_supercrit_annihilation" -> {
                setActive(6.5f)
                engine.applySkillBuffsInternal(critDur = 6.5f, critPct = 0.45f, critDmgDur = 6.5f, critDmgPct = 0.60f)
                val beamDmg = (280 * atkMult).toInt()
                for (i in 0 until 6) {
                    val a = engine.playerAimAngle + (i - 2.5f) * 0.13f
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(a) * 24f, y = engine.playerY + sin(a) * 24f,
                            vx = cos(a) * 1080f, vy = sin(a) * 1080f,
                            radius = 16f, damage = (beamDmg * 1.45f).toInt(), fromPlayer = true,
                            colorHex = accent, life = 0.85f, piercing = true, isLaser = true, crit = true,
                            overcritTier = 1, visualKind = BulletVisualKind.RAIL_LANCE
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 400f, accent, 0xFFFF4D6D.toInt(), SkillFxTheme.BULLET_OVERDRIVE, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(20f)
                engine.showBannerInternal("极暴灭世炮！6道超暴击贯穿光束 暴击+45% 暴伤+60%")
            }

            "sk_tree_iron_bastion" -> {
                setActive(5.5f)
                val cleared = clearEnemyBullets(340f)
                engine.shield = engine.maxShield
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 260f, (120 * atkMult).toInt(), accent, false)
                engine.applySkillBuffsInternal(drDur = 5.5f, drPct = 0.35f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 285f, accent, 0xFF38BDF8.toInt(), SkillFxTheme.TIME_FRACTURE, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(11f)
                engine.showBannerInternal("不朽壁垒波！满盾 清弹$cleared 减伤35%(5.5秒)")
            }

            "sk_tree_immortal_revival" -> {
                setActive(8.0f)
                clearEnemyBullets()
                engine.invulnTimer = max(engine.invulnTimer, 2.0f)
                val heal = min(engine.maxHp - engine.hp, (engine.maxHp * 0.55f).toInt().coerceAtLeast(45))
                engine.hp += heal
                engine.shield = engine.maxShield
                engine.applySkillBuffsInternal(drDur = 8.0f, drPct = 0.40f, reflectDur = 8.0f, reflectDmg = (180 * atkMult).toInt())
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 410f, accent, 0xFFFFD166.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(18f)
                engine.showBannerInternal("不灭圣魂降临！无敌2秒 血+$heal 满盾 减伤40% 反震")
            }

            "sk_tree_arcane_conduit" -> {
                setActive(3.0f)
                val gained = engine.restoreManaInternal(80)
                engine.reduceOtherSkillCooldownInternal(isSlot2, 4.0f)
                val dmg = (132 * atkMult).toInt()
                for (k in 0 until 12) {
                    val a = k * (PI.toFloat() * 2f / 12f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 740f, vy = sin(a) * 740f,
                            radius = 12f, damage = dmg, fromPlayer = true,
                            colorHex = accent, life = 1.25f, homing = true, crit = k % 2 == 0,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 310f, accent, 0xFF38BDF8.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("星穹导能阵！蓝+$gained 另槽冷却-4.0秒 12星弹齐射")
            }

            "sk_tree_astral_omni_storm" -> {
                setActive(7.0f)
                clearEnemyBullets()
                engine.applyEnemyVulnerabilityInternal(Float.MAX_VALUE, 0.30f, 6.0f)
                engine.applySkillBuffsInternal(atkDur = 7.0f, atkPct = 0.30f, zeroManaDur = 7.0f)
                val dmg = (220 * atkMult).toInt()
                for (k in 0 until 24) {
                    val a = k * (PI.toFloat() * 2f / 24f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 820f, vy = sin(a) * 820f,
                            radius = 17f, damage = dmg, fromPlayer = true,
                            colorHex = when (k % 3) { 0 -> 0xFF67E8F9.toInt(); 1 -> 0xFFFF6B35.toInt(); else -> 0xFFE879F9.toInt() },
                            life = 1.0f, piercing = true, frost = true, ignite = true, chainLightning = true, crit = true,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 430f, accent, 0xFF67E8F9.toInt(), SkillFxTheme.VOID_SINGULARITY, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(20f)
                engine.showBannerInternal("万象星穹风暴！24道三元星爆 全屏易伤30% 攻击+30%")
            }

            // --- v1.4 KUROHA & SERAPHINA SIGNATURE + EXCLUSIVE SKILLS ---
            "sk_kuroha_shadow_step" -> {
                setActive(0.8f)
                engine.invulnTimer = max(engine.invulnTimer, 0.65f)
                engine.dashDirX = cos(engine.playerAimAngle)
                engine.dashDirY = sin(engine.playerAimAngle)
                engine.dashActiveTimer = 0.22f
                val dmg = (94 * atkMult).toInt()
                for (i in -3..3) {
                    val a = engine.playerAimAngle + i * 0.14f
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 860f, vy = sin(a) * 860f,
                            radius = 12f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFC084FC.toInt(), life = 0.72f, piercing = true,
                            chainLightning = true, crit = i == 0,
                            visualKind = BulletVisualKind.SHURIKEN_STAR,
                            signatureTag = SignatureSpecialTag.KUROHA_THUNDER_KUNAI
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 210f, (108 * atkMult).toInt(), 0xFFC084FC.toInt(), true)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 230f, 0xFFC084FC.toInt(), 0xFFFF88B8.toInt(), SkillFxTheme.THUNDER_STORM, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(11f)
                engine.showBannerInternal("影袭雷闪！7枚雷苦无突袭")
            }

            "sk_kuroha_raijin_dance" -> {
                setActive(5.0f)
                engine.invulnTimer = max(engine.invulnTimer, 0.95f)
                val cleared = clearEnemyBullets(360f)
                val dmg = (178 * atkMult).toInt()
                for (k in 0 until 20) {
                    val a = k * (PI.toFloat() * 2f / 20f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(a) * 22f, y = engine.playerY + sin(a) * 22f,
                            vx = cos(a) * 840f, vy = sin(a) * 840f,
                            radius = 13f, damage = dmg, fromPlayer = true,
                            colorHex = if (k % 2 == 0) 0xFFE879F9.toInt() else 0xFF38BDF8.toInt(),
                            life = 1.05f, piercing = true, chainLightning = true, crit = true,
                            motionKind = ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 1,
                            visualKind = BulletVisualKind.SHURIKEN_STAR,
                            signatureTag = SignatureSpecialTag.KUROHA_THUNDER_KUNAI
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 320f, (210 * atkMult).toInt(), 0xFFE879F9.toInt(), true)
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp > 0 && hypot(enemy.x - engine.playerX, enemy.y - engine.playerY) <= 320f) {
                        engine.lightningBolts.add(LightningBoltFx(enemy.x, enemy.y - 220f, enemy.x, enemy.y, 0xFFC084FC.toInt(), 0.40f))
                    }
                }
                engine.applySkillBuffsInternal(fireRateDur = 5.0f, fireRatePct = 0.30f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 360f, 0xFFE879F9.toInt(), 0xFF38BDF8.toInt(), SkillFxTheme.THUNDER_STORM, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(17f)
                engine.showBannerInternal("鸣神雷樱舞！20枚弹墙苦无 清弹$cleared 攻速+30%")
            }

            "sk_kuroha_thunder_seal" -> {
                setActive(6.5f)
                engine.applySkillBuffsInternal(fireRateDur = 6.5f, fireRatePct = 0.40f, critDur = 6.5f, critPct = 0.28f, moveDur = 6.5f, movePct = 0.24f)
                val dmg = (106 * atkMult).toInt()
                for (k in 0 until 6) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 6f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 820f, vy = sin(a) * 820f,
                            radius = 12f, damage = dmg, fromPlayer = true,
                            colorHex = accent, life = 0.85f, piercing = true, frost = true, chainLightning = true, crit = true,
                            visualKind = BulletVisualKind.SHURIKEN_STAR,
                            signatureTag = SignatureSpecialTag.KUROHA_THUNDER_KUNAI
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 260f, accent, 0xFF67E8F9.toInt(), SkillFxTheme.THUNDER_STORM, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(10f)
                engine.showBannerInternal("雷樱超频印！攻速+40% 暴击+28% 移速+24%")
            }

            "sk_kuroha_storm_clone" -> {
                setActive(3.5f)
                engine.invulnTimer = max(engine.invulnTimer, 1.3f)
                val cleared = clearEnemyBullets()
                val kunaiDmg = (212 * atkMult).toInt()
                for (k in 0 until 24) {
                    val a = k * (PI.toFloat() * 2f / 24f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(a) * 24f, y = engine.playerY + sin(a) * 24f,
                            vx = cos(a) * 880f, vy = sin(a) * 880f,
                            radius = 14f, damage = kunaiDmg, fromPlayer = true,
                            colorHex = if (k % 2 == 0) 0xFF38BDF8.toInt() else 0xFFC084FC.toInt(),
                            life = 1.25f, piercing = true, chainLightning = true, crit = true,
                            motionKind = ProjectileMotionKind.WALL_BOUNCE, bouncesRemaining = 1,
                            visualKind = BulletVisualKind.SHURIKEN_STAR,
                            signatureTag = SignatureSpecialTag.KUROHA_THUNDER_KUNAI
                        )
                    )
                }
                val stormDmg = (265 * atkMult).toInt()
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    engine.applyDamageToEnemyInternal(
                        enemy = enemy, dmg = stormDmg, isCrit = true, frost = true, ignite = false, vampiric = false,
                        hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX), knockForce = 220f, accentColorHex = accent
                    )
                    engine.lightningBolts.add(LightningBoltFx(enemy.x, enemy.y - 260f, enemy.x, enemy.y, accent, 0.48f))
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 410f, accent, 0xFFE879F9.toInt(), SkillFxTheme.THUNDER_STORM, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(19f)
                engine.showBannerInternal("岚影分身阵！清弹$cleared 24枚雷苦无+全屏紫雷")
            }

            "sk_seraphina_hymn_barrier" -> {
                setActive(5.5f)
                val cleared = clearEnemyBullets(300f)
                val heal = min(engine.maxHp - engine.hp, (engine.maxHp * 0.20f).toInt().coerceAtLeast(18))
                engine.hp += heal
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.55f).toInt())
                val dmg = (88 * atkMult).toInt()
                for (k in 0 until 8) {
                    val a = k * (PI.toFloat() * 2f / 8f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 690f, vy = sin(a) * 690f,
                            radius = 12f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFFD166.toInt(), life = 1.15f, homing = true, crit = k % 2 == 0,
                            motionKind = ProjectileMotionKind.HOMING,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                engine.applySkillBuffsInternal(drDur = 5.5f, drPct = 0.25f)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 300f, 0xFFFFD166.toInt(), 0xFF7DD3FC.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(8f)
                engine.showBannerInternal("圣咏庇护曲！清弹$cleared 血+$heal 护盾+55% 减伤25%")
            }

            "sk_seraphina_heaven_judgment" -> {
                setActive(5.5f)
                val cleared = clearEnemyBullets()
                val heal = min(engine.maxHp - engine.hp, (engine.maxHp * 0.40f).toInt().coerceAtLeast(32))
                engine.hp += heal
                engine.shield = engine.maxShield
                val marked = engine.applyEnemyVulnerabilityInternal(Float.MAX_VALUE, 0.28f, 5.5f)
                val dmg = (192 * atkMult).toInt()
                for (k in 0 until 12) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 12f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(a) * 26f, y = engine.playerY + sin(a) * 26f,
                            vx = cos(a) * 1020f, vy = sin(a) * 1020f,
                            radius = 15f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFFE58F.toInt(), life = 0.85f, piercing = true, isLaser = true, crit = true,
                            visualKind = BulletVisualKind.RAIL_LANCE,
                            signatureTag = SignatureSpecialTag.SERAPHINA_HOLY_CHARGED
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 390f, 0xFFFFE58F.toInt(), 0xFF67E8F9.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(17f)
                engine.showBannerInternal("天堂审判乐章！清弹$cleared 满盾 血+$heal 易伤$marked 敌")
            }

            "sk_seraphina_angel_chorus" -> {
                setActive(3.0f)
                val gained = engine.restoreManaInternal(85)
                val heal = min(engine.maxHp - engine.hp, (engine.maxHp * 0.20f).toInt().coerceAtLeast(20))
                engine.hp += heal
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.35f).toInt())
                engine.reduceOtherSkillCooldownInternal(isSlot2, 3.0f)
                val dmg = (96 * atkMult).toInt()
                for (k in 0 until 6) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 6f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 720f, vy = sin(a) * 720f,
                            radius = 12f, damage = dmg, fromPlayer = true,
                            colorHex = accent, life = 1.15f, homing = true, crit = k % 2 == 0,
                            motionKind = ProjectileMotionKind.HOMING,
                            visualKind = BulletVisualKind.ARCANE_STAR
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 270f, accent, 0xFFFFD166.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = false, skillName = skill.name)
                engine.showBannerInternal("圣翼颂歌！蓝+$gained 血+$heal 盾+35% 另槽冷却-3.0秒")
            }

            "sk_seraphina_divine_cathedral" -> {
                setActive(8.0f)
                val cleared = clearEnemyBullets()
                engine.invulnTimer = max(engine.invulnTimer, 1.4f)
                val heal = min(engine.maxHp - engine.hp, (engine.maxHp * 0.55f).toInt().coerceAtLeast(45))
                engine.hp += heal
                engine.shield = engine.maxShield
                engine.applySkillBuffsInternal(drDur = 8.0f, drPct = 0.35f, atkDur = 8.0f, atkPct = 0.25f)
                val dmg = (224 * atkMult).toInt()
                for (k in 0 until 16) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 16f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(a) * 28f, y = engine.playerY + sin(a) * 28f,
                            vx = cos(a) * 1060f, vy = sin(a) * 1060f,
                            radius = 16f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFFD166.toInt(), life = 0.90f, piercing = true, isLaser = true, crit = true,
                            visualKind = BulletVisualKind.RAIL_LANCE,
                            signatureTag = SignatureSpecialTag.SERAPHINA_HOLY_CHARGED
                        )
                    )
                }
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 430f, 0xFFFFD166.toInt(), 0xFF7DD3FC.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(19f)
                engine.showBannerInternal("晨曦圣殿降临！清弹$cleared 满盾 血+$heal 减伤35%+攻击力25%")
            }
        }
    }
}
