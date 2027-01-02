package com.example.game.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.catalog.HeroCatalog
import com.example.game.catalog.SkinFxStyle
import com.example.game.catalog.WeaponTrajectory
import com.example.game.engine.BossTelegraphKind
import com.example.game.engine.BulletVisualKind
import com.example.game.engine.HazardTileKind
import com.example.game.engine.HeroPoseMapper
import com.example.game.engine.OffscreenWorldTarget
import com.example.game.engine.PickupKind
import com.example.game.engine.PlayerActionState
import com.example.game.engine.ProjectileMotionKind
import com.example.game.engine.RoguelikeEngine
import com.example.game.engine.SkillFxTheme
import com.example.game.engine.computeOffscreenIndicators
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val floatingTextFillPaint = android.graphics.Paint().apply {
    isAntiAlias = false
    textAlign = android.graphics.Paint.Align.CENTER
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
}

private val floatingTextStrokePaint = android.graphics.Paint().apply {
    isAntiAlias = false
    textAlign = android.graphics.Paint.Align.CENTER
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
    style = android.graphics.Paint.Style.STROKE
    strokeWidth = 5f
    color = android.graphics.Color.BLACK
}

private val propLabelBgPaint = android.graphics.Paint().apply {
    isAntiAlias = false
    style = android.graphics.Paint.Style.FILL
    color = android.graphics.Color.argb(205, 10, 8, 22)
}

private val propLabelTextPaint = android.graphics.Paint().apply {
    isAntiAlias = false
    textAlign = android.graphics.Paint.Align.CENTER
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
    textSize = 13f
}

private val portalTitlePaint = android.graphics.Paint().apply {
    isAntiAlias = false
    textAlign = android.graphics.Paint.Align.CENTER
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
    textSize = 14f
}

private val portalSubPaint = android.graphics.Paint().apply {
    isAntiAlias = false
    textAlign = android.graphics.Paint.Align.CENTER
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
    textSize = 11f
}

/**
 * Full-bleed 2D high-detail pixel-art Canvas renderer with nearest-neighbor sprite blitting (FilterQuality.None),
 * bespoke custom-outfit skins, directional camera recoil, enemy hit-flash & squash, anime hit-crosses,
 * floor blood splatters, and full-screen crimson hurt/bleed vignette at 120Hz–240Hz.
 */
@Composable
fun GameCanvasRenderer(
    engine: RoguelikeEngine,
    frameTick: Long,
    powerSaveMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    remember(context) {
        PixelSpriteAtlas.init(context)
        true
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick
        if (size.width <= 1f || size.height <= 1f) return@Canvas

        // Snappy multi-frequency directional camera shake + recoil kick
        val shakeX = if (engine.screenShake > 0.15f) {
            (sin(engine.elapsedTime * 95f) * 0.7f + cos(engine.elapsedTime * 143f) * 0.3f) * engine.screenShake
        } else 0f
        val shakeY = if (engine.screenShake > 0.15f) {
            (cos(engine.elapsedTime * 87f) * 0.7f + sin(engine.elapsedTime * 131f) * 0.3f) * engine.screenShake
        } else 0f

        val scale = (size.height / 470f).coerceIn(0.95f, 2.5f)
        val camOffsetX = size.width * 0.5f - engine.cameraX * scale + (shakeX + engine.camKickX) * scale
        val camOffsetY = size.height * 0.5f - engine.cameraY * scale + (shakeY + engine.camKickY) * scale

        // Viewport frustum culling bounds in world coordinates (with 96px margin)
        val halfWorldW = (size.width * 0.5f) / scale + 96f
        val halfWorldH = (size.height * 0.5f) / scale + 96f
        val viewLeft = engine.cameraX - halfWorldW
        val viewRight = engine.cameraX + halfWorldW
        val viewTop = engine.cameraY - halfWorldH
        val viewBottom = engine.cameraY + halfWorldH

        drawRect(color = Color(engine.biome.floorBgHex))

        withTransform({
            translate(left = camOffsetX, top = camOffsetY)
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
        }) {
            drawDungeonFloorAndWalls(engine, viewLeft, viewRight, viewTop, viewBottom, powerSaveMode)
            drawHazardZones(engine)
            drawBossTelegraphs(engine)
            drawAimTrajectoryPreview(engine)
            drawFloorDecals(engine, viewLeft, viewRight, viewTop, viewBottom)
            drawGroundDrops(engine)
            drawPickups(engine, viewLeft, viewRight, viewTop, viewBottom, powerSaveMode)
            drawYSortedScene(engine, viewLeft, viewRight, viewTop, viewBottom)
            drawSkillCastRings(engine)
            drawMuzzleFlashes(engine)
            drawSlashArcs(engine)
            drawProjectiles(engine, viewLeft, viewRight, viewTop, viewBottom, powerSaveMode)
            drawHitImpacts(engine)
            drawLightningBolts(engine)
            drawParticles(engine, viewLeft, viewRight, viewTop, viewBottom)
            drawFloatingTexts(engine)
        }

        // Screen-space off-screen directional indicators (portal, anvil, merchant, chest, shrine, boss, last 1-3 enemies)
        drawOffscreenIndicators(engine, engine.cameraX, engine.cameraY, size.width, size.height, scale)

        // Screen-space visceral feedback overlays (blood vignette, splatter drops, hurt/crit flashes)
        drawScreenImpactOverlays(engine)
    }
}

private fun DrawScope.drawOffscreenIndicators(
    engine: RoguelikeEngine,
    camX: Float,
    camY: Float,
    screenW: Float,
    screenH: Float,
    worldScale: Float
) {
    val safeScale = worldScale.coerceAtLeast(0.5f)
    val targets = ArrayList<OffscreenWorldTarget>(8)
    for (prop in engine.props) {
        if (prop.used) continue
        val (hex, label) = when (prop.kind) {
            "portal" -> when {
                prop.isBossPortal || prop.routeKind?.isBossLair == true -> 0xFFFFD166.toInt() to "王"
                prop.routeKind?.isUnknown == true -> 0xFFA855F7.toInt() to "?"
                else -> (prop.routeKind?.accentHex ?: 0xFF00F0FF.toInt()) to "门"
            }
            "anvil" -> 0xFFFFB830.toInt() to "炉"
            "merchant" -> 0xFF2EE59D.toInt() to "商"
            "chest" -> 0xFFFFD166.toInt() to "箱"
            else -> 0xFFC084FC.toInt() to "坛"
        }
        targets.add(OffscreenWorldTarget(prop.x, prop.y, hex, label))
    }
    for (e in engine.enemies) {
        if (e.isBoss) {
            targets.add(OffscreenWorldTarget(e.x, e.y, 0xFFFF2448.toInt(), "王"))
        }
    }
    if (engine.enemies.size in 1..3) {
        for (e in engine.enemies) {
            if (!e.isBoss) {
                targets.add(OffscreenWorldTarget(e.x, e.y, 0xFFFF4D6D.toInt(), ""))
            }
        }
    }
    val indicators = computeOffscreenIndicators(
        worldTargets = targets,
        camX = camX,
        camY = camY,
        screenW = screenW / safeScale,
        screenH = screenH / safeScale,
        marginPx = 38f / safeScale
    )
    if (indicators.isEmpty()) return
    val pulse = 0.72f + 0.28f * sin(engine.elapsedTime * 7f)
    for (ind in indicators) {
        val sx = ind.screenX * safeScale
        val sy = ind.screenY * safeScale
        val c = Color(ind.colorHex)
        val deg = Math.toDegrees(ind.angleRad.toDouble()).toFloat()
        withTransform({
            translate(left = sx, top = sy)
            rotate(degrees = deg, pivot = Offset.Zero)
        }) {
            val tri = Path().apply {
                moveTo(14f, 0f)
                lineTo(-8f, -9f)
                lineTo(-4f, 0f)
                lineTo(-8f, 9f)
                close()
            }
            drawPath(tri, color = Color(0xFF090612).copy(alpha = 0.85f), style = Stroke(width = 4.5f))
            drawPath(tri, color = c.copy(alpha = pulse))
        }
        drawCircle(
            color = c.copy(alpha = 0.92f * pulse),
            radius = 3.5f,
            center = Offset(sx, sy)
        )
    }
}

private fun DrawScope.drawDungeonFloorAndWalls(
    engine: RoguelikeEngine,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    powerSaveMode: Boolean
) {
    val biome = engine.biome
    val tileSize = 64f
    val wall = engine.wallThickness
    val tileDark = Color(biome.tileDarkHex)
    val tileLight = Color(biome.tileLightHex)
    val wallColor = Color(biome.wallHex)
    val accent = Color(biome.accentHex)

    drawRect(
        color = wallColor,
        topLeft = Offset.Zero,
        size = Size(engine.worldWidth, engine.worldHeight)
    )

    val cols = ((engine.worldWidth - wall * 2) / tileSize).toInt() + 1
    val rows = ((engine.worldHeight - wall * 2) / tileSize).toInt() + 1
    val cStart = (((viewLeft - wall) / tileSize).toInt() - 1).coerceIn(0, cols)
    val cEnd = (((viewRight - wall) / tileSize).toInt() + 1).coerceIn(0, cols)
    val rStart = (((viewTop - wall) / tileSize).toInt() - 1).coerceIn(0, rows)
    val rEnd = (((viewBottom - wall) / tileSize).toInt() + 1).coerceIn(0, rows)
    val biomeTiles = PixelSpriteAtlas.biomeFloorTiles(biome.id)

    for (r in rStart until rEnd) {
        for (c in cStart until cEnd) {
            val tx = wall + c * tileSize
            val ty = wall + r * tileSize
            val w = (engine.worldWidth - wall - tx).coerceAtMost(tileSize)
            val h = (engine.worldHeight - wall - ty).coerceAtMost(tileSize)
            if (w <= 0f || h <= 0f) continue
            val hash = ((r * 31 + c * 17) and 0x7FFF)
            val tileIdx = when {
                hash % 11 == 0 -> 2
                hash % 5 == 0 -> 1
                else -> 0
            }.coerceIn(0, biomeTiles.lastIndex)
            drawImage(
                image = biomeTiles[tileIdx],
                dstOffset = IntOffset(tx.toInt(), ty.toInt()),
                dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.None
            )
        }
    }

    // Crisp wall inner edge drop shadow for 2.5D depth
    drawRect(
        color = Color.Black.copy(alpha = 0.42f),
        topLeft = Offset(wall, wall),
        size = Size(engine.worldWidth - wall * 2, 16f)
    )
    drawRect(
        color = Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(wall, wall),
        size = Size(12f, engine.worldHeight - wall * 2)
    )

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

    val flicker = 0.85f + 0.15f * sin(engine.elapsedTime * 14f)
    val brazierPositions = listOf(
        Offset(wall + 24f, wall + 24f),
        Offset(engine.worldWidth - wall - 24f, wall + 24f),
        Offset(wall + 24f, engine.worldHeight - wall - 24f),
        Offset(engine.worldWidth - wall - 24f, engine.worldHeight - wall - 24f)
    )
    for (pos in brazierPositions) {
        if (!powerSaveMode) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.28f * flicker), Color.Transparent),
                    center = pos,
                    radius = 96f * flicker
                ),
                radius = 96f * flicker,
                center = pos
            )
        }
        drawCircle(color = Color(0xFF1A1426), radius = 10f, center = pos)
        drawCircle(color = accent.copy(alpha = 0.9f), radius = 5f * flicker, center = pos)
    }
}

