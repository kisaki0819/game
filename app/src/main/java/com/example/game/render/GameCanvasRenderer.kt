package com.example.game.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.catalog.HeroCatalog
import com.example.game.engine.PickupKind
import com.example.game.engine.RoguelikeEngine
import kotlin.math.cos
import kotlin.math.sin

private val floatingTextPaint = android.graphics.Paint().apply {
    isAntiAlias = true
    textAlign = android.graphics.Paint.Align.CENTER
    typeface = android.graphics.Typeface.DEFAULT_BOLD
}

/**
 * Full-bleed 2D pixel-art Canvas renderer with nearest-neighbor sprite blitting (FilterQuality.None),
 * biome tile circuits, glowing projectiles, slash arcs, lightning chains, and teammate HUD overlays.
 */
@Composable
fun GameCanvasRenderer(
    engine: RoguelikeEngine,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frameTick so Compose redraws on every native display frame (120Hz / 144Hz / 240Hz)
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick

        val shakeX = if (engine.screenShake > 0.2f) sin(engine.elapsedTime * 75f) * engine.screenShake else 0f
        val shakeY = if (engine.screenShake > 0.2f) cos(engine.elapsedTime * 68f) * engine.screenShake else 0f

        // Dynamic camera scale based on viewport height so landscape phones & tablets frame nicely
        val scale = (size.height / 540f).coerceIn(0.85f, 2.2f)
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
    val accent = Color(biome.accentHex)

    // Outer obsidian wall frame
    drawRect(
        color = Color(biome.wallHex),
        topLeft = Offset.Zero,
        size = Size(engine.worldWidth, engine.worldHeight)
    )

    // Checkered pixel dungeon floor tiles
    val cols = ((engine.worldWidth - wall * 2) / tileSize).toInt() + 1
    val rows = ((engine.worldHeight - wall * 2) / tileSize).toInt() + 1
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val tx = wall + c * tileSize
            val ty = wall + r * tileSize
            val w = (engine.worldWidth - wall - tx).coerceAtMost(tileSize)
            val h = (engine.worldHeight - wall - ty).coerceAtMost(tileSize)
            if (w <= 0f || h <= 0f) continue
            val isEven = (r + c) % 2 == 0
            drawRect(
                color = if (isEven) tileDark else tileLight,
                topLeft = Offset(tx, ty),
                size = Size(w, h)
            )
            // Subtle ICEY/Spire cyber-rune circuit lines on select tiles
            if ((r * 7 + c * 13) % 11 == 0) {
                drawLine(
                    color = accent.copy(alpha = 0.16f),
                    start = Offset(tx + 8f, ty + h * 0.5f),
                    end = Offset(tx + w - 8f, ty + h * 0.5f),
                    strokeWidth = 2f
                )
                drawRect(
                    color = accent.copy(alpha = 0.22f),
                    topLeft = Offset(tx + w * 0.5f - 3f, ty + h * 0.5f - 3f),
                    size = Size(6f, 6f)
                )
            }
        }
    }

    // Glowing inner arena border
    drawRect(
        color = accent.copy(alpha = 0.55f),
        topLeft = Offset(wall, wall),
        size = Size(engine.worldWidth - wall * 2, engine.worldHeight - wall * 2),
        style = Stroke(width = 3f)
    )
}

private fun DrawScope.drawObstacles(engine: RoguelikeEngine) {
    val wallColor = Color(engine.biome.wallHex)
    val accent = Color(engine.biome.accentHex)
    for (o in engine.obstacles) {
        // Drop shadow
        drawRect(
            color = Color.Black.copy(alpha = 0.4f),
            topLeft = Offset(o.x + 6f, o.y + 8f),
            size = Size(o.w, o.h)
        )
        drawRect(
            color = wallColor,
            topLeft = Offset(o.x, o.y),
            size = Size(o.w, o.h)
        )
        drawRect(
            color = accent.copy(alpha = 0.45f),
            topLeft = Offset(o.x + 4f, o.y + 4f),
            size = Size(o.w - 8f, o.h - 8f),
            style = Stroke(width = 2f)
        )
        // Center rune diamond
        drawRect(
            color = accent.copy(alpha = 0.35f),
            topLeft = Offset(o.x + o.w * 0.5f - 6f, o.y + o.h * 0.5f - 6f),
            size = Size(12f, 12f)
        )
    }
}

