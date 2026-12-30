package com.example.game.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.catalog.HeroCatalog
import com.example.game.engine.PickupKind
import com.example.game.engine.RoguelikeEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val floatingTextPaint = android.graphics.Paint().apply {
    isAntiAlias = true
    textAlign = android.graphics.Paint.Align.CENTER
    typeface = android.graphics.Typeface.DEFAULT_BOLD
}

/**
 * Full-bleed 2D high-detail pixel-art Canvas renderer with nearest-neighbor sprite blitting (FilterQuality.None),
 * gothic stone spire tiles, 256px anime-girl heroines & anime-girl pets, pixel weapons, and boss encounters at 120Hz–240Hz.
 */
@Composable
fun GameCanvasRenderer(
    engine: RoguelikeEngine,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    remember(context) {
        PixelSpriteAtlas.init(context)
        true
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frameTick so Compose redraws on every native display frame (120Hz / 144Hz / 240Hz)
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val shakeX = if (engine.screenShake > 0.2f) sin(engine.elapsedTime * 75f) * engine.screenShake else 0f
        val shakeY = if (engine.screenShake > 0.2f) cos(engine.elapsedTime * 68f) * engine.screenShake else 0f

        // Dynamic camera scale so detailed pixel-art anime sprites look large, crisp, and well-framed
        val scale = (size.height / 560f).coerceIn(0.85f, 2.2f)
        val camOffsetX = size.width * 0.5f - engine.cameraX * scale + shakeX
        val camOffsetY = size.height * 0.5f - engine.cameraY * scale + shakeY

        drawRect(color = Color(engine.biome.floorBgHex))

        withTransform({
            translate(left = camOffsetX, top = camOffsetY)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            drawDungeonFloorAndWalls(engine)
            drawObstacles(engine)
            drawInteractiveProps(engine)
            drawGroundDrops(engine)
            drawPickups(engine)
            drawRemoteTeammates(engine)
            drawPet(engine)
            drawEnemies(engine)
            drawPlayer(engine)
            drawSlashArcs(engine)
            drawProjectiles(engine)
            drawLightningBolts(engine)
            drawParticles(engine)
            drawFloatingTexts(engine)
        }
    }
}

private fun DrawScope.drawDungeonFloorAndWalls(engine: RoguelikeEngine) {
    val biome = engine.biome
    val tileSize = 64f
    val wall = engine.wallThickness
    val tileDark = Color(biome.tileDarkHex)
    val tileLight = Color(biome.tileLightHex)
    val wallColor = Color(biome.wallHex)
    val accent = Color(biome.accentHex)

    // Outer obsidian spire fortress wall
    drawRect(
        color = wallColor,
        topLeft = Offset.Zero,
        size = Size(engine.worldWidth, engine.worldHeight)
    )

    // Detailed Slay-the-Spire / Soul-Knight gothic pixel stone slabs
    val cols = ((engine.worldWidth - wall * 2) / tileSize).toInt() + 1
    val rows = ((engine.worldHeight - wall * 2) / tileSize).toInt() + 1
    val mortarColor = Color.Black.copy(alpha = 0.36f)
    val highlightColor = Color.White.copy(alpha = 0.05f)

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val tx = wall + c * tileSize
            val ty = wall + r * tileSize
            val w = (engine.worldWidth - wall - tx).coerceAtMost(tileSize)
            val h = (engine.worldHeight - wall - ty).coerceAtMost(tileSize)
            if (w <= 0f || h <= 0f) continue

            val hash = (r * 31 + c * 17) and 0x7FFF
            val isAlt = (r + c) % 2 == 0
            drawRect(
                color = if (isAlt) tileDark else tileLight,
                topLeft = Offset(tx, ty),
                size = Size(w, h)
            )
            // Stone mortar border & top-left pixel bevel highlight
            drawRect(
                color = mortarColor,
                topLeft = Offset(tx, ty),
                size = Size(w, h),
                style = Stroke(width = 1.5f)
            )
            drawLine(
                color = highlightColor,
                start = Offset(tx + 2f, ty + 2f),
                end = Offset(tx + w - 2f, ty + 2f),
                strokeWidth = 2f
            )

            // Carved cracks / moss / cyber-rune inlays for organic dungeon texture
            when (hash % 13) {
                0 -> {
                    drawLine(
                        color = accent.copy(alpha = 0.22f),
                        start = Offset(tx + 10f, ty + h * 0.5f),
                        end = Offset(tx + w - 10f, ty + h * 0.5f),
                        strokeWidth = 2f
                    )
                    drawRect(
                        color = accent.copy(alpha = 0.32f),
                        topLeft = Offset(tx + w * 0.5f - 4f, ty + h * 0.5f - 4f),
                        size = Size(8f, 8f)
                    )
                }
                3, 8 -> {
                    drawLine(
                        color = Color.Black.copy(alpha = 0.28f),
                        start = Offset(tx + 14f, ty + 18f),
                        end = Offset(tx + 28f, ty + 30f),
                        strokeWidth = 2f
                    )
                    drawLine(
                        color = Color.Black.copy(alpha = 0.22f),
                        start = Offset(tx + 28f, ty + 30f),
                        end = Offset(tx + 38f, ty + 24f),
                        strokeWidth = 1.5f
                    )
                }
                6 -> {
                    drawRect(
                        color = Color.White.copy(alpha = 0.045f),
                        topLeft = Offset(tx + 12f, ty + 12f),
                        size = Size(w - 24f, h - 24f),
                        style = Stroke(width = 1.5f)
                    )
                }
            }
        }
    }

    // Inner stone parapet rim & glowing rune border
    drawRect(
        color = Color.Black.copy(alpha = 0.55f),
        topLeft = Offset(wall - 6f, wall - 6f),
        size = Size(engine.worldWidth - wall * 2 + 12f, engine.worldHeight - wall * 2 + 12f),
        style = Stroke(width = 8f)
    )
    drawRect(
        color = accent.copy(alpha = 0.65f),
        topLeft = Offset(wall, wall),
        size = Size(engine.worldWidth - wall * 2, engine.worldHeight - wall * 2),
        style = Stroke(width = 3f)
    )

    // Flickering gothic spire wall braziers
    val flicker = 0.85f + 0.15f * sin(engine.elapsedTime * 14f)
    val brazierPositions = listOf(
        Offset(wall + 24f, wall + 24f),
        Offset(engine.worldWidth - wall - 24f, wall + 24f),
        Offset(wall + 24f, engine.worldHeight - wall - 24f),
        Offset(engine.worldWidth - wall - 24f, engine.worldHeight - wall - 24f)
    )
    for (pos in brazierPositions) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.28f * flicker), Color.Transparent),
                center = pos,
                radius = 96f * flicker
            ),
            radius = 96f * flicker,
            center = pos
        )
        drawCircle(color = Color(0xFF1A1426), radius = 10f, center = pos)
        drawCircle(color = accent.copy(alpha = 0.9f), radius = 5f * flicker, center = pos)
    }
}