private fun DrawScope.drawHazardZones(engine: RoguelikeEngine) {
    if (engine.hazardZones.isEmpty()) return
    val t = engine.elapsedTime
    for (hz in engine.hazardZones) {
        val cx = hz.x
        val cy = hz.y
        val r = hz.radius
        val fadeAlpha = if (hz.lifeTimer > 0f && hz.lifeTimer < 1.2f) {
            (hz.lifeTimer / 1.2f).coerceIn(0f, 1f)
        } else 1f
        val frameSpeed = if (hz.kind == HazardTileKind.BOOST) 5.5f else 3.2f
        val frame = ((t * frameSpeed).toInt() + (cx.toInt() / 17)) and 1
        val bmp = PixelSpriteAtlas.hazardTileSprite(hz.kind, frame)
        drawImage(
            image = bmp,
            dstOffset = IntOffset((cx - r).toInt(), (cy - r).toInt()),
            dstSize = IntSize((r * 2f).toInt(), (r * 2f).toInt()),
            alpha = 0.88f * fadeAlpha,
            filterQuality = FilterQuality.None
        )

        val seed = cx.toInt() * 31 + cy.toInt() * 17
        when (hz.kind) {
            HazardTileKind.LAVA -> {
                // 3 expanding crisp pixel lava bubbles on the surface
                for (b in 0 until 3) {
                    val phase = ((t * 0.85f + b * 0.33f + (seed and 7) * 0.11f) % 1f)
                    val ang = b * 2.1f + (seed and 3) * 0.5f
                    val dist = r * (0.24f + (b % 2) * 0.28f)
                    val bx = cx + cos(ang) * dist
                    val by = cy + sin(ang) * dist
                    val sz = 5f + phase * 9f
                    drawRect(
                        color = Color(0xFFFFD166).copy(alpha = (1f - phase) * 0.85f * fadeAlpha),
                        topLeft = Offset(bx - sz * 0.5f, by - sz * 0.5f),
                        size = Size(sz, sz),
                        style = Stroke(width = 2f)
                    )
                }
                // 9 rising square pixel embers/flames (yellow -> orange -> crimson)
                for (k in 0 until 9) {
                    val life = ((t * (0.75f + (k % 3) * 0.22f) + k * 0.17f + (seed and 15) * 0.05f) % 1f)
                    val ang = k * 0.72f + (seed and 7) * 0.3f
                    val dist = r * (0.14f + ((k * 37) % 10) * 0.068f)
                    val px = cx + cos(ang) * dist + sin(t * 6f + k) * 4f
                    val py = cy + sin(ang) * (dist * 0.72f) - life * (28f + (k % 3) * 12f)
                    val sz = (7f - life * 3f).coerceAtLeast(3.5f)
                    val col = when {
                        life < 0.35f -> Color(0xFFFFE066)
                        life < 0.70f -> Color(0xFFFF6B35)
                        else -> Color(0xFFFF2E63)
                    }.copy(alpha = (1f - life) * 0.92f * fadeAlpha)
                    drawRect(
                        color = col,
                        topLeft = Offset(px - sz * 0.5f, py - sz * 0.5f),
                        size = Size(sz, sz)
                    )
                }
            }

            HazardTileKind.FROST -> {
                // 9 swirling crisp pixel snowflake/ice crystal squares & plus glints
                for (k in 0 until 9) {
                    val phase = t * (0.9f + (k % 3) * 0.25f) + k * 0.7f + (seed and 7) * 0.2f
                    val orbitR = r * (0.20f + ((k * 23) % 10) * 0.065f)
                    val px = cx + cos(phase) * orbitR
                    val py = cy + sin(phase * 1.1f) * (orbitR * 0.85f) - abs(sin(t * 1.8f + k)) * 14f
                    val twinkle = (0.45f + 0.55f * sin(t * 5.2f + k * 1.7f)).coerceIn(0.2f, 1f) * fadeAlpha
                    val sz = if (k % 3 == 0) 6f else 4f
                    val col = when (k % 3) {
                        0 -> Color(0xFFFFFFFF)
                        1 -> Color(0xFFBAE6FD)
                        else -> Color(0xFF38BDF8)
                    }.copy(alpha = twinkle)
                    drawRect(
                        color = col,
                        topLeft = Offset(px - sz * 0.5f, py - sz * 0.5f),
                        size = Size(sz, sz)
                    )
                    if (k % 3 == 0) {
                        // Crisp pixel '+' snowflake glint
                        drawRect(color = col.copy(alpha = twinkle * 0.75f), topLeft = Offset(px - sz * 1.1f, py - 1.5f), size = Size(sz * 2.2f, 3f))
                        drawRect(color = col.copy(alpha = twinkle * 0.75f), topLeft = Offset(px - 1.5f, py - sz * 1.1f), size = Size(3f, sz * 2.2f))
                    }
                }
            }

            HazardTileKind.BOOST -> {
                // 8 upward-streaming pixel wind bars & emerald-cyan sparks clearly conveying speed boost
                for (k in 0 until 8) {
                    val progress = ((t * (1.35f + (k % 3) * 0.3f) + k * 0.14f + (seed and 7) * 0.07f) % 1f)
                    val laneX = cx + ((k - 3.5f) / 4.2f) * (r * 0.82f)
                    val py = cy + r * 0.72f - progress * (r * 1.58f)
                    val alpha = sin(progress * PI.toFloat()).coerceIn(0f, 1f) * 0.92f * fadeAlpha
                    val col = when (k % 3) {
                        0 -> Color(0xFFA7F3D0)
                        1 -> Color(0xFF34D399)
                        else -> Color(0xFF00F0FF)
                    }.copy(alpha = alpha)
                    val bw = if (k % 2 == 0) 4f else 3f
                    val bh = if (k % 2 == 0) 12f else 9f
                    drawRect(
                        color = col,
                        topLeft = Offset(laneX - bw * 0.5f, py - bh * 0.5f),
                        size = Size(bw, bh)
                    )
                    if (k % 2 == 0) {
                        drawRect(
                            color = Color.White.copy(alpha = alpha * 0.8f),
                            topLeft = Offset(laneX - 2f, py - bh * 0.5f - 2f),
                            size = Size(4f, 4f)
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawFloorDecals(
    engine: RoguelikeEngine,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float
) {
    for (d in engine.floorDecals) {
        if (d.x < viewLeft || d.x > viewRight || d.y < viewTop || d.y > viewBottom) continue
        val alpha = (d.life / d.maxLife).coerceIn(0f, 1f) * 0.62f
        val c = Color(d.colorHex)
        drawOval(
            color = c.copy(alpha = alpha),
            topLeft = Offset(d.x - d.radius, d.y - d.radius * 0.62f),
            size = Size(d.radius * 2f, d.radius * 1.24f)
        )
        drawCircle(
            color = c.copy(alpha = alpha * 0.78f),
            radius = d.radius * 0.36f,
            center = Offset(d.x + d.radius * 0.85f, d.y - d.radius * 0.35f)
        )
        drawCircle(
            color = c.copy(alpha = alpha * 0.65f),
            radius = d.radius * 0.24f,
            center = Offset(d.x - d.radius * 0.78f, d.y + d.radius * 0.42f)
        )
    }
}

private fun DrawScope.drawBossTelegraphs(engine: RoguelikeEngine) {
    if (engine.bossTelegraphs.isEmpty()) return
    for (tg in engine.bossTelegraphs) {
        val progress = (1f - tg.timer / tg.maxTimer.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
        val safeRadius = tg.radius.coerceAtLeast(4f)
        val c = Color(tg.colorHex)
        when (tg.kind) {
            BossTelegraphKind.CIRCLE_BLAST -> {
                val center = Offset(tg.x, tg.y)
                drawCircle(color = c.copy(alpha = (0.16f + progress * 0.16f).coerceIn(0f, 1f)), radius = safeRadius, center = center)
                drawCircle(color = c.copy(alpha = 0.34f), radius = (safeRadius * progress).coerceAtLeast(1f), center = center)
                drawCircle(color = c.copy(alpha = 0.85f), radius = safeRadius, center = center, style = Stroke(width = 3f))
            }
            BossTelegraphKind.LASER_BEAM -> {
                val start = Offset(tg.x, tg.y)
                val end = Offset(tg.endX, tg.endY)
                drawLine(color = c.copy(alpha = 0.22f + progress * 0.32f), start = start, end = end, strokeWidth = tg.radius * 2f * (0.35f + progress * 0.65f), cap = StrokeCap.Round)
                drawLine(color = Color.White.copy(alpha = 0.45f + progress * 0.5f), start = start, end = end, strokeWidth = 2.5f + progress * 4f, cap = StrokeCap.Round)
            }
            BossTelegraphKind.CHARGE_LANE -> {
                val start = Offset(tg.x, tg.y)
                val end = Offset(tg.endX, tg.endY)
                drawLine(color = c.copy(alpha = 0.18f + progress * 0.22f), start = start, end = end, strokeWidth = tg.radius * 2f, cap = StrokeCap.Round)
                drawLine(color = c.copy(alpha = 0.82f), start = start, end = end, strokeWidth = 3f, cap = StrokeCap.Round)
                drawCircle(color = c.copy(alpha = 0.7f), radius = tg.radius * 0.45f, center = end, style = Stroke(width = 2.5f))
            }
            BossTelegraphKind.RING_SHOCKWAVE -> {
                val center = Offset(tg.x, tg.y)
                val innerR = tg.innerRadius.coerceIn(0f, safeRadius - 4f)
                val ringW = (safeRadius - innerR).coerceAtLeast(4f)
                val midR = innerR + ringW * 0.5f
                drawCircle(
                    color = c.copy(alpha = (0.18f + progress * 0.26f).coerceIn(0f, 0.55f)),
                    radius = midR,
                    center = center,
                    style = Stroke(width = ringW)
                )
                drawCircle(color = c.copy(alpha = 0.90f), radius = safeRadius, center = center, style = Stroke(width = 3.2f))
                if (innerR > 4f) {
                    drawCircle(color = Color(0xFF2EE59D).copy(alpha = 0.85f), radius = innerR, center = center, style = Stroke(width = 2.6f))
                }
                val waveR = innerR + ringW * progress
                drawCircle(color = Color.White.copy(alpha = 0.55f + progress * 0.40f), radius = waveR, center = center, style = Stroke(width = 2.5f))
            }
            BossTelegraphKind.DELAYED_MINE -> {
                val center = Offset(tg.x, tg.y)
                val pulse = 0.65f + 0.35f * sin(engine.elapsedTime * 16f)
                drawCircle(color = c.copy(alpha = (0.14f + progress * 0.22f).coerceIn(0f, 0.45f)), radius = safeRadius, center = center)
                drawCircle(color = c.copy(alpha = 0.82f), radius = safeRadius, center = center, style = Stroke(width = 2.6f))
                drawArc(
                    color = Color.White.copy(alpha = 0.92f),
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = Offset(tg.x - 16f, tg.y - 16f),
                    size = Size(32f, 32f),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
                drawRect(
                    color = c.copy(alpha = pulse),
                    topLeft = Offset(tg.x - 9f, tg.y - 9f),
                    size = Size(18f, 18f)
                )
                drawRect(
                    color = Color.White.copy(alpha = pulse),
                    topLeft = Offset(tg.x - 4f, tg.y - 4f),
                    size = Size(8f, 8f)
                )
            }
        }
    }
}

/**
 * Live manual aiming trajectory preview driven 100% by `engine.computeAimTrajectoryPlan(...)`
 * so the indicator ALWAYS matches actual projectile count, spread, range, bounces, awakenings,
 * secondary missiles, and multi-target lob/terrain drops!
 */
private fun DrawScope.drawAimTrajectoryPreview(engine: RoguelikeEngine) {
    if (!engine.isManualAiming) return
    val wpn = engine.activeWeapon
    val plan = engine.computeAimTrajectoryPlan(
        aimAngle = engine.playerAimAngle,
        distRatio = if (engine.aimStickDistance > 0.15f) engine.aimStickDistance else 0.72f,
        chargeAmt = engine.chargeRatio
    )
    val traj = plan.trajectory
    val px = engine.playerX
    val py = engine.playerY
    val angle = engine.playerAimAngle
    val cancelTint = engine.aimInCancelZone && traj.releaseToFire
    val baseColor = if (cancelTint) Color(0xFFFF4D6D) else Color(wpn.template.colorHex)
    val guideWhite = if (cancelTint) Color(0xFFFF99AA) else Color.White
    val ghostAmber = Color(0xFFFFE066)
    val minX = engine.wallThickness
    val maxX = engine.worldWidth - engine.wallThickness
    val minY = engine.wallThickness
    val maxY = engine.worldHeight - engine.wallThickness

    fun drawRicochetBouncePreview(startX: Float, startY: Float, rayAng: Float, maxLen: Float, color: Color, alpha: Float, width: Float) {
        val dx = cos(rayAng)
        val dy = sin(rayAng)
        var tHit = maxLen
        var hitVertical = false
        if (dx > 0.0001f) {
            val tx = (maxX - startX) / dx
            if (tx in 20f..tHit) { tHit = tx; hitVertical = true }
        } else if (dx < -0.0001f) {
            val tx = (minX - startX) / dx
            if (tx in 20f..tHit) { tHit = tx; hitVertical = true }
        }
        if (dy > 0.0001f) {
            val ty = (maxY - startY) / dy
            if (ty in 20f..tHit) { tHit = ty; hitVertical = false }
        } else if (dy < -0.0001f) {
            val ty = (minY - startY) / dy
            if (ty in 20f..tHit) { tHit = ty; hitVertical = false }
        }
        val hx = startX + dx * tHit
        val hy = startY + dy * tHit
        drawLine(color = color.copy(alpha = alpha), start = Offset(startX + dx * 24f, startY + dy * 24f), end = Offset(hx, hy), strokeWidth = width, cap = StrokeCap.Round)
        val remain = maxLen - tHit
        if (remain > 28f) {
            val rdx = if (hitVertical) -dx else dx
            val rdy = if (hitVertical) dy else -dy
            val rx = (hx + rdx * remain).coerceIn(minX, maxX)
            val ry = (hy + rdy * remain).coerceIn(minY, maxY)
            drawCircle(color = ghostAmber.copy(alpha = 0.85f), radius = 5f, center = Offset(hx, hy))
            val segs = 6
            for (k in 1..segs) {
                val f = k.toFloat() / segs.toFloat()
                drawCircle(color = color.copy(alpha = alpha * 0.72f), radius = 2.6f, center = Offset(hx + (rx - hx) * f, hy + (ry - hy) * f))
            }
        } else {
            drawCircle(color = color.copy(alpha = 0.85f), radius = 6f, center = Offset(hx, hy))
        }
    }

    fun drawCurvedRay(ray: com.example.game.engine.AimRaySpec, tint: Color, isDashedGhost: Boolean) {
        val previewLen = (ray.length * 0.80f).coerceAtLeast(180f)
        val perpX = -sin(ray.angleRad)
        val perpY = cos(ray.angleRad)
        val steps = if (isDashedGhost) 10 else 16
        for (i in 1..steps) {
            val t = i.toFloat() / steps.toFloat()
            if (ray.isBoomerang) {
                val bend = sin(t * PI.toFloat()) * (ray.waveAmplitude * 0.65f).coerceIn(48f, 92f)
                val ox = px + cos(ray.angleRad) * (previewLen * t) + perpX * bend
                val oy = py + sin(ray.angleRad) * (previewLen * t) + perpY * bend
                drawCircle(color = tint.copy(alpha = if (isDashedGhost) 0.42f else 0.75f), radius = if (isDashedGhost) 3.4f else 4.2f, center = Offset(ox, oy))
                if (!isDashedGhost && i % 2 == 0) {
                    val rx = px + cos(ray.angleRad) * (previewLen * t) - perpX * (bend * 0.48f)
                    val ry = py + sin(ray.angleRad) * (previewLen * t) - perpY * (bend * 0.48f)
                    drawCircle(color = guideWhite.copy(alpha = 0.42f), radius = 2.8f, center = Offset(rx, ry))
                }
            } else {
                val wave = sin(t * 10f + ray.wavePhase) * (ray.waveAmplitude * 0.14f).coerceIn(18f, 36f)
                val wx = px + cos(ray.angleRad) * (previewLen * t) + perpX * wave
                val wy = py + sin(ray.angleRad) * (previewLen * t) + perpY * wave
                drawCircle(color = tint.copy(alpha = if (isDashedGhost) 0.40f else 0.75f), radius = if (isDashedGhost) 3.0f else 3.8f, center = Offset(wx, wy))
            }
        }
    }

    fun drawHomingRay(ray: com.example.game.engine.AimRaySpec, tint: Color, isDashedGhost: Boolean) {
        val previewLen = (ray.length * 0.72f).coerceAtLeast(180f)
        var lockedX = px + cos(ray.angleRad) * previewLen
        var lockedY = py + sin(ray.angleRad) * previewLen
        var bestScore = Float.MAX_VALUE
        for (e in engine.enemies) {
            val d = hypot(e.x - px, e.y - py)
            if (d < ray.length * 1.15f) {
                val a = atan2(e.y - py, e.x - px)
                var diff = a - ray.angleRad
                while (diff > PI) diff -= (2 * PI).toFloat()
                while (diff < -PI) diff += (2 * PI).toFloat()
                if (abs(diff) < 0.78f && d < bestScore) {
                    bestScore = d
                    lockedX = e.x
                    lockedY = e.y
                }
            }
        }
        val ctrlX = px + cos(ray.angleRad) * (previewLen * 0.45f)
        val ctrlY = py + sin(ray.angleRad) * (previewLen * 0.45f)
        val steps = if (isDashedGhost) 7 else 10
        for (i in 1..steps) {
            val t = i.toFloat() / steps.toFloat()
            val inv = 1f - t
            val bx = inv * inv * px + 2 * inv * t * ctrlX + t * t * lockedX
            val by = inv * inv * py + 2 * inv * t * ctrlY + t * t * lockedY
            drawCircle(color = tint.copy(alpha = if (isDashedGhost) 0.42f else 0.75f), radius = if (isDashedGhost) 2.9f else 3.6f, center = Offset(bx, by))
        }
        if (!isDashedGhost) {
            drawCircle(color = baseColor.copy(alpha = 0.78f), radius = 18f, center = Offset(lockedX, lockedY), style = Stroke(width = 2.6f))
        }
    }

    when (traj) {
        WeaponTrajectory.MELEE_CLEAVE -> {
            val arcR = plan.meleeArcRadius
            val deg = Math.toDegrees(angle.toDouble()).toFloat()
            if (plan.meleeIs360) {
                drawCircle(color = baseColor.copy(alpha = 0.16f), radius = arcR, center = Offset(px, py))
                drawCircle(color = guideWhite.copy(alpha = 0.75f), radius = arcR, center = Offset(px, py), style = Stroke(width = 3.5f))
                for (ray in plan.mainRays) drawCurvedRay(ray, guideWhite, isDashedGhost = false)
            } else {
                drawArc(
                    color = baseColor.copy(alpha = 0.24f),
                    startAngle = deg - 65f,
                    sweepAngle = 130f,
                    useCenter = true,
                    topLeft = Offset(px - arcR, py - arcR),
                    size = Size(arcR * 2f, arcR * 2f)
                )
                drawArc(
                    color = guideWhite.copy(alpha = 0.82f),
                    startAngle = deg - 65f,
                    sweepAngle = 130f,
                    useCenter = false,
                    topLeft = Offset(px - arcR, py - arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
                for (ray in plan.mainRays) {
                    val ex = px + cos(ray.angleRad) * (ray.length * 0.72f)
                    val ey = py + sin(ray.angleRad) * (ray.length * 0.72f)
                    drawLine(color = baseColor.copy(alpha = 0.30f), start = Offset(px, py), end = Offset(ex, ey), strokeWidth = 14f, cap = StrokeCap.Round)
                    drawLine(color = guideWhite.copy(alpha = 0.85f), start = Offset(px + cos(ray.angleRad) * 24f, py + sin(ray.angleRad) * 24f), end = Offset(ex, ey), strokeWidth = 3f, cap = StrokeCap.Round)
                }
            }
        }
        WeaponTrajectory.LOB_THROW, WeaponTrajectory.TERRAIN_SHAPER -> {
            for (target in plan.lobTargets) {
                val tx = target.targetX
                val ty = target.targetY
                val blastR = target.blastRadius
                val steps = 11
                for (i in 1 until steps) {
                    val t = i.toFloat() / steps.toFloat()
                    val ax = px + (tx - px) * t
                    val ay = py + (ty - py) * t - sin(t * PI.toFloat()) * 78f
                    drawCircle(color = guideWhite.copy(alpha = 0.70f), radius = 3.8f, center = Offset(ax, ay))
                }
                drawCircle(color = baseColor.copy(alpha = 0.20f), radius = blastR, center = Offset(tx, ty))
                drawCircle(color = guideWhite.copy(alpha = 0.84f), radius = blastR, center = Offset(tx, ty), style = Stroke(width = 3.2f))
                drawCircle(color = baseColor.copy(alpha = 0.85f), radius = 8.5f, center = Offset(tx, ty))
                if (target.isTerrainShaper) {
                    drawRect(
                        color = Color(0xFF2EE59D).copy(alpha = 0.55f),
                        topLeft = Offset(tx - 38f, ty - 20f),
                        size = Size(76f, 40f),
                        style = Stroke(width = 2.5f)
                    )
                }
            }
            for (gt in plan.chanceGhostLobTargets) {
                drawCircle(color = ghostAmber.copy(alpha = 0.34f), radius = gt.blastRadius, center = Offset(gt.targetX, gt.targetY), style = Stroke(width = 2f))
            }
        }
        WeaponTrajectory.CHARGE_BEAM -> {
            val ch = engine.chargeRatio.coerceIn(0f, 1f)
            val outerW = (24f - ch * 11f).coerceAtLeast(10f)
            for (ray in plan.mainRays) {
                val ex = px + cos(ray.angleRad) * (ray.length * 0.80f)
                val ey = py + sin(ray.angleRad) * (ray.length * 0.80f)
                drawLine(color = baseColor.copy(alpha = 0.20f + ch * 0.28f), start = Offset(px, py), end = Offset(ex, ey), strokeWidth = outerW, cap = StrokeCap.Round)
                drawLine(color = guideWhite.copy(alpha = 0.55f + ch * 0.45f), start = Offset(px, py), end = Offset(ex, ey), strokeWidth = 3f + ch * 4.5f, cap = StrokeCap.Round)
            }
            drawArc(
                color = if (ch >= 0.92f) Color(0xFFFFD166) else baseColor,
                startAngle = -90f,
                sweepAngle = 360f * ch,
                useCenter = false,
                topLeft = Offset(px - 36f, py - 36f),
                size = Size(72f, 72f),
                style = Stroke(width = 4.5f, cap = StrokeCap.Round)
            )
        }
        WeaponTrajectory.CURVED_WAVE -> {
            for (ray in plan.mainRays) {
                drawCurvedRay(ray, if (ray.isBoomerang) baseColor else guideWhite, isDashedGhost = false)
            }
        }
        WeaponTrajectory.STRAIGHT_RAPID, WeaponTrajectory.SPREAD_FAN, WeaponTrajectory.HOMING_SEEKER -> {
            val previewR = (plan.effectiveRange * 0.72f).coerceAtLeast(180f)
            if (plan.mainRays.size >= 2) {
                val minDeg = Math.toDegrees(plan.mainRays.first().angleRad.toDouble()).toFloat()
                val maxDeg = Math.toDegrees(plan.mainRays.last().angleRad.toDouble()).toFloat()
                val sweep = (maxDeg - minDeg).coerceAtLeast(8f)
                drawArc(
                    color = baseColor.copy(alpha = 0.14f),
                    startAngle = minDeg - 2f,
                    sweepAngle = sweep + 4f,
                    useCenter = true,
                    topLeft = Offset(px - previewR, py - previewR),
                    size = Size(previewR * 2f, previewR * 2f)
                )
            }
            for (ray in plan.mainRays) {
                when {
                    ray.isHoming -> drawHomingRay(ray, guideWhite, isDashedGhost = false)
                    ray.bounces > 0 -> drawRicochetBouncePreview(px, py, ray.angleRad, ray.length * 0.85f, guideWhite, 0.72f, 2.8f)
                    else -> {
                        val len = ray.length * 0.72f
                        val ex = px + cos(ray.angleRad) * len
                        val ey = py + sin(ray.angleRad) * len
                        if (plan.mainRays.size == 1) {
                            drawLine(color = baseColor.copy(alpha = 0.22f), start = Offset(px + cos(ray.angleRad) * 24f, py + sin(ray.angleRad) * 24f), end = Offset(ex, ey), strokeWidth = 20f, cap = StrokeCap.Round)
                        }
                        drawLine(color = guideWhite.copy(alpha = 0.68f), start = Offset(px + cos(ray.angleRad) * 24f, py + sin(ray.angleRad) * 24f), end = Offset(ex, ey), strokeWidth = 2.8f, cap = StrokeCap.Round)
                        drawCircle(color = guideWhite.copy(alpha = 0.86f), radius = 5.5f, center = Offset(ex, ey))
                    }
                }
            }
        }
    }

    // Secondary guaranteed bonus projectiles (awakening waves, Lumina finisher, periodic homing missiles, Supreme rift waves)
    for (sRay in plan.secondaryRays) {
        when {
            sRay.isHoming -> drawHomingRay(sRay, ghostAmber, isDashedGhost = true)
            sRay.isBoomerang || sRay.waveAmplitude > 0f -> drawCurvedRay(sRay, ghostAmber, isDashedGhost = true)
            else -> {
                val len = sRay.length * 0.68f
                val ex = px + cos(sRay.angleRad) * len
                val ey = py + sin(sRay.angleRad) * len
                for (k in 1..8) {
                    val f = k / 8f
                    drawCircle(color = ghostAmber.copy(alpha = 0.58f), radius = 3.2f, center = Offset(px + (ex - px) * f, py + (ey - py) * f))
                }
            }
        }
    }

    // Fractional multishot chance indicator (subtle translucent amber dashed preview)
    for (gRay in plan.chanceGhostRays) {
        when {
            gRay.isHoming -> drawHomingRay(gRay, ghostAmber, isDashedGhost = true)
            gRay.isBoomerang || gRay.waveAmplitude > 0f -> drawCurvedRay(gRay, ghostAmber, isDashedGhost = true)
            else -> {
                val len = gRay.length * 0.72f
                val ex = px + cos(gRay.angleRad) * len
                val ey = py + sin(gRay.angleRad) * len
                for (k in 1..9) {
                    val f = k / 9f
                    drawCircle(color = ghostAmber.copy(alpha = 0.42f), radius = 2.6f, center = Offset(px + (ex - px) * f, py + (ey - py) * f))
                }
            }
        }
    }
}

private fun DrawScope.drawYSortedScene(
    engine: RoguelikeEngine,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float
) {
    // Ground-layer casts for props & obstacles stay underneath sprites
    val obstacleBmp = PixelSpriteAtlas.biomeObstacleTile(engine.biome.id)
    drawAfterimages(engine)
    val items = ArrayList<Pair<Float, () -> Unit>>(engine.obstacles.size + engine.props.size + engine.enemies.size + engine.remoteTeammates.size + 2)
    for (o in engine.obstacles) {
        if (o.x + o.w < viewLeft || o.x > viewRight || o.y + o.h < viewTop || o.y > viewBottom) continue
        items.add((o.y + o.h) to { drawSingleObstacle(o, obstacleBmp) })
    }
    for (prop in engine.props) {
        if (prop.used && prop.kind != "anvil" && prop.kind != "chest") continue
        items.add((prop.y + 18f) to { drawSingleProp(engine, prop) })
    }
    for (mate in engine.remoteTeammates) {
        items.add((mate.y + 24f) to { drawSingleRemoteTeammate(engine, mate) })
    }
    for (e in engine.enemies) {
        items.add((e.y + e.radius) to { drawSingleEnemy(engine, e) })
    }
    items.add((engine.pet.y + 16f) to { drawPet(engine) })
    items.add((engine.playerY + 26f) to { drawPlayer(engine) })
    items.sortBy { it.first }
    for (entry in items) {
        entry.second.invoke()
    }
}

private fun DrawScope.drawSingleObstacle(
    o: com.example.game.engine.ObstacleRect,
    obstacleBmp: androidx.compose.ui.graphics.ImageBitmap
) {
    if (o.isCrystalWall) {
        drawRect(color = Color(0xFF00F0FF).copy(alpha = 0.28f), topLeft = Offset(o.x - 4f, o.y - 4f), size = Size(o.w + 8f, o.h + 8f))
        drawRect(color = Color(0xFF123B54), topLeft = Offset(o.x, o.y), size = Size(o.w, o.h))
        drawRect(color = Color(0xFF67E8F9), topLeft = Offset(o.x, o.y), size = Size(o.w, o.h), style = Stroke(width = 3f))
        drawLine(color = Color.White.copy(alpha = 0.75f), start = Offset(o.x + 6f, o.y + 6f), end = Offset(o.x + o.w - 6f, o.y + 6f), strokeWidth = 2.5f)
        return
    }
    drawRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(o.x + 8f, o.y + 10f),
        size = Size(o.w, o.h)
    )
    drawImage(
        image = obstacleBmp,
        dstOffset = IntOffset(o.x.toInt(), (o.y - 10f).toInt()),
        dstSize = IntSize(o.w.toInt().coerceAtLeast(1), (o.h + 10f).toInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.None
    )
}

private fun DrawScope.drawPropTag(x: Float, y: Float, text: String, accentHex: Int) {
    val width = (text.length * 14f + 16f).coerceAtLeast(48f)
    val left = x - width * 0.5f
    val top = y - 18f
    drawContext.canvas.nativeCanvas.drawRect(left, top, left + width, top + 20f, propLabelBgPaint)
    drawRect(color = Color(accentHex).copy(alpha = 0.85f), topLeft = Offset(left, top), size = Size(width, 20f), style = Stroke(width = 1.5f))
    propLabelTextPaint.color = accentHex
    drawContext.canvas.nativeCanvas.drawText(text, x, top + 14.5f, propLabelTextPaint)
}

private fun estimateVisualTextWidth(text: String, cjkPx: Float, asciiPx: Float): Float =
    text.sumOf { ch -> (if (ch.code > 127) cjkPx else asciiPx).toDouble() }.toFloat()

private fun DrawScope.drawPortalSign(
    x: Float,
    y: Float,
    title: String,
    subtitle: String,
    accentHex: Int,
    isBossPortal: Boolean
) {
    val titleW = estimateVisualTextWidth(title, 15.5f, 9.2f)
    val subW = estimateVisualTextWidth(subtitle, 12.2f, 7.2f)
    val width = maxOf(titleW, subW, if (isBossPortal) 156f else 112f) + 20f
    val height = if (subtitle.isNotBlank()) 39f else 23f
    val left = x - width * 0.5f
    val top = y - height
    drawContext.canvas.nativeCanvas.drawRect(left, top, left + width, top + height, propLabelBgPaint)
    if (isBossPortal) {
        drawRect(color = Color(0xFFFF2E63).copy(alpha = 0.90f), topLeft = Offset(left - 3f, top - 3f), size = Size(width + 6f, height + 6f), style = Stroke(width = 2.0f))
        drawRect(color = Color(0xFFFFD166), topLeft = Offset(left, top), size = Size(width, height), style = Stroke(width = 2.2f))
    } else {
        drawRect(color = Color(accentHex).copy(alpha = 0.92f), topLeft = Offset(left, top), size = Size(width, height), style = Stroke(width = 1.8f))
    }
    portalTitlePaint.color = if (isBossPortal) 0xFFFFE58F.toInt() else accentHex
    drawContext.canvas.nativeCanvas.drawText(title, x, top + 16.5f, portalTitlePaint)
    if (subtitle.isNotBlank()) {
        portalSubPaint.color = 0xFFE6ECFF.toInt()
        drawContext.canvas.nativeCanvas.drawText(subtitle, x, top + 32.5f, portalSubPaint)
    }
}

private fun DrawScope.drawSingleProp(engine: RoguelikeEngine, prop: com.example.game.engine.InteractiveProp) {
    val t = engine.elapsedTime
    val pulse = 0.55f + 0.45f * sin(t * 5f)
    when (prop.kind) {
        "portal" -> {
            val portalFrame = ((t * 7f).toInt()) and 3
            val route = prop.routeKind
            val isBossGate = prop.isBossPortal || route?.isBossLair == true
            val isUnknownGate = route?.isUnknown == true
            val isVictoryGate = prop.id == "portal_victory"
            val primaryColor = when {
                isVictoryGate -> Color(0xFF00F0FF)
                isBossGate -> Color(0xFFFFD166)
                route != null -> Color(route.accentHex)
                else -> Color(0xFF00F0FF)
            }
            val secondaryColor = when {
                isVictoryGate -> Color(0xFFFFD166)
                isBossGate -> Color(0xFFFF2E63)
                isUnknownGate -> Color(0xFF2DD4BF)
                route == com.example.game.engine.RoomRouteKind.WORKSHOP -> Color(0xFFFF6B1A)
                else -> Color(0xFFB366FF)
            }

            if (isBossGate) {
                val bossBmp = PixelSpriteAtlas.bossPortalSprite(portalFrame)
                // Towering vertical celestial-crimson beam announcing the sole Boss Gateway
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, secondaryColor.copy(alpha = 0.14f), primaryColor.copy(alpha = 0.36f)),
                        startY = prop.y - 260f,
                        endY = prop.y + 42f
                    ),
                    topLeft = Offset(prop.x - 62f, prop.y - 260f),
                    size = Size(124f, 302f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.46f * pulse), secondaryColor.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(prop.x, prop.y),
                        radius = 148f
                    ),
                    radius = 148f,
                    center = Offset(prop.x, prop.y)
                )
                // Rotating runic floor circle
                withTransform({ rotate(degrees = t * 26f, pivot = Offset(prop.x, prop.y + 34f)) }) {
                    drawOval(
                        color = primaryColor.copy(alpha = 0.65f),
                        topLeft = Offset(prop.x - 96f, prop.y + 4f),
                        size = Size(192f, 60f),
                        style = Stroke(width = 3.2f)
                    )
                    drawOval(
                        color = secondaryColor.copy(alpha = 0.50f),
                        topLeft = Offset(prop.x - 78f, prop.y + 12f),
                        size = Size(156f, 44f),
                        style = Stroke(width = 2.0f)
                    )
                }
                drawOval(
                    color = Color.Black.copy(alpha = 0.58f),
                    topLeft = Offset(prop.x - 76f, prop.y + 52f),
                    size = Size(152f, 28f)
                )
                drawImage(
                    image = bossBmp,
                    dstOffset = IntOffset((prop.x - 94f).toInt(), (prop.y - 98f).toInt()),
                    dstSize = IntSize(188, 188),
                    colorFilter = if (isVictoryGate) ColorFilter.tint(Color(0xFF38BDF8).copy(alpha = 0.40f), BlendMode.SrcAtop) else null,
                    filterQuality = FilterQuality.None
                )
                for (k in 0 until 18) {
                    val pCycle = ((t * (0.72f + (k % 3) * 0.14f) + k * 0.055f) % 1f)
                    val dist = (1f - pCycle) * 124f + 16f
                    val ang = k * (PI.toFloat() * 2f / 18f) + t * (if (k % 2 == 0) 2.2f else -1.8f) + pCycle * 1.8f
                    val px = prop.x + cos(ang) * dist
                    val py = prop.y + sin(ang) * (dist * 0.78f) - pCycle * 20f
                    val sz = if (k % 3 == 0) 8f else 5f
                    val col = when (k % 3) {
                        0 -> primaryColor
                        1 -> secondaryColor
                        else -> Color.White
                    }.copy(alpha = sin(pCycle * PI.toFloat()).coerceIn(0.2f, 1f))
                    drawRect(col, Offset(px - sz * 0.5f, py - sz * 0.5f), Size(sz, sz))
                }
                val signTitle = if (isVictoryGate) "✦ 通关星界传送门" else prop.label
                val signSub = prop.subtitle.ifBlank { route?.floorSummary ?: "唯一通道 · 终极首领战" }
                drawPortalSign(prop.x, prop.y - 104f, signTitle, signSub, primaryColor.toArgbInt(), isBossPortal = true)
            } else if (isUnknownGate) {
                val unkBmp = PixelSpriteAtlas.unknownPortalSprite(portalFrame)
                val shiftCol = when (((t * 2f).toInt()) % 3) {
                    0 -> Color(0xFFA855F7)
                    1 -> Color(0xFF2DD4BF)
                    else -> Color(0xFFFB7185)
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(shiftCol.copy(alpha = 0.42f * pulse), primaryColor.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(prop.x, prop.y),
                        radius = 104f
                    ),
                    radius = 104f,
                    center = Offset(prop.x, prop.y)
                )
                drawOval(
                    color = Color.Black.copy(alpha = 0.48f),
                    topLeft = Offset(prop.x - 52f, prop.y + 42f),
                    size = Size(104f, 22f)
                )
                drawImage(
                    image = unkBmp,
                    dstOffset = IntOffset((prop.x - 64f).toInt(), (prop.y - 64f).toInt()),
                    dstSize = IntSize(128, 128),
                    filterQuality = FilterQuality.None
                )
                for (k in 0 until 12) {
                    val pCycle = ((t * 0.90f + k * 0.083f) % 1f)
                    val dist = (1f - pCycle) * 82f + 12f
                    val ang = k * (PI.toFloat() * 2f / 12f) - t * 2.4f + pCycle * 2.4f
                    val px = prop.x + cos(ang) * dist
                    val py = prop.y + sin(ang) * (dist * 0.85f)
                    val sz = if (k % 2 == 0) 6f else 4f
                    val col = when (k % 3) {
                        0 -> Color(0xFFA855F7)
                        1 -> Color(0xFF2DD4BF)
                        else -> Color(0xFFFB7185)
                    }.copy(alpha = sin(pCycle * PI.toFloat()).coerceIn(0.2f, 1f))
                    drawRect(col, Offset(px - sz * 0.5f, py - sz * 0.5f), Size(sz, sz))
                }
                val signSub = prop.subtitle.ifBlank { route.floorSummary }
                drawPortalSign(prop.x, prop.y - 72f, route.shortTag, signSub, primaryColor.toArgbInt(), isBossPortal = false)
            } else {
                val portalBmp = PixelSpriteAtlas.portalSprite(portalFrame)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryColor.copy(alpha = 0.38f * pulse), secondaryColor.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(prop.x, prop.y),
                        radius = 98f
                    ),
                    radius = 98f,
                    center = Offset(prop.x, prop.y)
                )
                drawOval(
                    color = Color.Black.copy(alpha = 0.45f),
                    topLeft = Offset(prop.x - 50f, prop.y + 42f),
                    size = Size(100f, 20f)
                )
                drawImage(
                    image = portalBmp,
                    dstOffset = IntOffset((prop.x - 62f).toInt(), (prop.y - 62f).toInt()),
                    dstSize = IntSize(124, 124),
                    colorFilter = if (route != null && route != com.example.game.engine.RoomRouteKind.STANDARD) {
                        ColorFilter.tint(primaryColor.copy(alpha = 0.42f), BlendMode.SrcAtop)
                    } else null,
                    filterQuality = FilterQuality.None
                )
                for (k in 0 until 12) {
                    val pCycle = ((t * 0.95f + k * 0.083f) % 1f)
                    val dist = (1f - pCycle) * 76f + 10f
                    val ang = k * (PI.toFloat() * 2f / 12f) + t * 2.6f + pCycle * 2.2f
                    val px = prop.x + cos(ang) * dist
                    val py = prop.y + sin(ang) * (dist * 0.85f)
                    val sz = if (k % 3 == 0) 6f else 4f
                    val col = when (k % 3) {
                        0 -> primaryColor
                        1 -> secondaryColor
                        else -> Color(0xFFFFFFFF)
                    }.copy(alpha = sin(pCycle * PI.toFloat()).coerceIn(0.15f, 1f))
                    drawRect(col, Offset(px - sz * 0.5f, py - sz * 0.5f), Size(sz, sz))
                }
                val signTitle = route?.shortTag ?: prop.label
                val signSub = prop.subtitle.ifBlank { route?.floorSummary ?: "" }
                drawPortalSign(prop.x, prop.y - 68f, signTitle, signSub, primaryColor.toArgbInt(), isBossPortal = false)
            }
        }
        "anvil" -> {
            val lit = !prop.used && prop.remainingUses != 0
            val furnaceBmp = PixelSpriteAtlas.furnaceSprite(lit)
            drawOval(
                color = Color.Black.copy(alpha = 0.48f),
                topLeft = Offset(prop.x - 38f, prop.y + 26f),
                size = Size(76f, 18f)
            )
            if (lit) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFF7A29).copy(alpha = 0.42f * pulse), Color(0xFF00F0FF).copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(prop.x, prop.y + 6f),
                        radius = 66f
                    ),
                    radius = 66f,
                    center = Offset(prop.x, prop.y + 6f)
                )
            }
            drawImage(
                image = furnaceBmp,
                dstOffset = IntOffset((prop.x - 44f).toInt(), (prop.y - 48f).toInt()),
                dstSize = IntSize(88, 88),
                filterQuality = FilterQuality.None
            )
            if (lit) {
                for (k in 0 until 7) {
                    val life = ((t * (0.9f + (k % 3) * 0.25f) + k * 0.19f) % 1f)
                    val ex = prop.x + sin(t * 5f + k * 1.4f) * 14f + ((k - 3) * 3f)
                    val ey = prop.y + 8f - life * 58f
                    val sz = (6f - life * 2.5f).coerceAtLeast(3f)
                    val col = (if (k % 2 == 0) Color(0xFFFFD166) else Color(0xFFFF6B1A)).copy(alpha = (1f - life) * 0.92f)
                    drawRect(col, Offset(ex - sz * 0.5f, ey - sz * 0.5f), Size(sz, sz))
                }
                val label = if (prop.maxUses > 0) "星炉 ${prop.remainingUses}/${prop.maxUses}" else "星炉"
                drawPropTag(prop.x, prop.y - 52f, label, 0xFFFFB830.toInt())
            } else {
                for (k in 0 until 4) {
                    val life = ((t * 0.45f + k * 0.25f) % 1f)
                    val sx = prop.x + sin(t * 1.8f + k) * 9f
                    val sy = prop.y - 34f - life * 34f
                    val sz = 5f + life * 6f
                    drawRect(Color(0xFF94A3B8).copy(alpha = (1f - life) * 0.42f), Offset(sx - sz * 0.5f, sy - sz * 0.5f), Size(sz, sz))
                }
                drawPropTag(prop.x, prop.y - 52f, "已熄灭", 0xFF94A3B8.toInt())
            }
        }
        "chest" -> {
            val opened = prop.used
            val chestBmp = PixelSpriteAtlas.chestSprite(opened)
            drawOval(
                color = Color.Black.copy(alpha = 0.46f),
                topLeft = Offset(prop.x - 34f, prop.y + 20f),
                size = Size(68f, 16f)
            )
            if (!opened) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFD166).copy(alpha = 0.40f * pulse), Color.Transparent),
                        center = Offset(prop.x, prop.y),
                        radius = 58f
                    ),
                    radius = 58f,
                    center = Offset(prop.x, prop.y)
                )
            }
            drawImage(
                image = chestBmp,
                dstOffset = IntOffset((prop.x - 38f).toInt(), (prop.y - 40f).toInt()),
                dstSize = IntSize(76, 76),
                filterQuality = FilterQuality.None
            )
            if (!opened) {
                for (k in 0 until 4) {
                    val life = ((t * 0.85f + k * 0.25f) % 1f)
                    val gx = prop.x + cos(k * 1.6f + t * 1.5f) * 24f
                    val gy = prop.y + 4f - life * 36f
                    val sz = if (k % 2 == 0) 5f else 4f
                    drawRect(Color(0xFFFEF08A).copy(alpha = sin(life * PI.toFloat()).coerceIn(0f, 1f)), Offset(gx - sz * 0.5f, gy - sz * 0.5f), Size(sz, sz))
                }
                drawPropTag(prop.x, prop.y - 46f, "宝箱", 0xFFFFD166.toInt())
            }
        }
        "merchant" -> {
            val merchBmp = PixelSpriteAtlas.merchantSprite(engine.merchantVariant)
            val bob = sin(t * 3.8f) * 2.5f
            drawOval(
                color = Color.Black.copy(alpha = 0.46f),
                topLeft = Offset(prop.x - 32f, prop.y + 34f),
                size = Size(64f, 16f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFB830).copy(alpha = 0.34f * pulse), Color(0xFF2EE59D).copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(prop.x, prop.y + 8f),
                    radius = 70f
                ),
                radius = 70f,
                center = Offset(prop.x, prop.y + 8f)
            )
            drawImage(
                image = merchBmp,
                dstOffset = IntOffset((prop.x - 53f).toInt(), (prop.y - 60f + bob).toInt()),
                dstSize = IntSize(106, 106),
                filterQuality = FilterQuality.None
            )
            for (k in 0 until 5) {
                val ang = t * 1.9f + k * (2f * PI.toFloat() / 5f)
                val ox = cos(ang) * 44f
                val oy = sin(ang) * 18f + 16f
                val col = if (k % 2 == 0) Color(0xFFFFE066) else Color(0xFF6EE7B7)
                drawRect(col.copy(alpha = 0.88f), Offset(prop.x + ox - 3f, prop.y + oy - 3f), Size(6f, 6f))
            }
            drawPropTag(prop.x, prop.y - 66f, "行商", 0xFF2EE59D.toInt())
        }
        "shrine" -> {
            val shrineBmp = PixelSpriteAtlas.shrineSprite()
            drawOval(
                color = Color.Black.copy(alpha = 0.46f),
                topLeft = Offset(prop.x - 34f, prop.y + 24f),
                size = Size(68f, 16f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFC084FC).copy(alpha = 0.40f * pulse), Color(0xFF38BDF8).copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(prop.x, prop.y - 6f),
                    radius = 64f
                ),
                radius = 64f,
                center = Offset(prop.x, prop.y - 6f)
            )
            drawImage(
                image = shrineBmp,
                dstOffset = IntOffset((prop.x - 41f).toInt(), (prop.y - 48f).toInt()),
                dstSize = IntSize(82, 82),
                filterQuality = FilterQuality.None
            )
            for (k in 0 until 4) {
                val ang = t * 2.2f + k * (PI.toFloat() * 0.5f)
                val ox = cos(ang) * 26f
                val oy = sin(ang) * 10f - 22f - ((t * 14f + k * 9f) % 18f)
                val col = if (k % 2 == 0) Color(0xFFE9D5FF) else Color(0xFF67E8F9)
                drawRect(col.copy(alpha = 0.90f), Offset(prop.x + ox - 2.5f, prop.y + oy - 2.5f), Size(5f, 5f))
            }
            drawPropTag(prop.x, prop.y - 54f, "奇遇", 0xFFC084FC.toInt())
        }
        else -> {
            val bmp = PixelSpriteAtlas.propSprite(prop.kind)
            val glowColor = Color(engine.biome.accentHex)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.36f * pulse), Color.Transparent),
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