private fun DrawScope.drawInteractiveProps(engine: RoguelikeEngine) {
    val pulse = 0.55f + 0.45f * sin(engine.elapsedTime * 5f)
    for (prop in engine.props) {
        if (prop.used) continue
        if (prop.kind == "portal") {
            drawCircle(
                color = Color(0xFFB366FF).copy(alpha = 0.25f * pulse),
                radius = 48f,
                center = Offset(prop.x, prop.y)
            )
            drawCircle(
                color = Color(0xFF00F0FF).copy(alpha = 0.85f),
                radius = 30f + pulse * 4f,
                center = Offset(prop.x, prop.y),
                style = Stroke(width = 4f)
            )
            drawCircle(
                color = Color(0xFF140A29),
                radius = 24f,
                center = Offset(prop.x, prop.y)
            )
        } else {
            val bmp = PixelSpriteAtlas.propSprite(prop.kind)
            drawCircle(
                color = Color(engine.biome.accentHex).copy(alpha = 0.22f * pulse),
                radius = 34f,
                center = Offset(prop.x, prop.y)
            )
            drawImage(
                image = bmp,
                dstOffset = IntOffset((prop.x - 24f).toInt(), (prop.y - 20f).toInt()),
                dstSize = IntSize(48, 40),
                filterQuality = FilterQuality.None
            )
        }
    }
}

private fun DrawScope.drawGroundDrops(engine: RoguelikeEngine) {
    val bob = sin(engine.elapsedTime * 6f) * 4f
    for (drop in engine.groundDrops) {
        val rarityColor = drop.weapon.rarity.color
        drawCircle(
            color = rarityColor.copy(alpha = 0.28f),
            radius = 24f,
            center = Offset(drop.x, drop.y)
        )
        drawRoundRect(
            color = rarityColor,
            topLeft = Offset(drop.x - 14f, drop.y - 6f + bob),
            size = Size(28f, 12f),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(drop.x - 6f, drop.y - 2f + bob),
            size = Size(12f, 4f)
        )
    }
}

private fun DrawScope.drawPickups(engine: RoguelikeEngine) {
    for (item in engine.pickups) {
        val color = when (item.kind) {
            PickupKind.GOLD -> Color(0xFFFFB830)
            PickupKind.ENERGY -> Color(0xFF00F0FF)
            PickupKind.HEAL -> Color(0xFF2EE59D)
            PickupKind.SHARD -> Color(0xFFB366FF)
        }
        drawCircle(color = color.copy(alpha = 0.3f), radius = 11f, center = Offset(item.x, item.y))
        drawRect(
            color = color,
            topLeft = Offset(item.x - 5f, item.y - 5f),
            size = Size(10f, 10f)
        )
    }
}