private fun DrawScope.drawObstacles(engine: RoguelikeEngine) {
    val wallColor = Color(engine.biome.wallHex)
    val accent = Color(engine.biome.accentHex)
    for (o in engine.obstacles) {
        // Deep gothic drop shadow
        drawRect(
            color = Color.Black.copy(alpha = 0.52f),
            topLeft = Offset(o.x + 8f, o.y + 10f),
            size = Size(o.w, o.h)
        )
        // Carved stone pillar body
        drawRect(
            color = wallColor,
            topLeft = Offset(o.x, o.y),
            size = Size(o.w, o.h)
        )
        // Top cap highlight
        drawRect(
            color = Color.White.copy(alpha = 0.10f),
            topLeft = Offset(o.x + 2f, o.y + 2f),
            size = Size(o.w - 4f, (o.h * 0.28f).coerceAtMost(16f))
        )
        // Outer obsidian border + inner rune frame
        drawRect(
            color = Color.Black.copy(alpha = 0.85f),
            topLeft = Offset(o.x, o.y),
            size = Size(o.w, o.h),
            style = Stroke(width = 3f)
        )
        drawRect(
            color = accent.copy(alpha = 0.52f),
            topLeft = Offset(o.x + 6f, o.y + 6f),
            size = Size(o.w - 12f, o.h - 12f),
            style = Stroke(width = 2f)
        )
        // Glowing center rune emblem
        drawCircle(
            color = accent.copy(alpha = 0.24f),
            radius = 16f,
            center = Offset(o.x + o.w * 0.5f, o.y + o.h * 0.5f)
        )
        drawRect(
            color = accent.copy(alpha = 0.65f),
            topLeft = Offset(o.x + o.w * 0.5f - 5f, o.y + o.h * 0.5f - 5f),
            size = Size(10f, 10f)
        )
    }
}