private fun Color.toArgbInt(): Int {
    val a = (alpha * 255f).toInt().coerceIn(0, 255)
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

private fun DrawScope.drawGroundDrops(engine: RoguelikeEngine) {
    val t = engine.elapsedTime
    val bob = sin(t * 5.5f) * 5f
    for (drop in engine.groundDrops) {
        val rarityColor = drop.weapon.rarity.color
        val wpnBmp = PixelSpriteAtlas.weaponSprite(drop.weapon.template)
        val isPopping = drop.popTimer > 0f && drop.popDuration > 0f
        val drawX: Float
        val drawY: Float
        val shadowX: Float
        val shadowY: Float
        val spinDeg: Float
        if (isPopping) {
            val p = (1f - drop.popTimer / drop.popDuration).coerceIn(0f, 1f)
            shadowX = drop.spawnX + (drop.x - drop.spawnX) * p
            shadowY = drop.spawnY + (drop.y - drop.spawnY) * p
            val jumpH = if (p < 0.78f) {
                sin((p / 0.78f) * PI.toFloat()) * 76f
            } else {
                sin(((p - 0.78f) / 0.22f) * PI.toFloat()) * 18f
            }
            drawX = shadowX
            drawY = shadowY - jumpH
            spinDeg = p * 360f
        } else {
            shadowX = drop.x
            shadowY = drop.y
            drawX = drop.x
            drawY = drop.y + bob
            spinDeg = 0f
        }
        val isSupreme = drop.weapon.rarity == com.example.game.catalog.WeaponRarity.SUPREME
        val isMythic = drop.weapon.rarity == com.example.game.catalog.WeaponRarity.MYTHIC
        if (isSupreme || isMythic) {
            val beamH = if (isSupreme) 280f else 190f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, rarityColor.copy(alpha = if (isSupreme) 0.36f else 0.20f), rarityColor.copy(alpha = if (isSupreme) 0.72f else 0.48f)),
                    startY = shadowY - beamH,
                    endY = shadowY + 14f
                ),
                topLeft = Offset(shadowX - (if (isSupreme) 20f else 14f), shadowY - beamH),
                size = Size(if (isSupreme) 40f else 28f, beamH + 14f)
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(rarityColor.copy(alpha = if (isSupreme) 0.72f else 0.48f), Color.Transparent),
                center = Offset(shadowX, shadowY + 4f),
                radius = if (isSupreme) 54f else 36f
            ),
            radius = if (isSupreme) 54f else 36f,
            center = Offset(shadowX, shadowY + 4f)
        )
        drawOval(
            color = rarityColor.copy(alpha = if (isSupreme) 0.90f else 0.56f),
            topLeft = Offset(shadowX - (if (isSupreme) 28f else 20f), shadowY + 10f),
            size = Size(if (isSupreme) 56f else 40f, if (isSupreme) 14f else 10f),
            style = Stroke(width = if (isSupreme) 3f else 2f)
        )
        if (isSupreme) {
            for (k in 0 until 4) {
                val a = t * 2.6f + k * (PI.toFloat() * 0.5f)
                val sx = drawX + cos(a) * 32f
                val sy = drawY + sin(a) * 20f
                val sc = when (k) {
                    0 -> Color(0xFFFFE066)
                    1 -> Color(0xFF00F0FF)
                    2 -> Color(0xFFE879F9)
                    else -> Color(0xFFFF5E8A)
                }
                drawCircle(sc, radius = 4f, center = Offset(sx, sy))
            }
        }
        withTransform({
            if (isPopping) rotate(degrees = spinDeg, pivot = Offset(drawX, drawY))
        }) {
            val sz = if (isSupreme) 58 else if (isMythic) 52 else 48
            drawImage(
                image = wpnBmp,
                dstOffset = IntOffset((drawX - sz / 2f).toInt(), (drawY - sz / 2f).toInt()),
                dstSize = IntSize(sz, sz),
                filterQuality = FilterQuality.None
            )
        }
    }

    // Ultra-rare persistent Equipment Drops: real pixel gear icon + vertical rarity pillar + sparkles!
    for (eq in engine.groundEquipmentDrops) {
        val rc = eq.equipment.rarity.color
        val eqBmp = PixelSpriteAtlas.equipSlotIcon(eq.equipment.slot, eq.equipment.rarity)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, rc.copy(alpha = 0.22f), rc.copy(alpha = 0.58f)),
                startY = eq.y - 210f,
                endY = eq.y + 12f
            ),
            topLeft = Offset(eq.x - 16f, eq.y - 210f),
            size = Size(32f, 222f)
        )
        drawOval(
            color = rc.copy(alpha = 0.72f),
            topLeft = Offset(eq.x - 24f, eq.y + 12f),
            size = Size(48f, 12f),
            style = Stroke(width = 2.4f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(rc.copy(alpha = 0.45f), Color.Transparent),
                center = Offset(eq.x, eq.y + bob),
                radius = 36f
            ),
            radius = 36f,
            center = Offset(eq.x, eq.y + bob)
        )
        drawImage(
            image = eqBmp,
            dstOffset = IntOffset((eq.x - 24f).toInt(), (eq.y - 26f + bob).toInt()),
            dstSize = IntSize(48, 48),
            filterQuality = FilterQuality.None
        )
        for (k in 0 until 4) {
            val sp = ((t * 1.1f + k * 0.25f) % 1f)
            val gx = eq.x + sin(t * 4f + k * 1.9f) * 18f
            val gy = eq.y + 6f - sp * 56f
            drawRect(Color.White.copy(alpha = (1f - sp) * 0.85f), Offset(gx - 2f, gy - 2f), Size(4f, 4f))
        }
    }

    // Ultra-rare Skill Book drops: rarity-matched pixel grimoire + arcane light pillar!
    if (engine.groundSkillBooks.isNotEmpty()) {
        for (book in engine.groundSkillBooks) {
            val rc = book.skill.rarity.color
            val bookBmp = PixelSpriteAtlas.skillBookSprite(book.skill.rarity)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, rc.copy(alpha = 0.28f), rc.copy(alpha = 0.72f)),
                    startY = book.y - 200f,
                    endY = book.y + 12f
                ),
                topLeft = Offset(book.x - 14f, book.y - 200f),
                size = Size(28f, 212f)
            )
            drawOval(
                color = rc.copy(alpha = 0.68f),
                topLeft = Offset(book.x - 22f, book.y + 12f),
                size = Size(44f, 11f),
                style = Stroke(width = 2.5f)
            )
            drawImage(
                image = bookBmp,
                dstOffset = IntOffset((book.x - 24f).toInt(), (book.y - 26f + bob).toInt()),
                dstSize = IntSize(48, 48),
                filterQuality = FilterQuality.None
            )
            for (k in 0 until 4) {
                val ang = t * 2.4f + k * (PI.toFloat() * 0.5f)
                val gx = book.x + cos(ang) * 26f
                val gy = book.y + bob + sin(ang) * 14f
                drawRect(rc.copy(alpha = 0.9f), Offset(gx - 2.5f, gy - 2.5f), Size(5f, 5f))
            }
        }
    }
}