private fun DrawScope.drawRemoteTeammates(engine: RoguelikeEngine) {
    val frame = (engine.elapsedTime * 7f).toInt() % 2
    for (mate in engine.remoteTeammates) {
        val sprite = PixelSpriteAtlas.heroineSprite(mate.heroId, mate.skinId, frame)
        val glow = Color(HeroCatalog.skinById(mate.skinId).palette.glow)
        drawCircle(color = glow.copy(alpha = 0.22f), radius = 24f, center = Offset(mate.x, mate.y + 6f))
        drawImage(
            image = sprite,
            dstOffset = IntOffset((mate.x - 24f).toInt(), (mate.y - 28f).toInt()),
            dstSize = IntSize(48, 48),
            alpha = if (mate.alive) 0.92f else 0.35f,
            filterQuality = FilterQuality.None
        )
        // Teammate HP bar
        val ratio = (mate.hp.toFloat() / mate.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        drawRect(color = Color(0xFF140D24), topLeft = Offset(mate.x - 20f, mate.y - 36f), size = Size(40f, 5f))
        drawRect(color = Color(0xFF2EE59D), topLeft = Offset(mate.x - 20f, mate.y - 36f), size = Size(40f * ratio, 5f))
    }
}

private fun DrawScope.drawPet(engine: RoguelikeEngine) {
    val pet = engine.pet
    val bmp = PixelSpriteAtlas.petSprite(pet.spec)
    val bob = sin(engine.elapsedTime * 8f) * 3f
    drawCircle(
        color = Color(pet.spec.glowColor).copy(alpha = 0.25f),
        radius = 16f,
        center = Offset(pet.x, pet.y + bob)
    )
    drawImage(
        image = bmp,
        dstOffset = IntOffset((pet.x - 14f).toInt(), (pet.y - 14f + bob).toInt()),
        dstSize = IntSize(28, 28),
        filterQuality = FilterQuality.None
    )
}

private fun DrawScope.drawEnemies(engine: RoguelikeEngine) {
    for (e in engine.enemies) {
        val sprite = PixelSpriteAtlas.enemySprite(e.kind)
        val drawSize = (e.radius * 2.35f).toInt()
        // Shadow
        drawOval(
            color = Color.Black.copy(alpha = 0.42f),
            topLeft = Offset(e.x - e.radius * 0.8f, e.y + e.radius * 0.55f),
            size = Size(e.radius * 1.6f, e.radius * 0.5f)
        )
        if (e.isElite || e.isBoss) {
            drawCircle(
                color = if (e.isBoss) Color(0xFFFF2E63).copy(alpha = 0.26f) else Color(0xFFFFB830).copy(alpha = 0.24f),
                radius = e.radius * 1.25f,
                center = Offset(e.x, e.y)
            )
        }
        drawImage(
            image = sprite,
            dstOffset = IntOffset((e.x - drawSize / 2).toInt(), (e.y - drawSize / 2).toInt()),
            dstSize = IntSize(drawSize, drawSize),
            alpha = if (e.hitFlashTimer > 0f) 0.55f else 1f,
            filterQuality = FilterQuality.None
        )
        if (e.slowTimer > 0f) {
            drawCircle(color = Color(0xFF67E8F9).copy(alpha = 0.35f), radius = e.radius, center = Offset(e.x, e.y), style = Stroke(2f))
        }
        // Enemy HP bar (for damaged regular/elite enemies)
        if (!e.isBoss && e.hp < e.maxHp) {
            val ratio = (e.hp.toFloat() / e.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
            val bw = e.radius * 2f
            drawRect(color = Color(0xFF1A0F24), topLeft = Offset(e.x - bw / 2f, e.y - e.radius - 10f), size = Size(bw, 5f))
            drawRect(color = Color(0xFFFF2E63), topLeft = Offset(e.x - bw / 2f, e.y - e.radius - 10f), size = Size(bw * ratio, 5f))
        }
    }
}

private fun DrawScope.drawPlayer(engine: RoguelikeEngine) {
    val frame = engine.playerAnimTime.toInt() % 2
    val sprite = PixelSpriteAtlas.heroineSprite(engine.hero.id, engine.skinId, frame)
    val glow = Color(HeroCatalog.skinById(engine.skinId).palette.glow)

    // Shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(engine.playerX - 18f, engine.playerY + 14f),
        size = Size(36f, 11f)
    )

    // Skill aura ring
    if (engine.skillActiveTimer > 0f) {
        drawCircle(
            color = glow.copy(alpha = 0.35f),
            radius = 34f + sin(engine.elapsedTime * 18f) * 4f,
            center = Offset(engine.playerX, engine.playerY),
            style = Stroke(width = 3f)
        )
    }

    // Heroine sprite (flipped horizontally when facing left)
    val blinkAlpha = if (engine.invulnTimer > 0f && ((engine.elapsedTime * 24f).toInt() % 2 == 0)) 0.55f else 1f
    withTransform({
        if (engine.playerFacingLeft) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(engine.playerX, engine.playerY))
        }
    }) {
        drawImage(
            image = sprite,
            dstOffset = IntOffset((engine.playerX - 26f).toInt(), (engine.playerY - 30f).toInt()),
            dstSize = IntSize(52, 52),
            alpha = blinkAlpha,
            filterQuality = FilterQuality.None
        )
    }

    // Equipped weapon indicator pointing along aimAngle
    val wpnColor = Color(engine.activeWeapon.template.colorHex)
    val wx = engine.playerX + cos(engine.playerAimAngle) * 26f
    val wy = engine.playerY + sin(engine.playerAimAngle) * 26f
    drawLine(
        color = wpnColor,
        start = Offset(engine.playerX + cos(engine.playerAimAngle) * 10f, engine.playerY + sin(engine.playerAimAngle) * 10f),
        end = Offset(wx, wy),
        strokeWidth = 6f,
        cap = StrokeCap.Square
    )
    drawCircle(color = Color.White, radius = 3f, center = Offset(wx, wy))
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
            style = Stroke(width = 14f * alpha, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawProjectiles(engine: RoguelikeEngine) {
    for (p in engine.projectiles) {
        val c = Color(p.colorHex)
        if (p.isLaser) {
            val tailX = p.x - p.vx * 0.035f
            val tailY = p.y - p.vy * 0.035f
            drawLine(color = c.copy(alpha = 0.45f), start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 2.1f, cap = StrokeCap.Round)
            drawLine(color = Color.White, start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 0.8f, cap = StrokeCap.Round)
        } else {
            drawCircle(color = c.copy(alpha = 0.35f), radius = p.radius * 1.7f, center = Offset(p.x, p.y))
            drawCircle(color = c, radius = p.radius, center = Offset(p.x, p.y))
            drawCircle(color = Color.White, radius = p.radius * 0.45f, center = Offset(p.x, p.y))
        }
    }
}

private fun DrawScope.drawLightningBolts(engine: RoguelikeEngine) {
    for (b in engine.lightningBolts) {
        val midX = (b.x1 + b.x2) * 0.5f + sin(engine.elapsedTime * 50f) * 14f
        val midY = (b.y1 + b.y2) * 0.5f + cos(engine.elapsedTime * 50f) * 14f
        val c = Color(b.colorHex)
        drawLine(color = c, start = Offset(b.x1, b.y1), end = Offset(midX, midY), strokeWidth = 4f)
        drawLine(color = c, start = Offset(midX, midY), end = Offset(b.x2, b.y2), strokeWidth = 4f)
        drawLine(color = Color.White, start = Offset(b.x1, b.y1), end = Offset(midX, midY), strokeWidth = 1.5f)
        drawLine(color = Color.White, start = Offset(midX, midY), end = Offset(b.x2, b.y2), strokeWidth = 1.5f)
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
        floatingTextPaint.textSize = if (ft.isCrit) 22f else 16f
        drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, floatingTextPaint)
    }
}