private fun DrawScope.drawInteractiveProps(engine: RoguelikeEngine) {
    val pulse = 0.55f + 0.45f * sin(engine.elapsedTime * 5f)
    for (prop in engine.props) {
        if (prop.used) continue
        if (prop.kind == "portal") {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF00F0FF).copy(alpha = 0.45f * pulse), Color(0xFFB366FF).copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(prop.x, prop.y),
                    radius = 68f
                ),
                radius = 68f,
                center = Offset(prop.x, prop.y)
            )
            drawCircle(
                color = Color(0xFF00F0FF).copy(alpha = 0.9f),
                radius = 34f + pulse * 4f,
                center = Offset(prop.x, prop.y),
                style = Stroke(width = 4f)
            )
            drawCircle(
                color = Color(0xFF140A29),
                radius = 27f,
                center = Offset(prop.x, prop.y)
            )
            drawCircle(
                color = Color(0xFFB366FF).copy(alpha = 0.65f * pulse),
                radius = 16f,
                center = Offset(prop.x, prop.y),
                style = Stroke(width = 2.5f)
            )
        } else {
            val bmp = PixelSpriteAtlas.propSprite(prop.kind)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(engine.biome.accentHex).copy(alpha = 0.34f * pulse), Color.Transparent),
                    center = Offset(prop.x, prop.y),
                    radius = 48f
                ),
                radius = 48f,
                center = Offset(prop.x, prop.y)
            )
            drawImage(
                image = bmp,
                dstOffset = IntOffset((prop.x - 30f).toInt(), (prop.y - 24f).toInt()),
                dstSize = IntSize(60, 48),
                filterQuality = FilterQuality.None
            )
        }
    }
}

private fun DrawScope.drawGroundDrops(engine: RoguelikeEngine) {
    val bob = sin(engine.elapsedTime * 5.5f) * 5f
    for (drop in engine.groundDrops) {
        val rarityColor = drop.weapon.rarity.color
        val wpnBmp = PixelSpriteAtlas.weaponSprite(drop.weapon.template)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(rarityColor.copy(alpha = 0.45f), Color.Transparent),
                center = Offset(drop.x, drop.y + 4f),
                radius = 36f
            ),
            radius = 36f,
            center = Offset(drop.x, drop.y + 4f)
        )
        drawOval(
            color = rarityColor.copy(alpha = 0.5f),
            topLeft = Offset(drop.x - 20f, drop.y + 12f),
            size = Size(40f, 10f),
            style = Stroke(width = 2f)
        )
        drawImage(
            image = wpnBmp,
            dstOffset = IntOffset((drop.x - 24f).toInt(), (drop.y - 24f + bob).toInt()),
            dstSize = IntSize(48, 48),
            filterQuality = FilterQuality.None
        )
    }
}

private fun DrawScope.drawPickups(engine: RoguelikeEngine) {
    val bob = sin(engine.elapsedTime * 7f) * 2.5f
    for (item in engine.pickups) {
        val color = when (item.kind) {
            PickupKind.GOLD -> Color(0xFFFFB830)
            PickupKind.ENERGY -> Color(0xFF00F0FF)
            PickupKind.HEAL -> Color(0xFF2EE59D)
            PickupKind.SHARD -> Color(0xFFB366FF)
        }
        drawCircle(color = color.copy(alpha = 0.32f), radius = 13f, center = Offset(item.x, item.y + bob))
        drawRect(
            color = Color(0xFF0A0814),
            topLeft = Offset(item.x - 7f, item.y - 7f + bob),
            size = Size(14f, 14f)
        )
        drawRect(
            color = color,
            topLeft = Offset(item.x - 5f, item.y - 5f + bob),
            size = Size(10f, 10f)
        )
        drawRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(item.x - 3f, item.y - 3f + bob),
            size = Size(3f, 3f)
        )
    }
}