private fun DrawScope.drawPickups(
    engine: RoguelikeEngine,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    powerSaveMode: Boolean
) {
    val bob = sin(engine.elapsedTime * 7f) * 2.8f
    for (item in engine.pickups) {
        if (item.x < viewLeft || item.x > viewRight || item.y < viewTop || item.y > viewBottom) continue
        val color = when (item.kind) {
            PickupKind.GOLD -> Color(0xFFFFB830)
            PickupKind.ENERGY -> Color(0xFF00F0FF)
            PickupKind.HEAL -> Color(0xFF2EE59D)
            PickupKind.SHARD -> Color(0xFFB366FF)
        }
        val bmp = PixelSpriteAtlas.dropSprite(item.kind)
        val spriteSize = when (item.kind) {
            PickupKind.SHARD, PickupKind.HEAL -> 32
            else -> 28
        }
        drawOval(
            color = Color.Black.copy(alpha = 0.42f),
            topLeft = Offset(item.x - 10f, item.y + 10f),
            size = Size(20f, 6f)
        )
        if (!powerSaveMode) {
            drawCircle(color = color.copy(alpha = 0.24f), radius = 16f, center = Offset(item.x, item.y + bob))
        }
        drawImage(
            image = bmp,
            dstOffset = IntOffset((item.x - spriteSize / 2f).toInt(), (item.y - spriteSize / 2f + bob).toInt()),
            dstSize = IntSize(spriteSize, spriteSize),
            filterQuality = FilterQuality.None
        )
    }
}

