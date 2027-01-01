package com.example.game.engine.skills

import androidx.compose.ui.graphics.toArgb
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.SkillSpec
import com.example.game.engine.LightningBoltFx
import com.example.game.engine.Projectile
import com.example.game.engine.ProjectileMotionKind
import com.example.game.engine.RoguelikeEngine
import com.example.game.engine.SlashArc
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Modular active skill execution engine for all 14 skills (8 boosted hero signature skills +
 * 6 ultra-rare Skill Book exclusive skills), cleanly decoupled from RoguelikeEngine core loops.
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

        when (skill.id) {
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
                            colorHex = glow, life = 0.62f, piercing = true, frost = true, crit = true
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 185f, dmg, glow, true)
                engine.addImpactShakeInternal(12f, cos(engine.playerAimAngle) * 11f, sin(engine.playerAimAngle) * 11f)
                engine.showBannerInternal("幻影闪斩 五重瞬杀！")
            }

            "sk_sword_domain" -> {
                setActive(4.0f)
                engine.invulnTimer = max(engine.invulnTimer, 0.55f)
                val dmg = (128 * atkMult).toInt()
                for (k in 0 until 12) {
                    val angle = engine.playerAimAngle + k * (PI.toFloat() * 2f / 12f)
                    engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, angle, 185f, glow, 0.36f, 0.36f))
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX + cos(angle) * 24f,
                            y = engine.playerY + sin(angle) * 24f,
                            vx = cos(angle) * 900f,
                            vy = sin(angle) * 900f,
                            radius = 16f,
                            damage = dmg,
                            fromPlayer = true,
                            colorHex = glow,
                            life = 0.72f,
                            piercing = true,
                            frost = true,
                            crit = true
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 215f, (dmg * 0.85f).toInt(), glow, true)
                engine.spawnBurstInternal(engine.playerX, engine.playerY, glow, 26)
                engine.addImpactShakeInternal(14f)
                engine.triggerScreenFlashInternal(glow, 0.18f)
                engine.showBannerInternal("剑域裁决 疾风爆发！")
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
                            colorHex = 0xFFFFB830.toInt(), life = 1.05f, homing = true, crit = k % 2 == 0
                        )
                    )
                }
                engine.spawnBurstInternal(engine.playerX, engine.playerY, 0xFFFF4D6D.toInt(), 22)
                engine.addImpactShakeInternal(8f)
                engine.showBannerInternal("火力倾泻 12连追踪导弹！")
            }

            "sk_orbital_barrage" -> {
                setActive(1.8f)
                val dmg = (142 * atkMult).toInt()
                val spreads = floatArrayOf(-0.42f, -0.21f, 0f, 0.21f, 0.42f)
                val dists = floatArrayOf(190f, 235f, 275f, 235f, 190f)
                for (i in spreads.indices) {
                    val ang = engine.playerAimAngle + spreads[i]
                    val tx = (engine.playerX + cos(ang) * dists[i]).coerceIn(engine.wallThickness + 28f, engine.worldWidth - engine.wallThickness - 28f)
                    val ty = (engine.playerY + sin(ang) * dists[i]).coerceIn(engine.wallThickness + 28f, engine.worldHeight - engine.wallThickness - 28f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = (tx - engine.playerX) / 0.54f,
                            vy = (ty - engine.playerY) / 0.54f,
                            radius = 15f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFF6B35.toInt(), life = 0.54f, maxLife = 0.54f,
                            ignite = true, crit = true,
                            motionKind = ProjectileMotionKind.LOB_ARC,
                            startX = engine.playerX, startY = engine.playerY,
                            targetX = tx, targetY = ty,
                            explosionRadius = 142f
                        )
                    )
                }
                engine.spawnBurstInternal(engine.playerX, engine.playerY, 0xFFFF6B35.toInt(), 24)
                engine.addImpactShakeInternal(12f, -cos(engine.playerAimAngle) * 9f, -sin(engine.playerAimAngle) * 9f)
                engine.triggerScreenFlashInternal(0xFFFF6B35.toInt(), 0.16f)
                engine.showBannerInternal("轨道炮轰 五连空袭！")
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
                engine.addImpactShakeInternal(13f)
                engine.triggerScreenFlashInternal(0xFFB366FF.toInt(), 0.18f)
                engine.showBannerInternal(if (hitCount > 0) "星陨雷狱 雷击 $hitCount 敌！" else "星陨雷狱！")
            }

            "sk_blackhole_singularity" -> {
                setActive(2.2f)
                val cx = (engine.playerX + cos(engine.playerAimAngle) * 195f).coerceIn(engine.wallThickness + 44f, engine.worldWidth - engine.wallThickness - 44f)
                val cy = (engine.playerY + sin(engine.playerAimAngle) * 195f).coerceIn(engine.wallThickness + 44f, engine.worldHeight - engine.wallThickness - 44f)
                val dmg = (148 * atkMult).toInt()
                var pulled = 0
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    val dx = cx - enemy.x
                    val dy = cy - enemy.y
                    val dist = hypot(dx, dy)
                    if (dist <= 350f) {
                        if (!enemy.isBoss && dist > 18f) {
                            val nx = (enemy.x + dx * 0.74f).coerceIn(engine.wallThickness + 24f, engine.worldWidth - engine.wallThickness - 24f)
                            val ny = (enemy.y + dy * 0.74f).coerceIn(engine.wallThickness + 24f, engine.worldHeight - engine.wallThickness - 24f)
                            if (!engine.collidesObstacleInternal(nx, ny, enemy.radius)) {
                                enemy.x = nx
                                enemy.y = ny
                            }
                        }
                        engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = true, ignite = false, vampiric = false, hitAngle = atan2(enemy.y - cy, enemy.x - cx), knockForce = 90f, accentColorHex = 0xFFB366FF.toInt())
                        engine.lightningBolts.add(LightningBoltFx(cx, cy, enemy.x, enemy.y, 0xFFE879F9.toInt(), 0.44f))
                        pulled++
                    }
                }
                engine.slashArcs.add(SlashArc(cx, cy, 0f, 220f, 0xFFB366FF.toInt(), 0.44f, 0.44f))
                engine.slashArcs.add(SlashArc(cx, cy, PI.toFloat(), 150f, 0xFF00F0FF.toInt(), 0.38f, 0.38f))
                engine.spawnBurstInternal(cx, cy, 0xFFB366FF.toInt(), 30)
                engine.addImpactShakeInternal(15f)
                engine.triggerScreenFlashInternal(0xFFB366FF.toInt(), 0.22f)
                engine.showBannerInternal(if (pulled > 0) "黑洞奇点 坍缩 $pulled 敌！" else "黑洞奇点！")
            }

            "sk_crimson_aegis" -> {
                setActive(5.0f)
                engine.shield = min(engine.maxShield, engine.shield + (engine.maxShield * 0.70f).toInt())
                val removedBullets = engine.projectiles.count { !it.fromPlayer && hypot(it.x - engine.playerX, it.y - engine.playerY) < 320f }
                engine.projectiles.removeAll { !it.fromPlayer && hypot(it.x - engine.playerX, it.y - engine.playerY) < 320f }
                val dmg = (84 * atkMult).toInt()
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 245f, dmg, 0xFFFF2E63.toInt(), true)
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, 0f, 245f, 0xFFFF2E63.toInt(), 0.34f, 0.34f))
                engine.addImpactShakeInternal(11f)
                engine.triggerScreenFlashInternal(0xFFFF2E63.toInt(), 0.18f)
                engine.showBannerInternal("猩红庇护 震碎 $removedBullets 弹幕！")
            }

            "sk_blood_moon" -> {
                setActive(3.0f)
                val dmg = (132 * atkMult).toInt()
                var hits = 0
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    if (hypot(enemy.x - engine.playerX, enemy.y - engine.playerY) <= 295f) {
                        val hitAngle = atan2(enemy.y - engine.playerY, enemy.x - engine.playerX)
                        engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = false, ignite = true, vampiric = true, hitAngle = hitAngle, knockForce = 300f, accentColorHex = 0xFFFF2E63.toInt())
                        hits++
                    }
                }
                for (k in 0 until 8) {
                    val a = engine.playerAimAngle + k * (PI.toFloat() * 2f / 8f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 680f, vy = sin(a) * 680f,
                            radius = 17f, damage = (dmg * 0.72f).toInt(), fromPlayer = true,
                            colorHex = 0xFFFF2E63.toInt(), life = 0.58f,
                            piercing = true, ignite = true, vampiric = true, crit = true
                        )
                    )
                }
                val healHp = min(engine.maxHp - engine.hp, 18 + hits * 10)
                if (healHp > 0) engine.hp += healHp
                engine.energy = min(engine.maxEnergy, engine.energy + 36 + hits * 12)
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle, 280f, 0xFFFF2E63.toInt(), 0.40f, 0.40f))
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle + PI.toFloat(), 215f, 0xFFFFB830.toInt(), 0.36f, 0.36f))
                engine.spawnBurstInternal(engine.playerX, engine.playerY, 0xFFFF2E63.toInt(), 28)
                engine.addImpactShakeInternal(14f)
                engine.triggerScreenFlashInternal(0xFFFF2E63.toInt(), 0.22f)
                engine.showBannerInternal(if (hits > 0) "血月降临 汲取生命 +$healHp！" else "血月降临！")
            }

            // --- 6 ULTRA-RARE SKILL BOOK EXCLUSIVE SKILLS ---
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
                            crit = true
                        )
                    )
                }
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle, 210f, accent, 0.34f, 0.34f))
                engine.spawnBurstInternal(engine.playerX, engine.playerY, accent, 26)
                engine.addImpactShakeInternal(12f)
                engine.triggerScreenFlashInternal(accent, 0.16f)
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
                            crit = true
                        )
                    )
                }
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, engine.playerAimAngle, 250f, 0xFFFF6B35.toInt(), 0.38f, 0.38f))
                engine.addImpactShakeInternal(13f, -cos(engine.playerAimAngle) * 10f, -sin(engine.playerAimAngle) * 10f)
                engine.triggerScreenFlashInternal(0xFFFF6B35.toInt(), 0.18f)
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
                engine.energy = min(engine.maxEnergy, engine.energy + 65)
                engine.addImpactShakeInternal(15f)
                engine.triggerScreenFlashInternal(0xFFC084FC.toInt(), 0.22f)
                engine.showBannerInternal("九霄神雷 天罚轰击 $hitCount 敌！")
            }

            "sk_time_fracture" -> {
                setActive(3.2f)
                engine.invulnTimer = max(engine.invulnTimer, 1.1f)
                engine.shield = engine.maxShield
                val cleared = engine.projectiles.count { !it.fromPlayer }
                engine.projectiles.removeAll { !it.fromPlayer }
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
                engine.spawnBurstInternal(engine.playerX, engine.playerY, 0xFF00F0FF.toInt(), 30)
                engine.addImpactShakeInternal(15f)
                engine.triggerScreenFlashInternal(0xFF00F0FF.toInt(), 0.24f)
                engine.showBannerInternal("时停裂界 清除 $cleared 弹幕并回满护盾！")
            }

            "sk_phoenix_nova" -> {
                setActive(3.5f)
                val heal = (engine.maxHp * 0.35f).toInt().coerceAtLeast(25)
                engine.hp = min(engine.maxHp, engine.hp + heal)
                val dmg = (135 * atkMult).toInt()
                for (k in 0 until 16) {
                    val a = k * (PI.toFloat() * 2f / 16f)
                    engine.projectiles.add(
                        Projectile(
                            x = engine.playerX, y = engine.playerY,
                            vx = cos(a) * 690f, vy = sin(a) * 690f,
                            radius = 14f, damage = dmg, fromPlayer = true,
                            colorHex = 0xFFFFB830.toInt(), life = 0.85f,
                            piercing = k % 2 == 0, homing = k % 2 == 1, ignite = true, crit = true
                        )
                    )
                }
                engine.damageEnemiesInRadiusInternal(engine.playerX, engine.playerY, 270f, dmg, 0xFFFFB830.toInt(), true)
                engine.slashArcs.add(SlashArc(engine.playerX, engine.playerY, 0f, 270f, 0xFFFFB830.toInt(), 0.42f, 0.42f))
                engine.spawnBurstInternal(engine.playerX, engine.playerY, 0xFFFFB830.toInt(), 32)
                engine.addImpactShakeInternal(14f)
                engine.triggerScreenFlashInternal(0xFFFFB830.toInt(), 0.24f)
                engine.showBannerInternal("炽凰涅槃 生命回复 +$heal！")
            }

            "sk_void_cataclysm" -> {
                // Mythic ultimate: wipe ALL enemy bullets, pull enemies to center, detonate massive star collapse!
                setActive(3.8f)
                engine.invulnTimer = max(engine.invulnTimer, 1.2f)
                engine.projectiles.removeAll { !it.fromPlayer }
                val cx = (engine.playerX + cos(engine.playerAimAngle) * 160f)
                    .coerceIn(engine.wallThickness + 44f, engine.worldWidth - engine.wallThickness - 44f)
                val cy = (engine.playerY + sin(engine.playerAimAngle) * 160f)
                    .coerceIn(engine.wallThickness + 44f, engine.worldHeight - engine.wallThickness - 44f)
                val dmg = (245 * atkMult).toInt()
                var victims = 0
                for (enemy in engine.enemies.toList()) {
                    if (enemy.hp <= 0) continue
                    if (!enemy.isBoss) {
                        val nx = (enemy.x + (cx - enemy.x) * 0.72f).coerceIn(engine.wallThickness + 24f, engine.worldWidth - engine.wallThickness - 24f)
                        val ny = (enemy.y + (cy - enemy.y) * 0.72f).coerceIn(engine.wallThickness + 24f, engine.worldHeight - engine.wallThickness - 24f)
                        if (!engine.collidesObstacleInternal(nx, ny, enemy.radius)) {
                            enemy.x = nx
                            enemy.y = ny
                        }
                    }
                    engine.applyDamageToEnemyInternal(enemy, dmg, isCrit = true, frost = true, ignite = true, vampiric = true, hitAngle = atan2(enemy.y - cy, enemy.x - cx), knockForce = 320f, accentColorHex = 0xFFFF2E63.toInt())
                    engine.lightningBolts.add(LightningBoltFx(cx, cy, enemy.x, enemy.y, 0xFFFF2E63.toInt(), 0.50f))
                    victims++
                }
                for (k in 0 until 12) {
                    val a = k * (PI.toFloat() * 2f / 12f)
                    engine.projectiles.add(
                        Projectile(
                            x = cx, y = cy,
                            vx = cos(a) * 820f, vy = sin(a) * 820f,
                            radius = 18f, damage = (dmg * 0.6f).toInt(), fromPlayer = true,
                            colorHex = 0xFFFF2E63.toInt(), life = 0.70f,
                            piercing = true, ignite = true, crit = true
                        )
                    )
                }
                engine.slashArcs.add(SlashArc(cx, cy, 0f, 320f, 0xFFFF2E63.toInt(), 0.48f, 0.48f))
                engine.slashArcs.add(SlashArc(cx, cy, PI.toFloat(), 240f, 0xFFFFB830.toInt(), 0.44f, 0.44f))
                engine.spawnBurstInternal(cx, cy, 0xFFFF2E63.toInt(), 36)
                engine.addImpactShakeInternal(18f)
                engine.triggerScreenFlashInternal(0xFFFF2E63.toInt(), 0.28f)
                engine.showBannerInternal("终焉星爆 湮灭 $victims 敌！")
            }
        }
    }
}
