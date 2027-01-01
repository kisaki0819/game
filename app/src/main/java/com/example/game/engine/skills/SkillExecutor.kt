package com.example.game.engine.skills

import androidx.compose.ui.graphics.toArgb
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.SkillSpec
import com.example.game.engine.BulletVisualKind
import com.example.game.engine.LightningBoltFx
import com.example.game.engine.Projectile
import com.example.game.engine.ProjectileMotionKind
import com.example.game.engine.RoguelikeEngine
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
 * Modular active skill execution engine for all 22 skills:
 * - 8 hero signature skills (4 actives + 4 buffed high-impact ultimates)
 * - 6 universal Skill Book exclusive skills
 * - 8 hero-exclusive Skill Book exclusive skills (1 legendary active + 1 mythic ultimate per hero)
 */
object SkillExecutor {

    fun execute(engine: RoguelikeEngine, skill: SkillSpec, isSlot2: Boolean) {
        val glow = HeroCatalog.skinById(engine.skinId).palette.glow
        val accent = skill.accentColor.toArgb()
        val atkMult = engine.totalAtkMultiplierInternal()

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
                engine.energy = min(engine.maxEnergy, engine.energy + 35 + hits * 6)
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle, 340f, 0xFFFF2E63.toInt(), 0.46f, 0.46f))
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle + PI.toFloat(), 265f, 0xFFFFB830.toInt(), 0.40f, 0.40f))
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 360f, 0xFFFF2E63.toInt(), 0xFFFFB830.toInt(), SkillFxTheme.BLOOD_MOON, isUltimate = true, skillName = skill.name)
                engine.addImpactShakeInternal(17f)
                engine.showBannerInternal("血月降临！清弹$cleared 生命+$healHp！")
            }

            // --- 6 UNIVERSAL SKILL BOOK EXCLUSIVE SKILLS ---
            "sk_astral_blades" -> {
                setActive(2.2f)
                val dmg = (92 * atkMult).toInt()
                for (k in 0 until 14) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 14f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(a) * 30f,
                            y = engine.playerY + sin(a) * 30f,
                            vx = cos(a) * 760f,
                            vy = sin(a) * 760f,
                            radius = 12f,
                            damage = dmg,
                            fromPlayer = true,
                            colorHex = accent,
                            life = 1.15f,
                            piercing = true,
                            homing = true,
                            frost = true,
                            crit = true,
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
                            x = engine.playerX,
                            y = engine.playerY,
                            vx = cos(a) * spd,
                            vy = sin(a) * spd,
                            radius = 16f,
                            damage = dmg,
                            fromPlayer = true,
                            colorHex = if (i % 2 == 0) 0xFFFF6B35.toInt() else 0xFFFFB830.toInt(),
                            life = 0.85f,
                            piercing = true,
                            ignite = true,
                            crit = true,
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
                        enemy = enemy,
                        dmg = dmg,
                        isCrit = true,
                        frost = false,
                        ignite = false,
                        vampiric = false,
                        hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX),
                        knockForce = 240f,
                        accentColorHex = 0xFFC084FC.toInt()
                    )
                    engine.lightningBolts.add(LightningBoltFx(enemy.x, enemy.y - 260f, enemy.x, enemy.y, 0xFFC084FC.toInt(), 0.45f))
                    hitCount++
                }
                engine.energy = min(engine.maxEnergy, engine.energy + 35)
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
                    val a = k * (PI.toFloat() / 3f)
                    engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, a, 280f, 0xFF00F0FF.toInt(), 0.44f, 0.44f))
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
                engine.showBannerInternal("炽凰涅槃！清弹$cleared 生命+$heal！")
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

            // --- 8 HERO-EXCLUSIVE SKILL BOOKS ---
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
                            colorHex = 0xFF67E8F9.toInt(), life = 0.78f,
                            piercing = true, frost = true, crit = true,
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
                engine.energy = min(engine.maxEnergy, engine.energy + 60)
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
                engine.energy = min(engine.maxEnergy, engine.energy + 45)
                engine.spawnSkillCastVfxInternal(engine.playerX, engine.playerY, 290f, 0xFFC084FC.toInt(), 0xFF67E8F9.toInt(), SkillFxTheme.STARLIGHT_MATRIX, isUltimate = false, skillName = skill.name)
                engine.addImpactShakeInternal(14f)
                engine.showBannerInternal("星辰脉冲矩阵！星能涌动！")
            }

            "sk_nova_akashic_galaxy" -> {
                setActive(4.5f)
                engine.invulnTimer = max(engine.invulnTimer, 1.5f)
                val cleared = clearEnemyBullets()
                engine.shield = engine.maxShield
                engine.energy = min(engine.maxEnergy, engine.energy + 90)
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
                engine.showBannerInternal("阿卡西终焉星河！清弹$cleared 满盾回蓝！")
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
                engine.showBannerInternal("永夜血月葬歌！清弹$cleared 生命+$heal 满盾！")
            }
        }
    }
}