private fun DrawScope.drawSingleRemoteTeammate(engine: RoguelikeEngine, mate: com.example.game.engine.RemoteTeammateRender) {
    val bob = sin(engine.elapsedTime * 7f) * 2.5f
    val frameIdx = HeroPoseMapper.resolveFrameIndex(
        mate.skinId,
        if (mate.firing) PlayerActionState.ATTACK else PlayerActionState.IDLE,
        isUltimateSkill = false
    )
    val sprite = PixelSpriteAtlas.heroineAnimFrameByIndex(mate.heroId, mate.skinId, frameIdx)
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
            dstOffset = IntOffset((mate.x - 56f).toInt(), (mate.y - 68f + bob).toInt()),
            dstSize = IntSize(112, 112),
            alpha = if (mate.alive) 0.94f else 0.35f,
            filterQuality = FilterQuality.None
        )
    }
    val ratio = (mate.hp.toFloat() / mate.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    drawRect(color = Color(0xFF140D24), topLeft = Offset(mate.x - 28f, mate.y - 64f), size = Size(56f, 6f))
    drawRect(color = Color(0xFF2EE59D), topLeft = Offset(mate.x - 28f, mate.y - 64f), size = Size(56f * ratio, 6f))
}

private fun DrawScope.drawPet(engine: RoguelikeEngine) {
    val pet = engine.pet
    val bmp = PixelSpriteAtlas.petSprite(pet.spec, pet.skinId)
    val petSkin = engine.petSkinSpec
    val glowCol = Color(if (petSkin.petId == pet.spec.id) petSkin.glowColorHex else pet.spec.glowColor)
    val primaryCol = Color(if (petSkin.petId == pet.spec.id) petSkin.primaryColorHex else pet.spec.primaryColor)
    val bob = sin(engine.elapsedTime * 6.5f) * 5f
    val facingLeft = engine.playerFacingLeft

    drawOval(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(pet.x - 20f, pet.y + 26f),
        size = Size(40f, 11f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glowCol.copy(alpha = 0.36f), Color.Transparent),
            center = Offset(pet.x, pet.y + bob),
            radius = if (pet.level >= 10) 52f else 44f
        ),
        radius = if (pet.level >= 10) 52f else 44f,
        center = Offset(pet.x, pet.y + bob)
    )
    // Pet growth evolution halos (Lv.5+, Lv.10+, Lv.15)
    if (pet.level >= 5) {
        val ringR = if (pet.level >= 15) 36f else 31f
        val ringCol = if (pet.level >= 15) Color(0xFFFFD166) else glowCol
        drawCircle(
            color = ringCol.copy(alpha = 0.45f),
            radius = ringR,
            center = Offset(pet.x, pet.y + bob),
            style = Stroke(width = if (pet.level >= 15) 2.5f else 1.8f)
        )
        if (pet.level >= 10) {
            val dotCount = if (pet.level >= 15) 4 else 2
            for (i in 0 until dotCount) {
                val ang = engine.elapsedTime * 2.8f + i * (2f * PI.toFloat() / dotCount)
                drawRect(
                    color = ringCol,
                    topLeft = Offset(pet.x + cos(ang) * ringR - 2.5f, pet.y + bob + sin(ang) * ringR - 2.5f),
                    size = Size(5f, 5f)
                )
            }
        }
    }
    // Pet skin dynamic FX
    if (petSkin.fxStyle != SkinFxStyle.NONE && petSkin.petId == pet.spec.id) {
        for (i in 0 until 4) {
            val ang = engine.elapsedTime * (if (petSkin.fxStyle == SkinFxStyle.PET_ECLIPSE) -2.2f else 2.2f) + i * (PI.toFloat() * 0.5f)
            val rx = cos(ang) * 34f
            val ry = sin(ang) * 20f
            drawRect(
                color = (if (i % 2 == 0) primaryCol else glowCol).copy(alpha = 0.85f),
                topLeft = Offset(pet.x + rx - 2.5f, pet.y + bob + ry - 2.5f),
                size = Size(5f, 5f)
            )
        }
    }
    withTransform({
        if (facingLeft) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(pet.x, pet.y))
        }
    }) {
        drawImage(
            image = bmp,
            dstOffset = IntOffset((pet.x - 40f).toInt(), (pet.y - 44f + bob).toInt()),
            dstSize = IntSize(80, 80),
            filterQuality = FilterQuality.None
        )
    }
}

private fun DrawScope.drawSingleEnemy(engine: RoguelikeEngine, e: com.example.game.engine.EnemyEntity) {
    val sprite = PixelSpriteAtlas.enemySprite(e.kind)
    val activeFilter = if (e.hitFlashTimer > 0f) {
        PixelSpriteAtlas.hitFlashWhiteFilter
    } else {
        PixelSpriteAtlas.enemyColorFilter(e.kind)
    }
    val isOverlord = e.bossTier == com.example.game.engine.BossTier.OVERLORD_BOSS
    val drawSize = when {
        isOverlord -> (e.radius * 4.55f).toInt().coerceAtLeast(246)
        e.isBoss -> (e.radius * 3.70f).toInt().coerceAtLeast(168)
        e.isElite -> (e.radius * 4.2f).toInt().coerceAtLeast(122)
        else -> (e.radius * 3.1f).toInt().coerceIn(66, 88)
    }
    val bob = sin(engine.elapsedTime * (if (isOverlord) 4.8f else 7f) + e.id * 1.3f) * (if (isOverlord) 5.0f else if (e.isBoss) 3.5f else 2.2f)
    val facingLeft = engine.playerX < e.x
    val squashProgress = (e.hitSquashTimer / 0.12f).coerceIn(0f, 1f)
    val sx = (1f + squashProgress * 0.22f) * if (facingLeft) -1f else 1f
    val sy = 1f - squashProgress * 0.18f

    drawOval(
        color = Color.Black.copy(alpha = if (isOverlord) 0.56f else 0.48f),
        topLeft = Offset(e.x - drawSize * 0.34f, e.y + drawSize * 0.28f),
        size = Size(drawSize * 0.68f, drawSize * 0.2f)
    )
    if (isOverlord) {
        // Majestic rotating celestial-violet rune halo & orbiting motes beneath Sovereign Overlord Bosses
        val t = engine.elapsedTime
        val primaryAura = when (e.kind) {
            com.example.game.render.EnemyKind.OVERLORD_SERAPH_AURELIA -> Color(0xFFFFD166)
            com.example.game.render.EnemyKind.OVERLORD_ABYSS_SELENE -> Color(0xFFFF2E63)
            com.example.game.render.EnemyKind.OVERLORD_PHANTOM_NYX -> Color(0xFFC084FC)
            else -> Color(0xFF38BDF8)
        }
        val secondaryAura = when (e.kind) {
            com.example.game.render.EnemyKind.OVERLORD_SERAPH_AURELIA -> Color(0xFFFF7A45)
            com.example.game.render.EnemyKind.OVERLORD_ABYSS_SELENE -> Color(0xFFC084FC)
            com.example.game.render.EnemyKind.OVERLORD_PHANTOM_NYX -> Color(0xFFFF2E63)
            else -> Color(0xFFFFD166)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryAura.copy(alpha = 0.42f), secondaryAura.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(e.x, e.y),
                radius = drawSize * 0.72f
            ),
            radius = drawSize * 0.72f,
            center = Offset(e.x, e.y)
        )
        drawCircle(
            color = primaryAura.copy(alpha = 0.55f),
            radius = drawSize * 0.52f,
            center = Offset(e.x, e.y + drawSize * 0.16f),
            style = Stroke(width = 3.2f)
        )
        for (i in 0 until 8) {
            val ang = t * 1.15f + i * (PI.toFloat() * 0.25f)
            val mx = e.x + cos(ang) * (drawSize * 0.52f)
            val my = e.y + sin(ang) * (drawSize * 0.24f) + drawSize * 0.08f
            drawRect(
                color = if (i % 2 == 0) primaryAura else secondaryAura,
                topLeft = Offset(mx - 4f, my - 4f),
                size = Size(8f, 8f)
            )
        }
    } else if (e.isElite || e.isBoss) {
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
        scale(scaleX = sx, scaleY = sy, pivot = Offset(e.x, e.y + drawSize * 0.22f))
    }) {
        drawImage(
            image = sprite,
            dstOffset = IntOffset((e.x - drawSize / 2).toInt(), (e.y - drawSize * 0.56f + bob).toInt()),
            dstSize = IntSize(drawSize, drawSize),
            colorFilter = activeFilter,
            filterQuality = FilterQuality.None
        )
    }
    if (e.shieldHp > 0) {
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = 0.52f),
            radius = drawSize * 0.46f,
            center = Offset(e.x, e.y),
            style = Stroke(width = 3.5f)
        )
    }
    if (e.invulnTimer > 0f) {
        drawCircle(
            color = Color(0xFFFFD166).copy(alpha = 0.85f),
            radius = drawSize * 0.52f,
            center = Offset(e.x, e.y),
            style = Stroke(width = 4.5f)
        )
    }
    if (e.burnTimer > 0f) {
        // Rising pixel fire squares around burning enemy
        val t = engine.elapsedTime
        for (k in 0 until 4) {
            val cycle = (t * 2.2f + k * 0.27f) % 1f
            val fx = e.x + sin(t * 7f + k * 1.9f) * (e.radius * 0.72f)
            val fy = e.y + e.radius * 0.45f - cycle * (e.radius * 1.9f)
            val sz = (7f - cycle * 3f).coerceAtLeast(3f)
            val col = (if (k % 2 == 0) Color(0xFFFF7A45) else Color(0xFFFFD166)).copy(alpha = (1f - cycle) * 0.92f)
            drawRect(col, Offset(fx - sz * 0.5f, fy - sz * 0.5f), Size(sz, sz))
        }
    }
    if (e.slowTimer > 0f) {
        // Orbiting pixel cyan ice diamonds around chilled/slowed enemy
        val t = engine.elapsedTime
        drawCircle(
            color = Color(0xFF67E8F9).copy(alpha = 0.45f),
            radius = drawSize * 0.42f,
            center = Offset(e.x, e.y),
            style = Stroke(2.5f)
        )
        for (k in 0 until 3) {
            val ang = t * 3.1f + k * (PI.toFloat() * 2f / 3f)
            val ix = e.x + cos(ang) * (drawSize * 0.42f)
            val iy = e.y + sin(ang) * (drawSize * 0.22f)
            withTransform({ rotate(45f, Offset(ix, iy)) }) {
                drawRect(Color(0xFFBAE6FD), Offset(ix - 4f, iy - 4f), Size(8f, 8f))
            }
        }
    }
    if (!e.isBoss && (e.hp < e.maxHp || e.shieldHp > 0)) {
        val ratio = (e.hp.toFloat() / e.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        val bw = (drawSize * 0.65f).coerceAtLeast(42f)
        val barY = e.y - drawSize * 0.60f
        drawRect(color = Color(0xFF0E091A), topLeft = Offset(e.x - bw / 2f - 1f, barY - 1f), size = Size(bw + 2f, 7f))
        drawRect(
            color = if (e.hitFlashTimer > 0f) Color.White else Color(0xFFFF2E63),
            topLeft = Offset(e.x - bw / 2f, barY),
            size = Size(bw * ratio, 5f)
        )
        if (e.shieldHp > 0 && e.maxShieldHp > 0) {
            val sr = (e.shieldHp.toFloat() / e.maxShieldHp).coerceIn(0f, 1f)
            drawRect(color = Color(0xFF38BDF8), topLeft = Offset(e.x - bw / 2f, barY - 5f), size = Size(bw * sr, 3.5f))
        }
    }
}

private fun DrawScope.drawSkillCastRings(engine: RoguelikeEngine) {
    if (engine.skillCastRings.isEmpty()) return
    val t = engine.elapsedTime
    for (ring in engine.skillCastRings) {
        val progress = (1f - (ring.life / ring.maxLife.coerceAtLeast(0.01f))).coerceIn(0f, 1f)
        val alpha = (1f - progress * progress).coerceIn(0f, 1f)
        val r = (ring.maxRadius * (0.28f + progress * 0.78f)).coerceAtLeast(8f)
        val c1 = Color(ring.primaryColorHex)
        val c2 = Color(ring.secondaryColorHex)
        val cx = ring.x
        val cy = ring.y

        // Outer soft elemental glow halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = alpha * 0.28f), c2.copy(alpha = alpha * 0.14f), Color.Transparent),
                center = Offset(cx, cy),
                radius = r * 1.15f
            ),
            radius = r * 1.15f,
            center = Offset(cx, cy)
        )
        // Double concentric arcane circle rings
        drawCircle(color = c1.copy(alpha = alpha * 0.90f), radius = r, center = Offset(cx, cy), style = Stroke(width = if (ring.isUltimate) 5f else 3.2f))
        drawCircle(color = c2.copy(alpha = alpha * 0.75f), radius = r * 0.78f, center = Offset(cx, cy), style = Stroke(width = if (ring.isUltimate) 3.2f else 2.0f))

        val points = when (ring.theme) {
            SkillFxTheme.ICE_BLADE -> 6
            SkillFxTheme.STARLIGHT_MATRIX -> 8
            SkillFxTheme.THUNDER_STORM -> 5
            else -> 6
        }
        val rot = t * (if (ring.isUltimate) 2.2f else 3.1f)
        val starPath = Path()
        for (i in 0 until points) {
            val a1 = rot + i * (2f * PI.toFloat() / points)
            val a2 = rot + (i + 2) * (2f * PI.toFloat() / points)
            starPath.moveTo(cx + cos(a1) * r * 0.92f, cy + sin(a1) * r * 0.92f)
            starPath.lineTo(cx + cos(a2) * r * 0.92f, cy + sin(a2) * r * 0.92f)
        }
        drawPath(starPath, color = c2.copy(alpha = alpha * 0.78f), style = Stroke(width = if (ring.isUltimate) 3.0f else 2.0f))

        // Crisp orbiting pixel rune squares around magic ring perimeter
        val dotCount = if (ring.isUltimate) 12 else 8
        for (k in 0 until dotCount) {
            val a = -rot * 1.3f + k * (2f * PI.toFloat() / dotCount)
            val px = cx + cos(a) * r
            val py = cy + sin(a) * r
            val sz = if (ring.isUltimate) 8f else 5.5f
            drawRect(
                color = (if (k % 2 == 0) Color.White else c1).copy(alpha = alpha),
                topLeft = Offset(px - sz * 0.5f, py - sz * 0.5f),
                size = Size(sz, sz)
            )
        }
    }
}

private fun DrawScope.drawAfterimages(engine: RoguelikeEngine) {
    if (engine.afterimages.isEmpty()) return
    val drawSize = 122
    for (ghost in engine.afterimages) {
        val ratio = (ghost.life / ghost.maxLife.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
        val sprite = PixelSpriteAtlas.heroineAnimFrameByIndex(engine.hero.id, engine.skinId, ghost.poseIndex)
        withTransform({
            if (ghost.facingLeft) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(ghost.x, ghost.y))
            }
        }) {
            drawImage(
                image = sprite,
                dstOffset = IntOffset((ghost.x - drawSize / 2).toInt(), (ghost.y - drawSize * 0.65f).toInt()),
                dstSize = IntSize(drawSize, drawSize),
                alpha = ratio * 0.36f,
                colorFilter = ColorFilter.tint(Color(ghost.colorHex), BlendMode.SrcAtop),
                filterQuality = FilterQuality.None
            )
        }
    }
}