private fun DrawScope.drawRemoteTeammates(engine: RoguelikeEngine) {
    val bob = sin(engine.elapsedTime * 7f) * 2.5f
    for (mate in engine.remoteTeammates) {
        val sprite = PixelSpriteAtlas.heroineSprite(mate.heroId, mate.skinId)
        val filter = PixelSpriteAtlas.skinColorFilter(mate.skinId)
        val glow = Color(HeroCatalog.skinById(mate.skinId).palette.glow)
        val facingLeft = cos(mate.aimAngle) < 0f
        drawOval(
            color = Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(mate.x - 24f, mate.y + 24f),
            size = Size(48f, 14f)
        )
        drawCircle(color = glow.copy(alpha = 0.24f), radius = 38f, center = Offset(mate.x, mate.y + 4f))
        withTransform({
            if (facingLeft) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(mate.x, mate.y))
            }
        }) {
            drawImage(
                image = sprite,
                dstOffset = IntOffset((mate.x - 40f).toInt(), (mate.y - 46f + bob).toInt()),
                dstSize = IntSize(80, 80),
                alpha = if (mate.alive) 0.94f else 0.35f,
                colorFilter = filter,
                filterQuality = FilterQuality.None
            )
        }
        // Teammate HP bar
        val ratio = (mate.hp.toFloat() / mate.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        drawRect(color = Color(0xFF140D24), topLeft = Offset(mate.x - 26f, mate.y - 54f), size = Size(52f, 6f))
        drawRect(color = Color(0xFF2EE59D), topLeft = Offset(mate.x - 26f, mate.y - 54f), size = Size(52f * ratio, 6f))
    }
}

private fun DrawScope.drawPet(engine: RoguelikeEngine) {
    val pet = engine.pet
    val bmp = PixelSpriteAtlas.petSprite(pet.spec)
    val bob = sin(engine.elapsedTime * 6.5f) * 5f
    val facingLeft = engine.playerFacingLeft

    // Soft floating magical shadow & companion aura
    drawOval(
        color = Color.Black.copy(alpha = 0.32f),
        topLeft = Offset(pet.x - 16f, pet.y + 22f),
        size = Size(32f, 9f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(pet.spec.glowColor).copy(alpha = 0.32f), Color.Transparent),
            center = Offset(pet.x, pet.y + bob),
            radius = 38f
        ),
        radius = 38f,
        center = Offset(pet.x, pet.y + bob)
    )
    withTransform({
        if (facingLeft) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(pet.x, pet.y))
        }
    }) {
        drawImage(
            image = bmp,
            dstOffset = IntOffset((pet.x - 32f).toInt(), (pet.y - 34f + bob).toInt()),
            dstSize = IntSize(64, 64),
            filterQuality = FilterQuality.None
        )
    }
}

