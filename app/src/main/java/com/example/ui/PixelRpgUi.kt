package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.game.audio.CombatFeedbackManager
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.game.engine.HazardTileKind
import com.example.game.engine.RoguelikeEngine
import com.example.ui.theme.AmberGold
import com.example.ui.theme.SpireBorder
import com.example.ui.theme.SpireVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.sin

enum class RpgTier(val bg: Color) {
    CANVAS(Color(0xFF0A0814)),
    SECTION(Color(0xFF141126)),
    SLOT(Color(0xFF1E1938))
}

/**
 * Shared pixel-anime RPG beveled container with chamfered corners, dark outer pixel outline,
 * inner top highlight/bottom shadow, optional corner rivets, and optional left rarity stripe.
 */
@Composable
fun PixelRpgFrame(
    modifier: Modifier = Modifier,
    tier: RpgTier = RpgTier.SECTION,
    borderColor: Color = SpireBorder,
    accentStripeColor: Color? = null,
    backgroundColor: Color = tier.bg,
    cutSize: Dp = 5.dp,
    showRivets: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = remember(cutSize) { CutCornerShape(cutSize) }
    val clickMod = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else Modifier
    val panelBrush = remember(backgroundColor) {
        Brush.verticalGradient(
            listOf(
                lerp(backgroundColor, Color.White, 0.065f),
                backgroundColor,
                lerp(backgroundColor, Color.Black, 0.24f)
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(panelBrush)
            .then(clickMod)
            .drawWithContent {
                val strokeOuter = 2.dp.toPx()
                val strokeInner = 1.5.dp.toPx()
                val cut = cutSize.toPx()
                val w = size.width
                val h = size.height

                drawContent()

                // Optional crisp left rarity/category accent stripe
                if (accentStripeColor != null) {
                    val stripeW = 3.2.dp.toPx()
                    drawRect(
                        color = accentStripeColor,
                        topLeft = Offset(0f, cut * 0.7f),
                        size = Size(stripeW, (h - cut * 1.4f).coerceAtLeast(0f))
                    )
                }

                // Subtle top specular inner bevel & bottom shadow bevel
                drawLine(
                    color = Color.White.copy(alpha = 0.24f),
                    start = Offset(cut, strokeInner + 0.5f),
                    end = Offset((w - cut).coerceAtLeast(cut), strokeInner + 0.5f),
                    strokeWidth = 1.2.dp.toPx()
                )
                drawLine(
                    color = borderColor.copy(alpha = 0.30f),
                    start = Offset(cut + 1.dp.toPx(), strokeInner + 2.dp.toPx()),
                    end = Offset((w - cut - 1.dp.toPx()).coerceAtLeast(cut + 1.dp.toPx()), strokeInner + 2.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = Color.Black.copy(alpha = 0.48f),
                    start = Offset(cut, h - strokeInner - 0.5f),
                    end = Offset((w - cut).coerceAtLeast(cut), h - strokeInner - 0.5f),
                    strokeWidth = 1.6.dp.toPx()
                )

                val outlinePath = Path().apply {
                    moveTo(cut, 0f)
                    lineTo(w - cut, 0f)
                    lineTo(w, cut)
                    lineTo(w, h - cut)
                    lineTo(w - cut, h)
                    lineTo(cut, h)
                    lineTo(0f, h - cut)
                    lineTo(0f, cut)
                    close()
                }
                // Crisp metallic/accent inner rim
                drawPath(
                    path = outlinePath,
                    color = borderColor,
                    style = Stroke(width = strokeInner + 1.0f)
                )
                // Dark pixel outer outline framing
                drawPath(
                    path = outlinePath,
                    color = Color(0xFF06040D),
                    style = Stroke(width = strokeOuter * 0.55f)
                )

                // Refined pixel L-corner brackets & rivets for classic dungeon RPG panel depth
                if (showRivets && w >= 42f && h >= 32f) {
                    val r = 2.6.dp.toPx()
                    val arm = 6.dp.toPx()
                    val pad = cut + 2.dp.toPx()
                    val rivetCol = lerp(borderColor, Color.White, 0.25f).copy(alpha = 0.90f)
                    drawRect(rivetCol, Offset(pad, 3.dp.toPx()), Size(r, r))
                    drawRect(rivetCol, Offset(w - pad - r, 3.dp.toPx()), Size(r, r))
                    drawRect(rivetCol, Offset(pad, h - 3.dp.toPx() - r), Size(r, r))
                    drawRect(rivetCol, Offset(w - pad - r, h - 3.dp.toPx() - r), Size(r, r))
                    if (w >= 96f && h >= 64f) {
                        val bCol = lerp(borderColor, AmberGold, 0.18f).copy(alpha = 0.55f)
                        drawLine(bCol, Offset(pad, 5.dp.toPx()), Offset(pad + arm, 5.dp.toPx()), strokeWidth = 1.4.dp.toPx())
                        drawLine(bCol, Offset(w - pad - arm, 5.dp.toPx()), Offset(w - pad, 5.dp.toPx()), strokeWidth = 1.4.dp.toPx())
                        drawLine(bCol, Offset(pad, h - 5.dp.toPx()), Offset(pad + arm, h - 5.dp.toPx()), strokeWidth = 1.4.dp.toPx())
                        drawLine(bCol, Offset(w - pad - arm, h - 5.dp.toPx()), Offset(w - pad, h - 5.dp.toPx()), strokeWidth = 1.4.dp.toPx())
                    }
                }
            },
        content = content
    )
}

/**
 * Tactile 2D pixel-RPG button with chamfered corners, top highlight lip,
 * and 3D bottom ledge that physically depresses on tap.
 */
@Composable
fun RpgGameButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = AmberGold,
    contentColor: Color = SpireVoid,
    borderColor: Color = Color(0xFF06040D),
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val uiFeedback = LocalUiFeedback.current
    val shape = remember { CutCornerShape(5.dp) }

    val activeFill = if (enabled) containerColor else Color(0xFF282438)
    val activeBrush = remember(activeFill, enabled) {
        if (enabled) {
            Brush.verticalGradient(
                listOf(
                    lerp(activeFill, Color.White, 0.16f),
                    activeFill,
                    lerp(activeFill, Color.Black, 0.18f)
                )
            )
        } else {
            Brush.verticalGradient(listOf(activeFill, activeFill))
        }
    }
    val topGloss = if (enabled) lerp(activeFill, Color.White, 0.42f) else Color.White.copy(alpha = 0.08f)
    val bottomLip = if (enabled) lerp(activeFill, Color.Black, 0.48f) else Color(0xFF161321)
    val rimColor = if (enabled) borderColor else Color(0xFF3E3854)
    val lipHeightDp = if (pressed && enabled) 1.5.dp else 4.dp
    val pressShiftDp = if (pressed && enabled) 1.5.dp else 0.dp

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(activeBrush)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    uiFeedback?.onUiClick("tap")
                    onClick()
                }
            )
            .drawWithContent {
                val w = size.width
                val h = size.height
                val cut = 5.dp.toPx()
                val lipPx = lipHeightDp.toPx()
                val glossPx = 3.dp.toPx()

                // 3D bottom base ledge
                drawRect(
                    color = bottomLip,
                    topLeft = Offset(0f, h - lipPx),
                    size = Size(w, lipPx)
                )
                // Bright top bevel highlight
                drawRect(
                    color = topGloss,
                    topLeft = Offset(cut * 0.5f, 0f),
                    size = Size((w - cut).coerceAtLeast(0f), glossPx)
                )
                // Pixel highlight dots at top-left & top-right corners
                if (pressed && enabled) {
                    val sparkCol = Color.White.copy(alpha = 0.85f)
                    val s = 3.dp.toPx()
                    drawRect(sparkCol, Offset(cut, 2.dp.toPx()), Size(s, s))
                    drawRect(sparkCol, Offset(w - cut - s, 2.dp.toPx()), Size(s, s))
                    drawRect(AmberGold.copy(alpha = 0.85f), Offset(cut, h - lipPx - s), Size(s, s))
                    drawRect(AmberGold.copy(alpha = 0.85f), Offset(w - cut - s, h - lipPx - s), Size(s, s))
                }
                if (enabled) {
                    val dot = 2.5.dp.toPx()
                    drawRect(Color.White.copy(alpha = 0.52f), Offset(cut + 2.dp.toPx(), glossPx + 1.5.dp.toPx()), Size(dot, dot))
                    drawRect(Color.White.copy(alpha = 0.35f), Offset(w - cut - 4.5.dp.toPx(), glossPx + 1.5.dp.toPx()), Size(dot, dot))
                }

                drawContent()

                val outline = Path().apply {
                    moveTo(cut, 0f)
                    lineTo(w - cut, 0f)
                    lineTo(w, cut)
                    lineTo(w, h - cut)
                    lineTo(w - cut, h)
                    lineTo(cut, h)
                    lineTo(0f, h - cut)
                    lineTo(0f, cut)
                    close()
                }
                drawPath(outline, color = rimColor, style = Stroke(width = 2.dp.toPx()))
            },
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (enabled) contentColor else TextSecondary
        ) {
            Row(
                modifier = Modifier
                    .padding(contentPadding)
                    .padding(bottom = 2.dp)
                    .offset { IntOffset(0, pressShiftDp.roundToPx()) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

/**
 * Tight Japanese-anime bust/face crop portrait inside a beveled pixel-RPG frame,
 * keeping heroine faces crisp and recognizable even in compact HUD & crest boxes.
 */
@Composable
fun HeroBustPortrait(
    bitmap: ImageBitmap,
    contentDescription: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    PixelRpgFrame(
        modifier = modifier,
        tier = RpgTier.CANVAS,
        borderColor = accentColor.copy(alpha = 0.9f),
        backgroundColor = Color(0xFF0B0917),
        cutSize = 5.dp,
        showRivets = false
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.34f), Color(0xFF0B0917))
                    )
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                filterQuality = FilterQuality.None,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.92f
                        scaleY = 1.92f
                        transformOrigin = TransformOrigin(0.5f, 0.13f)
                    }
            )
            // Subtle inner corner glint & bottom depth vignette
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.10f),
                            0.25f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1.0f to Color(0x6606040E)
                        )
                    )
            )
        }
    }
}