private fun DrawScope.drawPlayer(engine: RoguelikeEngine) {
    val actionState = engine.playerActionState
    // Select semantically mapped frame (no artificial WALK phase; distinct IDLE / RUN / DASH / ATTACK / SKILL1 / SKILL2)
    val frameIdx = HeroPoseMapper.resolveFrameIndex(engine.skinId, actionState, engine.isUltimateSkillPose)
    val sprite = PixelSpriteAtlas.heroineAnimFrameByIndex(engine.hero.id, engine.skinId, frameIdx)
    val skin = engine.skinSpec
    val fxStyle = skin.fxStyle
    val glow = Color(skin.palette.glow)
    val drawSize = 122

    // Extra levitation bob flourish on Mythic/Celestial ornate skins
    val mythicFloat = when (fxStyle) {
        SkinFxStyle.GLACIAL_CROWN,
        SkinFxStyle.SOLAR_SERAPH,
        SkinFxStyle.CELESTIAL_GALAXY,
        SkinFxStyle.BLOOD_MOON_ECLIPSE,
        SkinFxStyle.THUNDER_SOVEREIGN,
        SkinFxStyle.DAWN_CATHEDRAL -> sin(engine.elapsedTime * 2.6f) * 4.5f - 4.0f
        else -> 0f
    }

    // State-driven secondary motion tailored to each real combat action
    val verticalBob = mythicFloat + when (actionState) {
        PlayerActionState.IDLE -> sin(engine.elapsedTime * 3.4f) * 1.4f
        PlayerActionState.RUN -> -abs(sin(engine.playerAnimTime)) * 5.8f
        PlayerActionState.DASH -> -4.2f
        PlayerActionState.ATTACK -> -2.2f
        PlayerActionState.SKILL -> if (engine.isUltimateSkillPose) -6.0f else -1.8f
    }
    val bodyScaleX = when (actionState) {
        PlayerActionState.IDLE -> 1f
        PlayerActionState.RUN -> 1.04f
        PlayerActionState.DASH -> 1.09f
        PlayerActionState.ATTACK -> 1.06f
        PlayerActionState.SKILL -> if (engine.isUltimateSkillPose) 1.04f else 1.03f
    }
    val bodyScaleY = when (actionState) {
        PlayerActionState.IDLE -> 1f + sin(engine.elapsedTime * 3.4f) * 0.025f
        PlayerActionState.RUN -> 0.96f
        PlayerActionState.DASH -> 0.93f
        PlayerActionState.ATTACK -> 0.97f
        PlayerActionState.SKILL -> if (engine.isUltimateSkillPose) 1.04f else 1.02f
    }
    val lungeOffset = if (actionState == PlayerActionState.ATTACK) {
        val atkT = (engine.attackPoseTimer / 0.24f).coerceIn(0f, 1f)
        atkT * 7f
    } else 0f
    val lungeX = cos(engine.playerAimAngle) * lungeOffset
    val lungeY = sin(engine.playerAimAngle) * lungeOffset * 0.65f

    drawOval(
        color = Color.Black.copy(alpha = 0.52f),
        topLeft = Offset(engine.playerX - 32f, engine.playerY + 30f),
        size = Size(64f, 18f)
    )

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.28f), Color.Transparent),
            center = Offset(engine.playerX, engine.playerY + 16f),
            radius = 54f
        ),
        radius = 54f,
        center = Offset(engine.playerX, engine.playerY + 16f)
    )

    // Dynamic high-tier hero skin FX & extra flourish actions (zero overhead on NONE legacy/default skins)
    if (fxStyle != SkinFxStyle.NONE) {
        drawHeroSkinDynamicFx(
            fxStyle = fxStyle,
            px = engine.playerX + lungeX,
            py = engine.playerY + lungeY + verticalBob * 0.6f,
            footY = engine.playerY + 30f,
            t = engine.elapsedTime,
            flourishPhase = engine.skinIdleFlourishTimer / 3.2f
        )
    }

    if (engine.skillActiveTimer > 0f || engine.skill2ActiveTimer > 0f) {
        val auraColor = if (engine.skill2ActiveTimer > 0f) engine.equippedSkill2.accentColor else glow
        drawCircle(
            color = auraColor.copy(alpha = 0.55f),
            radius = 56f + sin(engine.elapsedTime * 18f) * 5f,
            center = Offset(engine.playerX, engine.playerY),
            style = Stroke(width = if (engine.skill2ActiveTimer > 0f) 4.5f else 3.5f)
        )
    }

    val blinkAlpha = if (engine.invulnTimer > 0f && ((engine.elapsedTime * 24f).toInt() % 2 == 0)) 0.65f else 1f
    val hurtFilter = if (engine.playerHurtFlash > 0.55f) PixelSpriteAtlas.hitFlashCrimsonFilter else null
    val footPivot = Offset(engine.playerX + lungeX, engine.playerY + 32f + lungeY)
    withTransform({
        scale(
            scaleX = if (engine.playerFacingLeft) -bodyScaleX else bodyScaleX,
            scaleY = bodyScaleY,
            pivot = footPivot
        )
    }) {
        drawImage(
            image = sprite,
            dstOffset = IntOffset((engine.playerX + lungeX - drawSize / 2).toInt(), (engine.playerY + lungeY - drawSize * 0.65f + verticalBob).toInt()),
            dstSize = IntSize(drawSize, drawSize),
            alpha = blinkAlpha,
            colorFilter = hurtFilter,
            filterQuality = FilterQuality.None
        )
    }

    // Crisp interchangeable weapon cleanly socketed into the unarmed heroine's front hand!
    val wpn = engine.activeWeapon
    val wpnBmp = PixelSpriteAtlas.weaponSprite(wpn.template)
    val swapT = (engine.weaponSwapAnimTimer / 0.28f).coerceIn(0f, 1f)
    val swingAngleOffset = if (engine.meleeSwingTimer > 0f) {
        val swingProgress = (engine.meleeSwingTimer / 0.14f).coerceIn(0f, 1f)
        val dir = if (engine.swingFlip) 1f else -1f
        dir * (swingProgress * 120f - 54f)
    } else if (swapT > 0f) {
        // Snappy draw flourish rotation when switching weapons
        (if (engine.playerFacingLeft) 1f else -1f) * swapT * 38f
    } else 0f

    val aimDeg = Math.toDegrees(engine.playerAimAngle.toDouble()).toFloat() + swingAngleOffset
    val aimLeft = abs(engine.playerAimAngle) > (PI * 0.5).toFloat()
    val attackReachBonus = if (actionState == PlayerActionState.ATTACK) 8f else if (actionState == PlayerActionState.RUN) 3.5f else 0f
    val recoilPull = engine.weaponRecoil * 11f
    val handX = engine.playerX + lungeX + cos(engine.playerAimAngle) * (31f + attackReachBonus - recoilPull)
    val handY = engine.playerY + lungeY + 4f + sin(engine.playerAimAngle) * (24f + attackReachBonus * 0.7f - recoilPull * 0.8f) + verticalBob * 0.7f
    val wpnSize = (68 + (swapT * 18f).toInt())

    // Live mythic / supreme cosmic halo aura orbiting the held weapon
    if (wpn.rarity == com.example.game.catalog.WeaponRarity.SUPREME) {
        val pulse = 0.85f + sin(engine.elapsedTime * 7f) * 0.15f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x66FFE066), Color(0x3300F0FF), Color.Transparent),
                center = Offset(handX, handY),
                radius = 46f * pulse
            ),
            radius = 46f * pulse,
            center = Offset(handX, handY)
        )
        drawCircle(
            color = Color(0xCCFFE066),
            radius = 30f * pulse,
            center = Offset(handX, handY),
            style = Stroke(width = 2.2f)
        )
        for (k in 0 until 3) {
            val a = engine.elapsedTime * 4.2f + k * (PI.toFloat() * 2f / 3f)
            val ox = handX + cos(a) * 32f
            val oy = handY + sin(a) * 32f
            val col = if (k == 0) Color(0xFF00F0FF) else if (k == 1) Color(0xFFE879F9) else Color(0xFFFFE066)
            drawCircle(color = col, radius = 3.2f, center = Offset(ox, oy))
        }
    } else if (wpn.rarity == com.example.game.catalog.WeaponRarity.MYTHIC) {
        drawCircle(
            color = wpn.rarity.color.copy(alpha = 0.42f),
            radius = 28f,
            center = Offset(handX, handY),
            style = Stroke(width = 1.8f)
        )
    }

    // Brief glowing weapon-color swap ring so switching weapons pops clearly on screen
    if (swapT > 0f) {
        val wpnColor = Color(wpn.template.colorHex)
        drawCircle(
            color = wpnColor.copy(alpha = swapT * 0.75f),
            radius = 22f + (1f - swapT) * 26f,
            center = Offset(handX, handY),
            style = Stroke(width = 3.5f * swapT)
        )
    }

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