private fun DrawScope.drawEnemies(engine: RoguelikeEngine) {
    for (e in engine.enemies) {
        val sprite = PixelSpriteAtlas.enemySprite(e.kind)
        val filter = PixelSpriteAtlas.enemyColorFilter(e.kind)
        val drawSize = when {
            e.isBoss -> (e.radius * 3.1f).toInt().coerceAtLeast(148)
            e.isElite -> (e.radius * 2.95f).toInt().coerceAtLeast(94)
            else -> (e.radius * 2.85f).toInt().coerceAtLeast(72)
        }
        val bob = sin(engine.elapsedTime * 7f + e.id * 1.3f) * (if (e.isBoss) 3.5f else 2.2f)
        val facingLeft = engine.playerX < e.x

        // Ground shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.48f),
            topLeft = Offset(e.x - drawSize * 0.34f, e.y + drawSize * 0.28f),
            size = Size(drawSize * 0.68f, drawSize * 0.2f)
        )
        if (e.isElite || e.isBoss) {
            val auraColor = if (e.isBoss) Color(0xFFFF2E63) else Color(0xFFFFB830)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(auraColor.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(e.x, e.y),
                    radius = drawSize * 0.65f
                ),
                radius = drawSize * 0.65f,
                center = Offset(e.x, e.y)
            )
        }
        withTransform({
            if (facingLeft) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(e.x, e.y))
            }
        }) {
            drawImage(
                image = sprite,
                dstOffset = IntOffset((e.x - drawSize / 2).toInt(), (e.y - drawSize * 0.56f + bob).toInt()),
                dstSize = IntSize(drawSize, drawSize),
                alpha = if (e.hitFlashTimer > 0f) 0.58f else 1f,
                colorFilter = filter,
                filterQuality = FilterQuality.None
            )
        }
        if (e.slowTimer > 0f) {
            drawCircle(
                color = Color(0xFF67E8F9).copy(alpha = 0.45f),
                radius = drawSize * 0.42f,
                center = Offset(e.x, e.y),
                style = Stroke(2.5f)
            )
        }
        // Enemy HP bar (for damaged regular/elite enemies)
        if (!e.isBoss && e.hp < e.maxHp) {
            val ratio = (e.hp.toFloat() / e.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            val bw = (drawSize * 0.65f).coerceAtLeast(42f)
            val barY = e.y - drawSize * 0.60f
            drawRect(color = Color(0xFF0E091A), topLeft = Offset(e.x - bw / 2f - 1f, barY - 1f), size = Size(bw + 2f, 7f))
            drawRect(color = Color(0xFFFF2E63), topLeft = Offset(e.x - bw / 2f, barY), size = Size(bw * ratio, 5f))
        }
    }
}

private fun DrawScope.drawPlayer(engine: RoguelikeEngine) {
    val sprite = PixelSpriteAtlas.heroineSprite(engine.hero.id, engine.skinId)
    val skinFilter = PixelSpriteAtlas.skinColorFilter(engine.skinId)
    val glow = Color(HeroCatalog.skinById(engine.skinId).palette.glow)
    val runBob = sin(engine.playerAnimTime * 2.6f) * 3f
    val drawSize = 86

    // Ground contact shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.52f),
        topLeft = Offset(engine.playerX - 26f, engine.playerY + 24f),
        size = Size(52f, 15f)
    )

    // Subtle heroine radiance aura under feet
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.28f), Color.Transparent),
            center = Offset(engine.playerX, engine.playerY + 14f),
            radius = 44f
        ),
        radius = 44f,
        center = Offset(engine.playerX, engine.playerY + 14f)
    )

    // Skill overdrive aura ring & afterimage
    if (engine.skillActiveTimer > 0f) {
        drawCircle(
            color = glow.copy(alpha = 0.45f),
            radius = 46f + sin(engine.elapsedTime * 18f) * 5f,
            center = Offset(engine.playerX, engine.playerY),
            style = Stroke(width = 3.5f)
        )
    }

    // Crisp full-detail 256px pixel-art anime heroine sprite
    val blinkAlpha = if (engine.invulnTimer > 0f && ((engine.elapsedTime * 24f).toInt() % 2 == 0)) 0.55f else 1f
    withTransform({
        if (engine.playerFacingLeft) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(engine.playerX, engine.playerY))
        }
    }) {
        drawImage(
            image = sprite,
            dstOffset = IntOffset((engine.playerX - drawSize / 2).toInt(), (engine.playerY - drawSize * 0.58f + runBob).toInt()),
            dstSize = IntSize(drawSize, drawSize),
            alpha = blinkAlpha,
            colorFilter = skinFilter,
            filterQuality = FilterQuality.None
        )
    }

    // High-detail pixel-art equipped weapon held in front of heroine and rotated smoothly toward aimAngle
    val wpnBmp = PixelSpriteAtlas.weaponSprite(engine.activeWeapon.template)
    val aimDeg = Math.toDegrees(engine.playerAimAngle.toDouble()).toFloat()
    val aimLeft = abs(engine.playerAimAngle) > (PI * 0.5).toFloat()
    val handX = engine.playerX + cos(engine.playerAimAngle) * 26f
    val handY = engine.playerY + 2f + sin(engine.playerAimAngle) * 20f + runBob * 0.6f
    val wpnSize = 48

    withTransform({
        translate(left = handX, top = handY)
        rotate(degrees = aimDeg, pivot = Offset.Zero)
        if (aimLeft) {
            scale(scaleX = 1f, scaleY = -1f, pivot = Offset.Zero)
        }
    }) {
        drawImage(
            image = wpnBmp,
            dstOffset = IntOffset(-wpnSize / 2, -wpnSize / 2),
            dstSize = IntSize(wpnSize, wpnSize),
            filterQuality = FilterQuality.None
        )
    }
}