/**
 * Compact dark-obsidian pixel tactical minimap displaying room obstacles, hazard tiles,
 * clear-floor interactive props (portal/anvil/merchant/chest/shrine), enemies, and player.
 */
@Composable
fun PixelTacticalMinimap(
    engine: RoguelikeEngine,
    frameTick: Long,
    modifier: Modifier = Modifier
) {
    PixelRpgFrame(
        modifier = modifier.size(width = 114.dp, height = 72.dp),
        tier = RpgTier.CANVAS,
        borderColor = Color(0xFF53487C),
        backgroundColor = Color(0xCC0A0814),
        cutSize = 4.dp,
        showRivets = false
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            // Read frameTick so Compose invalidates the minimap cleanly every frame
            val tickPulse = if (frameTick >= 0L) 0.65f + 0.35f * sin(engine.elapsedTime * 6f) else 1f
            val sx = size.width / engine.worldWidth.coerceAtLeast(1f)
            val sy = size.height / engine.worldHeight.coerceAtLeast(1f)

            // Interior arena floor & subtle wall frame
            val wtX = engine.wallThickness * sx
            val wtY = engine.wallThickness * sy
            drawRect(color = Color(0xFF121024), topLeft = Offset.Zero, size = size)
            drawRect(
                color = Color(0xFF38315A),
                topLeft = Offset(wtX * 0.5f, wtY * 0.5f),
                size = Size((size.width - wtX).coerceAtLeast(1f), (size.height - wtY).coerceAtLeast(1f)),
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Floor hazard zones
            for (hz in engine.hazardZones) {
                val c = when (hz.kind) {
                    HazardTileKind.LAVA -> Color(0x99FF6B35)
                    HazardTileKind.FROST -> Color(0x9938BDF8)
                    HazardTileKind.BOOST -> Color(0x992EE59D)
                }
                drawCircle(
                    color = c,
                    radius = (hz.radius * sx).coerceAtLeast(2.5f),
                    center = Offset(hz.x * sx, hz.y * sy)
                )
            }

            // Obstacles & crystal barriers
            for (o in engine.obstacles) {
                drawRect(
                    color = if (o.isCrystalWall) Color(0xFF38BDF8) else Color(0xFF3D4A6B),
                    topLeft = Offset(o.x * sx, o.y * sy),
                    size = Size((o.w * sx).coerceAtLeast(2f), (o.h * sy).coerceAtLeast(2f))
                )
            }

            // Unused interactive props (portal, anvil, merchant, chest, shrine)
            for (prop in engine.props) {
                if (prop.used) continue
                val px = prop.x * sx
                val py = prop.y * sy
                when (prop.kind) {
                    "portal" -> drawCircle(
                        color = Color(0xFF00F0FF).copy(alpha = tickPulse),
                        radius = 4.dp.toPx(),
                        center = Offset(px, py),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                    "anvil" -> drawRect(Color(0xFFFFB830), Offset(px - 2.5.dp.toPx(), py - 2.5.dp.toPx()), Size(5.dp.toPx(), 5.dp.toPx()))
                    "merchant" -> drawRect(Color(0xFF2EE59D), Offset(px - 2.5.dp.toPx(), py - 2.5.dp.toPx()), Size(5.dp.toPx(), 5.dp.toPx()))
                    else -> drawRect(Color(0xFFFFD166), Offset(px - 2.dp.toPx(), py - 2.dp.toPx()), Size(4.dp.toPx(), 4.dp.toPx()))
                }
            }

            // Enemies
            for (e in engine.enemies) {
                val ex = e.x * sx
                val ey = e.y * sy
                if (e.isBoss) {
                    val d = 4.5.dp.toPx()
                    val path = Path().apply {
                        moveTo(ex, ey - d)
                        lineTo(ex + d, ey)
                        lineTo(ex, ey + d)
                        lineTo(ex - d, ey)
                        close()
                    }
                    drawPath(path, color = Color(0xFFFF2448))
                    drawPath(path, color = Color(0xFFFFD166).copy(alpha = tickPulse), style = Stroke(width = 1.dp.toPx()))
                } else if (e.isElite) {
                    val sz = 3.5.dp.toPx()
                    drawRect(Color(0xFFFF8C42), Offset(ex - sz * 0.5f, ey - sz * 0.5f), Size(sz, sz))
                } else {
                    val sz = 2.5.dp.toPx()
                    drawRect(Color(0xFFFF3864), Offset(ex - sz * 0.5f, ey - sz * 0.5f), Size(sz, sz))
                }
            }

            // Player dot
            val plx = engine.playerX * sx
            val ply = engine.playerY * sy
            val ps = 4.dp.toPx()
            drawCircle(
                color = Color(0xFF00F0FF).copy(alpha = 0.55f),
                radius = ps * 1.15f,
                center = Offset(plx, ply),
                style = Stroke(width = 1.dp.toPx())
            )
            drawRect(
                color = Color.White,
                topLeft = Offset(plx - ps * 0.5f, ply - ps * 0.5f),
                size = Size(ps, ps)
            )
        }
    }
}

/** Shared crisp pixel-RPG vital bar used by both gameplay HUD and in-run backpack hero dossier. */
@Composable
fun PixelVitalBar(
    iconBitmap: ImageBitmap,
    iconDescription: String,
    value: Int,
    maxVal: Int,
    color: Color,
    valueWidth: Dp = 50.dp
) {
    val ratio = (value.toFloat() / maxVal.coerceAtLeast(1)).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(
            bitmap = iconBitmap,
            contentDescription = iconDescription,
            filterQuality = FilterQuality.None,
            modifier = Modifier.size(16.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(12.dp)
                .clip(CutCornerShape(2.dp))
                .background(Color(0xFF07050E))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(12.dp)
                    .clip(CutCornerShape(2.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(color.copy(alpha = 0.98f), color, color.copy(alpha = 0.62f))
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.36f))
            )
            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
                repeat(3) {
                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color(0x55080512)))
                }
            }
        }
        Text(
            text = "$value/$maxVal",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.width(valueWidth)
        )
    }
}

val LocalUiFeedback = staticCompositionLocalOf<CombatFeedbackManager?> { null }

/**
 * Blocks pointer events on full-screen modal/overlay scrims from passing through to sibling
 * controls rendered beneath (e.g. gameplay joysticks/HUD or camp background), without consuming
 * child pointer changes so nested scrollables, sliders, and drag gestures work reliably.
 */
fun Modifier.consumeAllPointerEvents(): Modifier = pointerInput(Unit) {}