private fun DrawScope.drawHeroSkinDynamicFx(
    fxStyle: SkinFxStyle,
    px: Float,
    py: Float,
    footY: Float,
    t: Float,
    flourishPhase: Float
) {
    // Periodic blooming idle flourish wave (~every 3.2s)
    if (flourishPhase < 0.28f) {
        val p = flourishPhase / 0.28f
        val waveCol = when (fxStyle) {
            SkinFxStyle.SAKURA_BLOSSOM -> Color(0xFFFF88B8)
            SkinFxStyle.GLACIAL_CROWN -> Color(0xFF67E8F9)
            SkinFxStyle.CYBER_STARLIGHT -> Color(0xFF7DD3FC)
            SkinFxStyle.SOLAR_SERAPH -> Color(0xFFFFD166)
            SkinFxStyle.AURORA_CRYSTAL -> Color(0xFFA5F3FC)
            SkinFxStyle.CELESTIAL_GALAXY -> Color(0xFFC084FC)
            SkinFxStyle.SACRED_ROSE -> Color(0xFFFFB3C6)
            SkinFxStyle.BLOOD_MOON_ECLIPSE -> Color(0xFFFF2E63)
            SkinFxStyle.THUNDER_PETAL -> Color(0xFFC084FC)
            SkinFxStyle.THUNDER_SOVEREIGN -> Color(0xFFA855F7)
            SkinFxStyle.SACRED_CHORUS -> Color(0xFFFFD166)
            SkinFxStyle.DAWN_CATHEDRAL -> Color(0xFFFFE58F)
            SkinFxStyle.NEON_BLADE -> Color(0xFF00F0FF)
            SkinFxStyle.PHANTOM_CARDS -> Color(0xFFFF4D6D)
            SkinFxStyle.DREAM_STAR -> Color(0xFFC084FC)
            SkinFxStyle.PHANTOM_VEIL -> Color(0xFFFF2E63)
            else -> Color.White
        }
        drawOval(
            color = waveCol.copy(alpha = (1f - p) * 0.65f),
            topLeft = Offset(px - 28f - p * 44f, footY - 10f - p * 12f),
            size = Size(56f + p * 88f, 20f + p * 24f),
            style = Stroke(width = 3.0f * (1f - p) + 0.5f)
        )
    }

    when (fxStyle) {
        SkinFxStyle.SAKURA_BLOSSOM -> {
            drawCircle(
                color = Color(0xFFFF88B8).copy(alpha = 0.26f),
                radius = 52f,
                center = Offset(px, py - 8f),
                style = Stroke(width = 2f)
            )
            for (i in 0 until 7) {
                val ang = t * 1.4f + i * (2f * PI.toFloat() / 7f)
                val ox = cos(ang) * 56f
                val oy = sin(ang) * 28f - 10f
                drawRect(
                    color = (if (i % 2 == 0) Color(0xFFFFB7D5) else Color(0xFFFFE4F0)).copy(alpha = 0.88f),
                    topLeft = Offset(px + ox - 3.5f, py + oy - 2.5f),
                    size = Size(7f, 5f)
                )
            }
        }
        SkinFxStyle.GLACIAL_CROWN -> {
            val haloY = py - 24f
            withTransform({ rotate(degrees = t * 28f, pivot = Offset(px, haloY)) }) {
                drawCircle(color = Color(0xFFBAE6FD).copy(alpha = 0.52f), radius = 48f, center = Offset(px, haloY), style = Stroke(width = 2.6f))
                for (i in 0 until 6) {
                    val a = i * (PI.toFloat() / 3f)
                    val dx = cos(a) * 48f
                    val dy = sin(a) * 48f
                    drawLine(Color(0xFFE0F2FE).copy(alpha = 0.72f), Offset(px + dx * 0.72f, haloY + dy * 0.72f), Offset(px + dx * 1.18f, haloY + dy * 1.18f), strokeWidth = 2.2f)
                }
            }
            for (i in 0 until 4) {
                val a = -t * 1.9f + i * (PI.toFloat() * 0.5f)
                drawRect(Color(0xFF67E8F9).copy(alpha = 0.9f), Offset(px + cos(a) * 58f - 3f, py + sin(a) * 24f - 3f), Size(6f, 6f))
            }
        }
        SkinFxStyle.CYBER_STARLIGHT -> {
            val pulse = 0.7f + 0.3f * sin(t * 5f)
            drawArc(Color(0xFF67E8F9).copy(alpha = 0.55f * pulse), 135f, 90f, false, Offset(px - 68f, py - 50f), Size(64f, 64f), style = Stroke(3.2f, cap = StrokeCap.Round))
            drawArc(Color(0xFFFF9BB3).copy(alpha = 0.55f * pulse), -45f, 90f, false, Offset(px + 4f, py - 50f), Size(64f, 64f), style = Stroke(3.2f, cap = StrokeCap.Round))
            for (i in 0 until 6) {
                val a = t * 2.2f + i * (2f * PI.toFloat() / 6f)
                val col = if (i % 2 == 0) Color(0xFF67E8F9) else Color(0xFFFF9BB3)
                drawRect(col.copy(alpha = 0.92f), Offset(px + cos(a) * 54f - 3f, py + sin(a) * 22f - 3f), Size(6f, 6f))
            }
        }
        SkinFxStyle.SOLAR_SERAPH -> {
            val haloY = py - 24f
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFFD166).copy(alpha = 0.35f), Color.Transparent), Offset(px, haloY), 68f),
                radius = 68f, center = Offset(px, haloY)
            )
            withTransform({ rotate(degrees = t * 22f, pivot = Offset(px, haloY)) }) {
                drawCircle(Color(0xFFFFE58F).copy(alpha = 0.65f), radius = 46f, center = Offset(px, haloY), style = Stroke(width = 3f))
                for (i in 0 until 8) {
                    val a = i * (PI.toFloat() * 0.25f)
                    drawLine(Color(0xFFFFD166).copy(alpha = 0.78f), Offset(px + cos(a) * 38f, haloY + sin(a) * 38f), Offset(px + cos(a) * 58f, haloY + sin(a) * 58f), strokeWidth = 2.4f)
                }
            }
            for (i in 0 until 5) {
                val a = t * 1.6f + i * (2f * PI.toFloat() / 5f)
                drawRect(Color(0xFFFFF3B0).copy(alpha = 0.9f), Offset(px + cos(a) * 56f - 3f, py + sin(a) * 24f - 3f), Size(6f, 4f))
            }
        }
        SkinFxStyle.AURORA_CRYSTAL -> {
            drawOval(Color(0xFF7DD3FC).copy(alpha = 0.45f), Offset(px - 58f, footY - 14f), Size(116f, 28f), style = Stroke(width = 2.2f))
            for (i in 0 until 6) {
                val a = t * 1.7f + i * (2f * PI.toFloat() / 6f)
                val col = if (i % 2 == 0) Color(0xFFBAE6FD) else Color(0xFFE9D5FF)
                drawRect(col.copy(alpha = 0.9f), Offset(px + cos(a) * 54f - 3.5f, py - 10f + sin(a) * 26f - 3.5f), Size(7f, 7f))
            }
        }
        SkinFxStyle.CELESTIAL_GALAXY -> {
            drawOval(Color(0xFFFFD166).copy(alpha = 0.58f), Offset(px - 60f, footY - 16f), Size(120f, 32f), style = Stroke(width = 2.6f))
            drawOval(Color(0xFFC084FC).copy(alpha = 0.45f), Offset(px - 46f, footY - 11f), Size(92f, 22f), style = Stroke(width = 1.8f))
            withTransform({ rotate(degrees = -t * 24f, pivot = Offset(px, py - 24f)) }) {
                drawCircle(Color(0xFFFFD166).copy(alpha = 0.58f), radius = 50f, center = Offset(px, py - 24f), style = Stroke(width = 2.4f))
            }
            for (i in 0 until 8) {
                val a = t * 1.8f + i * (PI.toFloat() * 0.25f)
                val col = if (i % 2 == 0) Color(0xFFFFE58F) else Color(0xFFE9D5FF)
                drawRect(col.copy(alpha = 0.95f), Offset(px + cos(a) * 60f - 3f, py - 6f + sin(a) * 28f - 3f), Size(6f, 6f))
            }
        }
        SkinFxStyle.SACRED_ROSE -> {
            drawCircle(Color(0xFFFFE599).copy(alpha = 0.52f), radius = 46f, center = Offset(px, py - 22f), style = Stroke(width = 2.5f))
            for (i in 0 until 6) {
                val a = t * 1.5f + i * (2f * PI.toFloat() / 6f)
                val col = if (i % 2 == 0) Color(0xFFFFB3C6) else Color(0xFFFFF3B0)
                drawRect(col.copy(alpha = 0.9f), Offset(px + cos(a) * 52f - 3.5f, py + sin(a) * 24f - 2.5f), Size(7f, 5f))
            }
        }
        SkinFxStyle.BLOOD_MOON_ECLIPSE -> {
            val moonY = py - 26f
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFF2448).copy(alpha = 0.36f), Color.Transparent), Offset(px, moonY), 68f),
                radius = 68f, center = Offset(px, moonY)
            )
            drawCircle(Color(0xFFFF2E63).copy(alpha = 0.65f), radius = 44f, center = Offset(px, moonY), style = Stroke(width = 3.2f))
            drawCircle(Color(0xFFFFD166).copy(alpha = 0.55f), radius = 48f, center = Offset(px, moonY), style = Stroke(width = 1.6f))
            for (i in 0 until 6) {
                val a = -t * 1.9f + i * (2f * PI.toFloat() / 6f)
                val col = if (i % 2 == 0) Color(0xFFFF2E63) else Color(0xFFFFD166)
                drawRect(col.copy(alpha = 0.92f), Offset(px + cos(a) * 58f - 3.5f, py + sin(a) * 26f - 2.5f), Size(7f, 5f))
            }
        }
        SkinFxStyle.THUNDER_PETAL -> {
            drawCircle(Color(0xFFC084FC).copy(alpha = 0.34f), radius = 52f, center = Offset(px, py - 6f), style = Stroke(width = 2.2f))
            for (i in 0 until 7) {
                val a = t * 2.1f + i * (2f * PI.toFloat() / 7f)
                val col = if (i % 2 == 0) Color(0xFFFFB7D5) else Color(0xFFC084FC)
                drawRect(col.copy(alpha = 0.92f), Offset(px + cos(a) * 54f - 3.5f, py - 6f + sin(a) * 24f - 2.5f), Size(7f, 5f))
            }
        }
        SkinFxStyle.THUNDER_SOVEREIGN -> {
            val haloY = py - 24f
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFA855F7).copy(alpha = 0.34f), Color.Transparent), Offset(px, haloY), 70f),
                radius = 70f, center = Offset(px, haloY)
            )
            withTransform({ rotate(degrees = t * 32f, pivot = Offset(px, haloY)) }) {
                drawCircle(Color(0xFFC084FC).copy(alpha = 0.62f), radius = 48f, center = Offset(px, haloY), style = Stroke(width = 2.8f))
                for (i in 0 until 6) {
                    val a = i * (PI.toFloat() / 3f)
                    drawCircle(Color(0xFFFFD166).copy(alpha = 0.90f), radius = 4.5f, center = Offset(px + cos(a) * 48f, haloY + sin(a) * 48f))
                }
            }
            for (i in 0 until 6) {
                val a = -t * 2.4f + i * (2f * PI.toFloat() / 6f)
                val col = if (i % 2 == 0) Color(0xFF38BDF8) else Color(0xFFE9D5FF)
                drawRect(col.copy(alpha = 0.92f), Offset(px + cos(a) * 60f - 3f, py + sin(a) * 26f - 3f), Size(6f, 6f))
            }
        }
        SkinFxStyle.SACRED_CHORUS -> {
            drawOval(Color(0xFF7DD3FC).copy(alpha = 0.48f), Offset(px - 56f, footY - 14f), Size(112f, 26f), style = Stroke(width = 2.2f))
            drawCircle(Color(0xFFFFE58F).copy(alpha = 0.50f), radius = 44f, center = Offset(px, py - 24f), style = Stroke(width = 2.4f))
            for (i in 0 until 6) {
                val a = t * 1.6f + i * (2f * PI.toFloat() / 6f)
                val col = if (i % 2 == 0) Color(0xFFFFD166) else Color(0xFFE0F2FE)
                drawRect(col.copy(alpha = 0.92f), Offset(px + cos(a) * 52f - 3f, py - 8f + sin(a) * 24f - 3f), Size(6f, 6f))
            }
        }
        SkinFxStyle.DAWN_CATHEDRAL -> {
            val haloY = py - 24f
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFFE066).copy(alpha = 0.40f), Color(0xFF7DD3FC).copy(alpha = 0.16f), Color.Transparent), Offset(px, haloY), 76f),
                radius = 76f, center = Offset(px, haloY)
            )
            drawOval(Color(0xFFFFD166).copy(alpha = 0.56f), Offset(px - 62f, footY - 16f), Size(124f, 30f), style = Stroke(width = 2.6f))
            withTransform({ rotate(degrees = t * 18f, pivot = Offset(px, haloY)) }) {
                drawCircle(Color(0xFFFFF3B0).copy(alpha = 0.68f), radius = 50f, center = Offset(px, haloY), style = Stroke(width = 3.0f))
                for (i in 0 until 8) {
                    val a = i * (PI.toFloat() * 0.25f)
                    drawLine(Color(0xFFFFD166).copy(alpha = 0.80f), Offset(px + cos(a) * 40f, haloY + sin(a) * 40f), Offset(px + cos(a) * 62f, haloY + sin(a) * 62f), strokeWidth = 2.4f)
                }
            }
            for (i in 0 until 6) {
                val a = t * 1.9f + i * (2f * PI.toFloat() / 6f)
                val col = if (i % 2 == 0) Color(0xFFFFF3B0) else Color(0xFF7DD3FC)
                drawRect(col.copy(alpha = 0.94f), Offset(px + cos(a) * 58f - 3.5f, py + sin(a) * 24f - 2.5f), Size(7f, 5f))
            }
        }
        SkinFxStyle.NEON_BLADE -> {
            val pulse = 0.65f + 0.35f * sin(t * 7f)
            drawArc(Color(0xFF00F0FF).copy(alpha = 0.55f * pulse), 120f, 110f, false, Offset(px - 60f, py - 42f), Size(64f, 64f), style = Stroke(3.0f, cap = StrokeCap.Round))
            drawArc(Color(0xFFFF2E63).copy(alpha = 0.55f * pulse), -60f, 110f, false, Offset(px - 4f, py - 42f), Size(64f, 64f), style = Stroke(3.0f, cap = StrokeCap.Round))
            for (i in 0 until 5) {
                val a = t * 2.5f + i * (2f * PI.toFloat() / 5f)
                val col = if (i % 2 == 0) Color(0xFF00F0FF) else Color(0xFFFF2E63)
                drawRect(col.copy(alpha = 0.92f), Offset(px + cos(a) * 52f - 3f, py + sin(a) * 22f - 3f), Size(6f, 6f))
            }
        }
        SkinFxStyle.PHANTOM_CARDS -> {
            for (i in 0 until 6) {
                val a = t * 1.9f + i * (2f * PI.toFloat() / 6f)
                val cx = px + cos(a) * 54f
                val cy = py - 4f + sin(a) * 24f
                val col = if (i % 2 == 0) Color(0xFFFF4D6D) else Color(0xFFE9D5FF)
                withTransform({ rotate(degrees = (t * 80f + i * 60f), pivot = Offset(cx, cy)) }) {
                    drawRect(col.copy(alpha = 0.92f), Offset(cx - 4f, cy - 5.5f), Size(8f, 11f))
                }
            }
        }
        SkinFxStyle.DREAM_STAR -> {
            drawOval(Color(0xFFC084FC).copy(alpha = 0.42f), Offset(px - 54f, footY - 12f), Size(108f, 24f), style = Stroke(width = 2.0f))
            for (i in 0 until 6) {
                val a = t * 1.4f + i * (2f * PI.toFloat() / 6f)
                val col = when (i % 3) { 0 -> Color(0xFFFDE68A); 1 -> Color(0xFF67E8F9); else -> Color(0xFFE9D5FF) }
                drawRect(col.copy(alpha = 0.92f), Offset(px + cos(a) * 50f - 3f, py - 12f + sin(a) * 22f - 3f), Size(6f, 6f))
            }
        }
        SkinFxStyle.PHANTOM_VEIL -> {
            drawCircle(Color(0xFFB366FF).copy(alpha = 0.36f), radius = 46f, center = Offset(px, py - 16f), style = Stroke(width = 2.2f))
            for (i in 0 until 6) {
                val a = -t * 1.7f + i * (2f * PI.toFloat() / 6f)
                val col = if (i % 2 == 0) Color(0xFFFF2E63) else Color(0xFFE9D5FF)
                drawRect(col.copy(alpha = 0.90f), Offset(px + cos(a) * 54f - 3.5f, py + sin(a) * 26f - 2.5f), Size(7f, 5f))
            }
        }
        else -> Unit
    }
}