private fun DrawScope.drawSlashArcs(engine: RoguelikeEngine) {
    for (s in engine.slashArcs) {
        val alpha = (s.life / s.maxLife).coerceIn(0f, 1f)
        val deg = Math.toDegrees(s.angle.toDouble()).toFloat()
        drawArc(
            color = Color(s.colorHex).copy(alpha = alpha * 0.85f),
            startAngle = deg - 65f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(s.x - s.radius, s.y - s.radius),
            size = Size(s.radius * 2f, s.radius * 2f),
            style = Stroke(width = 16f * alpha, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color.White.copy(alpha = alpha * 0.7f),
            startAngle = deg - 55f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(s.x - s.radius * 0.94f, s.y - s.radius * 0.94f),
            size = Size(s.radius * 1.88f, s.radius * 1.88f),
            style = Stroke(width = 5f * alpha, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawProjectiles(engine: RoguelikeEngine) {
    for (p in engine.projectiles) {
        val c = Color(p.colorHex)
        if (p.isLaser) {
            val tailX = p.x - p.vx * 0.04f
            val tailY = p.y - p.vy * 0.04f
            drawLine(color = c.copy(alpha = 0.48f), start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 2.3f, cap = StrokeCap.Round)
            drawLine(color = Color.White, start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 0.85f, cap = StrokeCap.Round)
        } else {
            drawCircle(color = c.copy(alpha = 0.38f), radius = p.radius * 1.85f, center = Offset(p.x, p.y))
            drawCircle(color = c, radius = p.radius, center = Offset(p.x, p.y))
            drawCircle(color = Color.White, radius = p.radius * 0.48f, center = Offset(p.x, p.y))
        }
    }
}

private fun DrawScope.drawLightningBolts(engine: RoguelikeEngine) {
    for (b in engine.lightningBolts) {
        val midX = (b.x1 + b.x2) * 0.5f + sin(engine.elapsedTime * 50f) * 14f
        val midY = (b.y1 + b.y2) * 0.5f + cos(engine.elapsedTime * 50f) * 14f
        val c = Color(b.colorHex)
        drawLine(color = c, start = Offset(b.x1, b.y1), end = Offset(midX, midY), strokeWidth = 4.5f)
        drawLine(color = c, start = Offset(midX, midY), end = Offset(b.x2, b.y2), strokeWidth = 4.5f)
        drawLine(color = Color.White, start = Offset(b.x1, b.y1), end = Offset(midX, midY), strokeWidth = 1.8f)
        drawLine(color = Color.White, start = Offset(midX, midY), end = Offset(b.x2, b.y2), strokeWidth = 1.8f)
    }
}

private fun DrawScope.drawParticles(engine: RoguelikeEngine) {
    for (p in engine.particles) {
        val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
        drawRect(
            color = Color(p.colorHex).copy(alpha = alpha),
            topLeft = Offset(p.x - p.size / 2f, p.y - p.size / 2f),
            size = Size(p.size, p.size)
        )
    }
}

private fun DrawScope.drawFloatingTexts(engine: RoguelikeEngine) {
    for (ft in engine.floatingTexts) {
        floatingTextPaint.color = ft.colorHex
        floatingTextPaint.alpha = (ft.life.coerceIn(0f, 1f) * 255).toInt()
        floatingTextPaint.textSize = if (ft.isCrit) 24f else 17f
        drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, floatingTextPaint)
    }
}