private fun DrawScope.drawMuzzleFlashes(engine: RoguelikeEngine) {
    for (m in engine.muzzleFlashes) {
        val alpha = (m.life / m.maxLife).coerceIn(0f, 1f)
        val c = Color(m.colorHex)
        val r = m.size * (0.65f + (1f - alpha) * 0.6f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = alpha), c.copy(alpha = alpha * 0.75f), Color.Transparent),
                center = Offset(m.x, m.y),
                radius = r * 1.4f
            ),
            radius = r * 1.4f,
            center = Offset(m.x, m.y)
        )
        // Sharp muzzle flash star spikes
        val dx = cos(m.angle) * r * 1.35f
        val dy = sin(m.angle) * r * 1.35f
        val px = -sin(m.angle) * r * 0.75f
        val py = cos(m.angle) * r * 0.75f
        drawLine(Color.White.copy(alpha = alpha), Offset(m.x - dx * 0.3f, m.y - dy * 0.3f), Offset(m.x + dx, m.y + dy), strokeWidth = 4.5f * alpha, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = alpha * 0.9f), Offset(m.x - px, m.y - py), Offset(m.x + px, m.y + py), strokeWidth = 3f * alpha, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawSlashArcs(engine: RoguelikeEngine) {
    for (s in engine.slashArcs) {
        val alpha = (s.life / s.maxLife).coerceIn(0f, 1f)
        val expand = 0.88f + (1f - alpha) * 0.22f
        val rad = s.radius * expand
        val deg = Math.toDegrees(s.angle.toDouble()).toFloat()
        val c = Color(s.colorHex)
        val sweep = when (s.styleTag) {
            3 -> 164f
            4 -> 156f
            else -> 136f
        }
        val outerColor = if (s.styleTag == 4) Color(0xFFFFE066) else if (s.styleTag == 2) Color(0xFFFF9F43) else c
        // Outer glow rim
        drawArc(
            color = outerColor.copy(alpha = alpha * 0.45f),
            startAngle = deg - (sweep * 0.54f),
            sweepAngle = sweep * 1.08f,
            useCenter = false,
            topLeft = Offset(s.x - rad * 1.06f, s.y - rad * 1.06f),
            size = Size(rad * 2.12f, rad * 2.12f),
            style = Stroke(width = (if (s.styleTag == 4) 34f else 28f) * alpha, cap = StrokeCap.Round)
        )
        // Main vibrant anime crescent blade trail
        drawArc(
            color = c.copy(alpha = alpha * 0.92f),
            startAngle = deg - (sweep * 0.5f),
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(s.x - rad, s.y - rad),
            size = Size(rad * 2f, rad * 2f),
            style = Stroke(width = 18f * alpha, cap = StrokeCap.Round)
        )
        // Secondary prism / blood double-edge arc
        if (s.styleTag == 3 || s.styleTag == 4) {
            val edgeCol = if (s.styleTag == 4) Color(0xFF00F0FF) else Color(0xFFFFD166)
            drawArc(
                color = edgeCol.copy(alpha = alpha * 0.85f),
                startAngle = deg - (sweep * 0.44f),
                sweepAngle = sweep * 0.88f,
                useCenter = false,
                topLeft = Offset(s.x - rad * 0.82f, s.y - rad * 0.82f),
                size = Size(rad * 1.64f, rad * 1.64f),
                style = Stroke(width = 5.5f * alpha, cap = StrokeCap.Round)
            )
        }
        // Blazing white-hot edge core
        drawArc(
            color = Color.White.copy(alpha = alpha * 0.95f),
            startAngle = deg - (sweep * 0.42f),
            sweepAngle = sweep * 0.84f,
            useCenter = false,
            topLeft = Offset(s.x - rad * 0.95f, s.y - rad * 0.95f),
            size = Size(rad * 1.90f, rad * 1.90f),
            style = Stroke(width = 6.5f * alpha, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawHitImpacts(engine: RoguelikeEngine) {
    for (h in engine.hitImpacts) {
        val t = 1f - (h.life / h.maxLife).coerceIn(0f, 1f)
        val alpha = (1f - t).coerceIn(0f, 1f)
        val c = Color(h.colorHex)
        val ringRadius = h.radius * (0.35f + t * 0.95f)

        // Expanding kinetic shockwave ring
        drawCircle(
            color = c.copy(alpha = alpha * 0.85f),
            radius = ringRadius,
            center = Offset(h.x, h.y),
            style = Stroke(width = (if (h.isCrit) 5.5f else 3.2f) * alpha)
        )
        // Crisp anime impact cross-slash (X-flash)
        val arm = h.radius * (0.7f + t * 0.55f)
        val a1 = h.angle + 0.65f
        val a2 = h.angle - 0.65f
        drawLine(
            color = c.copy(alpha = alpha),
            start = Offset(h.x - cos(a1) * arm, h.y - sin(a1) * arm),
            end = Offset(h.x + cos(a1) * arm, h.y + sin(a1) * arm),
            strokeWidth = (if (h.isCrit) 6f else 3.8f) * alpha,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = alpha),
            start = Offset(h.x - cos(a1) * arm * 0.75f, h.y - sin(a1) * arm * 0.75f),
            end = Offset(h.x + cos(a1) * arm * 0.75f, h.y + sin(a1) * arm * 0.75f),
            strokeWidth = (if (h.isCrit) 2.8f else 1.8f) * alpha,
            cap = StrokeCap.Round
        )
        if (h.isCrit) {
            drawLine(
                color = c.copy(alpha = alpha),
                start = Offset(h.x - cos(a2) * arm * 0.85f, h.y - sin(a2) * arm * 0.85f),
                end = Offset(h.x + cos(a2) * arm * 0.85f, h.y + sin(a2) * arm * 0.85f),
                strokeWidth = 5f * alpha,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(h.x - cos(a2) * arm * 0.65f, h.y - sin(a2) * arm * 0.65f),
                end = Offset(h.x + cos(a2) * arm * 0.65f, h.y + sin(a2) * arm * 0.65f),
                strokeWidth = 2.4f * alpha,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawProjectiles(
    engine: RoguelikeEngine,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float,
    powerSaveMode: Boolean
) {
    val t = engine.elapsedTime
    for (p in engine.projectiles) {
        val isLob = p.motionKind == ProjectileMotionKind.LOB_ARC || p.motionKind == ProjectileMotionKind.TERRAIN_CRYSTAL
        if (isLob) {
            if (p.x < viewLeft && p.targetX < viewLeft) continue
            if (p.x > viewRight && p.targetX > viewRight) continue
            if (p.y < viewTop && p.targetY < viewTop) continue
            if (p.y > viewBottom && p.targetY > viewBottom) continue
        } else {
            if (p.x < viewLeft || p.x > viewRight || p.y < viewTop || p.y > viewBottom) continue
        }
        val c = Color(p.colorHex)
        val sprite = PixelSpriteAtlas.bulletSprite(
            p.visualKind,
            if (p.fromPlayer) p.colorHex else 0,
            p.accentColorHex
        )
        val spinAlways = when (p.visualKind) {
            BulletVisualKind.SHURIKEN_STAR,
            BulletVisualKind.NEON_CHAKRAM,
            BulletVisualKind.SOLAR_SAW_WHEEL,
            BulletVisualKind.REAPER_SCYTHE_DISC,
            BulletVisualKind.CROSS_SLASH_X,
            BulletVisualKind.ARCANE_STAR,
            BulletVisualKind.RUNE_SIGIL_HEX,
            BulletVisualKind.CELESTIAL_GLYPH_RING,
            BulletVisualKind.VOID_SINGULARITY_CORE,
            BulletVisualKind.SUPREME_SOLAR_FLARE,
            BulletVisualKind.MORTAR_SHELL,
            BulletVisualKind.METEOR_COMET,
            BulletVisualKind.CRYSTAL_ORB,
            BulletVisualKind.ENEMY_FIRE_BOMB,
            BulletVisualKind.BOSS_VOID_STAR -> true
            else -> false
        } || p.motionKind == ProjectileMotionKind.ENEMY_BOOMERANG ||
            p.motionKind == ProjectileMotionKind.SPIRAL_CURVE ||
            p.motionKind == ProjectileMotionKind.SPLIT_BURST

        if (isLob) {
            val progress = (1f - (p.life / p.maxLife.coerceAtLeast(0.05f))).coerceIn(0f, 1f)
            val arcHeight = sin(progress * PI.toFloat()) * 92f
            val blastR = if (p.explosionRadius > 10f) p.explosionRadius else 90f
            drawCircle(color = c.copy(alpha = 0.16f + progress * 0.18f), radius = blastR, center = Offset(p.targetX, p.targetY))
            drawCircle(color = c.copy(alpha = 0.78f), radius = blastR, center = Offset(p.targetX, p.targetY), style = Stroke(width = 2.5f))
            drawOval(color = Color.Black.copy(alpha = 0.42f), topLeft = Offset(p.x - 10f, p.y - 4f), size = Size(20f, 9f))
            val drawY = p.y - arcHeight
            if (!powerSaveMode) drawCircle(color = c.copy(alpha = 0.36f), radius = p.radius * 1.65f, center = Offset(p.x, drawY))
            val sz = (p.radius * 2.8f).toInt().coerceIn(26, 46)
            withTransform({
                rotate(degrees = t * 520f, pivot = Offset(p.x, drawY))
            }) {
                drawImage(
                    image = sprite,
                    dstOffset = IntOffset((p.x - sz / 2f).toInt(), (drawY - sz / 2f).toInt()),
                    dstSize = IntSize(sz, sz),
                    filterQuality = FilterQuality.None
                )
            }
            continue
        }

        if (p.isLaser) {
            val tailX = p.x - p.vx * 0.045f
            val tailY = p.y - p.vy * 0.045f
            drawLine(color = c.copy(alpha = 0.50f), start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 2.4f, cap = StrokeCap.Round)
            if (p.visualKind == BulletVisualKind.PRISM_DIAMOND_BEAM || p.visualKind == BulletVisualKind.SUPREME_SOLAR_FLARE || p.visualKind == BulletVisualKind.HARP_NOTE_LANCE) {
                drawLine(color = Color(p.accentColorHex).copy(alpha = 0.72f), start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 1.45f, cap = StrokeCap.Round)
            }
            drawLine(color = Color.White, start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 0.85f, cap = StrokeCap.Round)
        } else if (!powerSaveMode && p.visualKind == BulletVisualKind.LIGHTNING_SPEAR) {
            val tailX = p.x - p.vx * 0.042f
            val tailY = p.y - p.vy * 0.042f
            val mx = (p.x + tailX) * 0.5f + sin(t * 48f + p.x) * 6f
            val my = (p.y + tailY) * 0.5f + cos(t * 48f + p.y) * 6f
            drawLine(color = Color(p.accentColorHex).copy(alpha = 0.85f), start = Offset(tailX, tailY), end = Offset(mx, my), strokeWidth = 3f, cap = StrokeCap.Round)
            drawLine(color = Color.White.copy(alpha = 0.90f), start = Offset(mx, my), end = Offset(p.x, p.y), strokeWidth = 2.4f, cap = StrokeCap.Round)
        } else if (!powerSaveMode && (p.visualKind == BulletVisualKind.SUPREME_PRISM_BLADE || p.visualKind == BulletVisualKind.SUPREME_SOLAR_FLARE)) {
            val tailX = p.x - p.vx * 0.042f
            val tailY = p.y - p.vy * 0.042f
            drawLine(color = Color(0xFFFFE066).copy(alpha = 0.55f), start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 1.9f, cap = StrokeCap.Round)
            drawLine(color = c.copy(alpha = 0.72f), start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 1.05f, cap = StrokeCap.Round)
        } else if (!powerSaveMode && (p.fromPlayer || (abs(p.vx) + abs(p.vy)) > 320f)) {
            val tailX = p.x - p.vx * 0.024f
            val tailY = p.y - p.vy * 0.024f
            drawLine(color = c.copy(alpha = 0.40f), start = Offset(tailX, tailY), end = Offset(p.x, p.y), strokeWidth = p.radius * 1.25f, cap = StrokeCap.Round)
        }
        if (!powerSaveMode) {
            drawCircle(color = c.copy(alpha = 0.30f), radius = p.radius * 1.65f, center = Offset(p.x, p.y))
        }
        if (!p.fromPlayer && p.motionKind == ProjectileMotionKind.STUTTER_HOMING && !p.stutterTriggered) {
            val age = (p.maxLife - p.life).coerceAtLeast(0f)
            if (age >= 0.25f) {
                val pulse = 0.55f + 0.45f * sin(t * 28f)
                drawCircle(
                    color = c.copy(alpha = 0.82f * pulse),
                    radius = p.radius * (1.85f + 0.35f * pulse),
                    center = Offset(p.x, p.y),
                    style = Stroke(width = 2.2f)
                )
                val segs = 6
                for (k in 1..segs) {
                    val f = k.toFloat() / (segs + 1)
                    val sx = p.x + (engine.playerX - p.x) * f
                    val sy = p.y + (engine.playerY - p.y) * f
                    drawCircle(color = c.copy(alpha = 0.28f * pulse), radius = 2.4f, center = Offset(sx, sy))
                }
            }
        }
        if (!p.fromPlayer && p.motionKind == ProjectileMotionKind.SPLIT_BURST && !p.splitTriggered && p.splitAtAge > 0f) {
            val age = (p.maxLife - p.life).coerceAtLeast(0f)
            val ratio = (1f - age / p.splitAtAge).coerceIn(0f, 1f)
            drawCircle(
                color = Color(0xFFFFE066).copy(alpha = 0.35f + (1f - ratio) * 0.55f),
                radius = p.radius * (1.35f + ratio * 1.25f),
                center = Offset(p.x, p.y),
                style = Stroke(width = 2.2f)
            )
        }
        val aspect = sprite.width.toFloat() / sprite.height.coerceAtLeast(1).toFloat()
        val drawH = (p.radius * 2.75f).coerceIn(18f, 44f)
        val drawW = (drawH * aspect).coerceIn(18f, 56f)
        val rotDeg = if (spinAlways) {
            (t * 540f + p.x * 0.3f)
        } else {
            Math.toDegrees(atan2(p.vy, p.vx).toDouble()).toFloat()
        }
        withTransform({
            translate(left = p.x, top = p.y)
            rotate(degrees = rotDeg, pivot = Offset.Zero)
        }) {
            drawImage(
                image = sprite,
                dstOffset = IntOffset((-drawW / 2f).toInt(), (-drawH / 2f).toInt()),
                dstSize = IntSize(drawW.toInt(), drawH.toInt()),
                filterQuality = FilterQuality.None
            )
        }
    }
}

private fun DrawScope.drawLightningBolts(engine: RoguelikeEngine) {
    for (b in engine.lightningBolts) {
        val midX = (b.x1 + b.x2) * 0.5f + sin(engine.elapsedTime * 50f) * 14f
        val midY = (b.y1 + b.y2) * 0.5f + cos(engine.elapsedTime * 50f) * 14f
        val c = Color(b.colorHex)
        drawLine(color = c, start = Offset(b.x1, b.y1), end = Offset(midX, midY), strokeWidth = 5f)
        drawLine(color = c, start = Offset(midX, midY), end = Offset(b.x2, b.y2), strokeWidth = 5f)
        drawLine(color = Color.White, start = Offset(b.x1, b.y1), end = Offset(midX, midY), strokeWidth = 2f)
        drawLine(color = Color.White, start = Offset(midX, midY), end = Offset(b.x2, b.y2), strokeWidth = 2f)
    }
}

private fun DrawScope.drawParticles(
    engine: RoguelikeEngine,
    viewLeft: Float,
    viewRight: Float,
    viewTop: Float,
    viewBottom: Float
) {
    for (p in engine.particles) {
        if (p.x < viewLeft || p.x > viewRight || p.y < viewTop || p.y > viewBottom) continue
        val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
        val c = Color(p.colorHex).copy(alpha = alpha)
        if (p.isStreak && (abs(p.vx) + abs(p.vy)) > 40f) {
            val tailX = p.x - p.vx * 0.032f
            val tailY = p.y - p.vy * 0.032f
            drawLine(
                color = c,
                start = Offset(tailX, tailY),
                end = Offset(p.x, p.y),
                strokeWidth = (p.size * 0.72f * alpha).coerceAtLeast(1.5f),
                cap = StrokeCap.Round
            )
        } else {
            val s = p.size * (0.5f + alpha * 0.5f)
            drawRect(
                color = c,
                topLeft = Offset(p.x - s / 2f, p.y - s / 2f),
                size = Size(s, s)
            )
        }
    }
}

private fun DrawScope.drawFloatingTexts(engine: RoguelikeEngine) {
    for (ft in engine.floatingTexts) {
        val progress = 1f - (ft.life / ft.maxLife.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
        val popScale = if (progress < 0.18f) {
            1.65f - (progress / 0.18f) * 0.65f
        } else 1f
        val alpha = ((ft.life / ft.maxLife.coerceAtLeast(0.1f)) * 1.4f).coerceIn(0f, 1f)
        val baseSize = if (ft.isCrit) 27f else 18f
        val finalSize = baseSize * popScale

        floatingTextStrokePaint.textSize = finalSize
        floatingTextStrokePaint.alpha = (alpha * 235).toInt()
        floatingTextFillPaint.textSize = finalSize
        floatingTextFillPaint.color = ft.colorHex
        floatingTextFillPaint.alpha = (alpha * 255).toInt()

        drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, floatingTextStrokePaint)
        drawContext.canvas.nativeCanvas.drawText(ft.text, ft.x, ft.y, floatingTextFillPaint)
    }
}

/**
 * Full-screen blood vignette, edge blood splatters, low-HP heartbeat pulse,
 * and shield-break / impact flashes rendered in screen space.
 */
private fun DrawScope.drawScreenImpactOverlays(engine: RoguelikeEngine) {
    val w = size.width
    val h = size.height

    // 1. Brief impact / skill flash tint
    if (engine.screenFlashAlpha > 0.01f) {
        drawRect(color = Color(engine.screenFlashColorHex).copy(alpha = engine.screenFlashAlpha.coerceIn(0f, 0.85f)))
    }

    // 1b. Non-blocking anime-style Ultimate Cut-In banner & radial edge speedlines
    engine.ultimateCutIn?.let { cut ->
        val p = (1f - (cut.life / cut.maxLife.coerceAtLeast(0.01f))).coerceIn(0f, 1f)
        val env = when {
            p < 0.16f -> p / 0.16f
            p > 0.72f -> (1f - p) / 0.28f
            else -> 1f
        }.coerceIn(0f, 1f)
        val accent = Color(cut.accentColorHex)
        val bandY = h * 0.20f
        val bandH = (h * 0.13f).coerceIn(48f, 84f)
        val slideX = if (p < 0.16f) (1f - p / 0.16f) * -w * 0.35f else 0f
        // Edge speedlines
        for (k in 0 until 8) {
            val ly = (k + 0.5f) / 8f * h
            val lw = w * (0.14f + (k % 3) * 0.05f) * env
            drawRect(accent.copy(alpha = 0.28f * env), Offset(0f, ly - 2f), Size(lw, 4f))
            drawRect(Color.White.copy(alpha = 0.22f * env), Offset(w - lw, ly - 1.5f), Size(lw, 3f))
        }
        drawRect(Color(0xD80A0614).copy(alpha = 0.78f * env), Offset(0f, bandY), Size(w, bandH))
        drawRect(accent.copy(alpha = 0.90f * env), Offset(0f, bandY), Size(w, 3.5f))
        drawRect(accent.copy(alpha = 0.90f * env), Offset(0f, bandY + bandH - 3.5f), Size(w, 3.5f))
        val text = "✦ ${cut.skillName} ✦"
        floatingTextStrokePaint.textSize = (bandH * 0.50f).coerceIn(28f, 44f)
        floatingTextStrokePaint.alpha = (230 * env).toInt()
        floatingTextFillPaint.textSize = floatingTextStrokePaint.textSize
        floatingTextFillPaint.color = cut.accentColorHex
        floatingTextFillPaint.alpha = (255 * env).toInt()
        val ty = bandY + bandH * 0.68f
        drawContext.canvas.nativeCanvas.drawText(text, w * 0.5f + slideX, ty, floatingTextStrokePaint)
        drawContext.canvas.nativeCanvas.drawText(text, w * 0.5f + slideX, ty, floatingTextFillPaint)
    }

    // 2. Shield-break cyan shatter vignette
    if (engine.shieldBreakFlash > 0.02f) {
        val a = (engine.shieldBreakFlash * 0.5f).coerceIn(0f, 0.75f)
        val gradR = (maxOf(w, h) * 0.72f).coerceAtLeast(16f)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Transparent, Color(0xFF00F0FF).copy(alpha = a)),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = gradR
            )
        )
    }

    // 3. Player hurt blood vignette + low-HP heartbeat crimson pulse + edge blood splatters
    val hpRatio = engine.hp.toFloat() / engine.maxHp.coerceAtLeast(1)
    val lowHpPulse = if (hpRatio < 0.35f) {
        val urgency = ((0.35f - hpRatio) / 0.35f).coerceIn(0f, 1f)
        urgency * (0.28f + 0.18f * (0.5f + 0.5f * sin(engine.elapsedTime * 7.5f)))
    } else 0f

    val bloodAlpha = maxOf(engine.playerBloodOverlay * 0.72f, lowHpPulse).coerceIn(0f, 0.92f)
    if (bloodAlpha > 0.02f) {
        // Deep crimson radial edge vignette
        val bloodGradR = (maxOf(w, h) * 0.68f).coerceAtLeast(16f)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFF8C081B).copy(alpha = (bloodAlpha * 0.18f).coerceIn(0f, 1f)),
                    Color(0xFFD90B2C).copy(alpha = (bloodAlpha * 0.78f).coerceIn(0f, 1f))
                ),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = bloodGradR
            )
        )

        // Stylized blood splatters clinging to the 4 edges & corners of the screen
        val splatAlpha = (engine.playerBloodOverlay * 0.85f + lowHpPulse * 0.45f).coerceIn(0f, 0.85f)
        val dripOffset = (1f - engine.playerBloodOverlay).coerceIn(0f, 1f) * 26f
        val splatColor = Color(0xFFB80A24).copy(alpha = splatAlpha)
        val splatDark = Color(0xFF6B0414).copy(alpha = splatAlpha * 0.9f)

        val splatters = listOf(
            Triple(w * 0.06f, h * 0.14f + dripOffset * 0.6f, 26f),
            Triple(w * 0.11f, h * 0.09f + dripOffset, 15f),
            Triple(w * 0.92f, h * 0.18f + dripOffset * 0.8f, 30f),
            Triple(w * 0.87f, h * 0.10f + dripOffset * 0.5f, 14f),
            Triple(w * 0.08f, h * 0.84f + dripOffset * 0.4f, 32f),
            Triple(w * 0.15f, h * 0.90f, 16f),
            Triple(w * 0.91f, h * 0.82f + dripOffset * 0.5f, 28f),
            Triple(w * 0.83f, h * 0.91f, 18f),
            Triple(w * 0.48f, h * 0.04f + dripOffset, 20f)
        )
        for ((sx, sy, sr) in splatters) {
            drawCircle(color = splatColor, radius = sr, center = Offset(sx, sy))
            drawCircle(color = splatDark, radius = sr * 0.55f, center = Offset(sx + sr * 0.35f, sy + sr * 0.25f))
            // Thin blood drip streak downward
            drawLine(
                color = splatColor,
                start = Offset(sx, sy),
                end = Offset(sx, sy + sr * 1.45f + dripOffset * 0.9f),
                strokeWidth = sr * 0.28f,
                cap = StrokeCap.Round
            )
            drawCircle(color = splatColor, radius = sr * 0.22f, center = Offset(sx - sr * 1.1f, sy - sr * 0.4f))
        }
    }
}
