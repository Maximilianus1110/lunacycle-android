package de.lunacycle.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
import de.lunacycle.core.domain.model.CyclePhase
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom hand-crafted botanical & lunar vector illustration drawn on Compose Canvas.
 * Adapts organically to the current [CyclePhase]:
 * - MENSTRUATION: Resting crescent moon cradling a warm terracotta droplet & calm horizon wave
 * - FOLLICULAR: Rising botanical stem with unfurling sage leaves & morning dew buds
 * - OVULATION: Full blooming botanical flower with sunlit golden halo & delicate petals
 * - LUTEAL: Warm autumn botanical sprig, golden seed pods & harvest half-moon
 * - null / discreet: Serene crescent moon & twin sage leaves
 */
@Composable
fun BotanicalPhaseIllustration(
    phase: CyclePhase?,
    discreetMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLunaCycleColors.current
    val terracotta = palette.period
    val sage = palette.fertile
    val deepSage = palette.ovulation
    val gold = palette.botanicalGold
    val petal = palette.botanicalPetal
    val leaf = palette.botanicalLeaf
    val softHalo = when {
        discreetMode -> palette.lutealSoft
        phase == CyclePhase.MENSTRUATION -> palette.periodSoft
        phase == CyclePhase.FOLLICULAR -> palette.fertileSoft
        phase == CyclePhase.OVULATION -> palette.ovulationSoft
        phase == CyclePhase.LUTEAL -> palette.lutealSoft
        else -> palette.fertileSoft
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = minOf(w, h) * 0.44f

        // Layered watercolor aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    softHalo.copy(alpha = 0.92f),
                    softHalo.copy(alpha = 0.40f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = r * 1.18f,
            ),
            radius = r * 1.18f,
            center = Offset(cx, cy),
        )

        // Fine botanical ring
        drawCircle(
            color = gold.copy(alpha = 0.28f),
            radius = r * 0.88f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx()),
        )

        if (discreetMode) {
            drawBotanicalCrescent(
                center = Offset(cx, cy),
                radius = r * 0.48f,
                moonColor = gold.copy(alpha = 0.85f),
                cutoutColor = softHalo,
            )
            drawLeaf(
                base = Offset(cx - r * 0.1f, cy + r * 0.45f),
                tip = Offset(cx + r * 0.42f, cy + r * 0.12f),
                 bulge = r * 0.22f,
                color = leaf.copy(alpha = 0.75f),
            )
            return@Canvas
        }

        when (phase) {
            CyclePhase.MENSTRUATION -> {
                // Crescent moon resting + warm terracotta droplet + gentle botanical stem
                drawBotanicalCrescent(
                    center = Offset(cx - r * 0.06f, cy - r * 0.04f),
                    radius = r * 0.52f,
                    moonColor = terracotta.copy(alpha = 0.88f),
                    cutoutColor = softHalo,
                )
                drawDroplet(
                    top = Offset(cx + r * 0.22f, cy - r * 0.18f),
                    height = r * 0.42f,
                    width = r * 0.26f,
                    color = petal,
                )
                drawLeaf(
                    base = Offset(cx - r * 0.45f, cy + r * 0.48f),
                    tip = Offset(cx - r * 0.05f, cy + r * 0.26f),
                    bulge = r * 0.16f,
                    color = sage.copy(alpha = 0.65f),
                )
                drawStarSparkle(Offset(cx + r * 0.36f, cy - r * 0.42f), r * 0.09f, gold)
            }

            CyclePhase.FOLLICULAR -> {
                // Rising curved stem with unfurling sage leaves & morning buds
                val stem = Path().apply {
                    moveTo(cx - r * 0.18f, cy + r * 0.62f)
                    quadraticTo(cx - r * 0.02f, cy + r * 0.05f, cx + r * 0.16f, cy - r * 0.54f)
                }
                drawPath(
                    path = stem,
                    color = deepSage,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                )
                drawLeaf(
                    base = Offset(cx - r * 0.08f, cy + r * 0.28f),
                    tip = Offset(cx - r * 0.52f, cy - r * 0.02f),
                    bulge = r * 0.22f,
                    color = leaf,
                )
                drawLeaf(
                    base = Offset(cx + r * 0.01f, cy + r * 0.02f),
                    tip = Offset(cx + r * 0.50f, cy - r * 0.20f),
                    bulge = -r * 0.22f,
                    color = sage,
                )
                drawLeaf(
                    base = Offset(cx + r * 0.08f, cy - r * 0.24f),
                    tip = Offset(cx - r * 0.28f, cy - r * 0.54f),
                    bulge = r * 0.17f,
                    color = leaf.copy(alpha = 0.85f),
                )
                drawCircle(
                    color = petal,
                    radius = r * 0.11f,
                    center = Offset(cx + r * 0.17f, cy - r * 0.56f),
                )
                drawStarSparkle(Offset(cx - r * 0.38f, cy - r * 0.36f), r * 0.08f, gold)
            }

            CyclePhase.OVULATION -> {
                // Radiant 8-petal botanical blossom with warm golden core
                for (i in 0 until 8) {
                    rotate(degrees = i * 45f, pivot = Offset(cx, cy)) {
                        drawLeaf(
                            base = Offset(cx, cy - r * 0.08f),
                            tip = Offset(cx, cy - r * 0.68f),
                            bulge = r * 0.22f,
                            color = if (i % 2 == 0) petal.copy(alpha = 0.82f) else leaf.copy(alpha = 0.68f),
                        )
                    }
                }
                drawCircle(
                    color = gold,
                    radius = r * 0.22f,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f),
                    radius = r * 0.10f,
                    center = Offset(cx - r * 0.05f, cy - r * 0.05f),
                )
            }

            CyclePhase.LUTEAL -> {
                // Warm golden harvest sprig + soft crescent halo
                drawCircle(
                    color = gold.copy(alpha = 0.24f),
                    radius = r * 0.46f,
                    center = Offset(cx + r * 0.14f, cy - r * 0.14f),
                )
                val branch = Path().apply {
                    moveTo(cx - r * 0.42f, cy + r * 0.52f)
                    quadraticTo(cx - r * 0.05f, cy + r * 0.12f, cx + r * 0.36f, cy - r * 0.44f)
                }
                drawPath(
                    path = branch,
                    color = gold,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                )
                val pairs = listOf(0.22f, 0.50f, 0.76f)
                pairs.forEach { t ->
                    val bx = cx - r * 0.42f + (r * 0.78f) * t
                    val by = cy + r * 0.52f - (r * 0.96f) * t
                    drawLeaf(
                        base = Offset(bx, by),
                        tip = Offset(bx - r * 0.30f, by - r * 0.18f),
                        bulge = r * 0.14f,
                        color = gold.copy(alpha = 0.88f),
                    )
                    drawLeaf(
                        base = Offset(bx, by),
                        tip = Offset(bx + r * 0.28f, by + r * 0.10f),
                        bulge = -r * 0.14f,
                        color = terracotta.copy(alpha = 0.72f),
                    )
                }
            }

            null -> {
                // Empty state: serene crescent moon + welcoming sage leaf & sparkle
                drawBotanicalCrescent(
                    center = Offset(cx - r * 0.05f, cy - r * 0.04f),
                    radius = r * 0.50f,
                    moonColor = terracotta.copy(alpha = 0.80f),
                    cutoutColor = softHalo,
                )
                drawLeaf(
                    base = Offset(cx + r * 0.04f, cy + r * 0.34f),
                    tip = Offset(cx + r * 0.52f, cy - r * 0.06f),
                    bulge = -r * 0.20f,
                    color = leaf,
                )
                drawStarSparkle(Offset(cx + r * 0.28f, cy - r * 0.38f), r * 0.10f, gold)
            }
        }
    }
}

private fun DrawScope.drawBotanicalCrescent(
    center: Offset,
    radius: Float,
    moonColor: Color,
    cutoutColor: Color,
) {
    drawCircle(color = moonColor, radius = radius, center = center)
    drawCircle(
        color = cutoutColor,
        radius = radius * 0.84f,
        center = Offset(center.x + radius * 0.38f, center.y - radius * 0.16f),
    )
}

private fun DrawScope.drawLeaf(
    base: Offset,
    tip: Offset,
    bulge: Float,
    color: Color,
) {
    val midX = (base.x + tip.x) * 0.5f
    val midY = (base.y + tip.y) * 0.5f
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len

    val path = Path().apply {
        moveTo(base.x, base.y)
        quadraticTo(midX + nx * bulge, midY + ny * bulge, tip.x, tip.y)
        quadraticTo(midX - nx * bulge, midY - ny * bulge, base.x, base.y)
        close()
    }
    drawPath(path = path, color = color)
    drawLine(
        color = Color.White.copy(alpha = 0.32f),
        start = base,
        end = Offset(base.x + dx * 0.78f, base.y + dy * 0.78f),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawDroplet(
    top: Offset,
    height: Float,
    width: Float,
    color: Color,
) {
    val bottomY = top.y + height
    val path = Path().apply {
        moveTo(top.x, top.y)
        cubicTo(
            top.x + width,
            top.y + height * 0.55f,
            top.x + width * 0.65f,
            bottomY,
            top.x,
            bottomY,
        )
        cubicTo(
            top.x - width * 0.65f,
            bottomY,
            top.x - width,
            top.y + height * 0.55f,
            top.x,
            top.y,
        )
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawStarSparkle(
    center: Offset,
    arm: Float,
    color: Color,
) {
    val path = Path().apply {
        moveTo(center.x, center.y - arm)
        quadraticTo(center.x, center.y, center.x + arm, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + arm)
        quadraticTo(center.x, center.y, center.x - arm, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - arm)
        close()
    }
    drawPath(path = path, color = color)
}

/**
 * Subtle organic botanical backdrop watermark for screen tops so surfaces never feel stark or clinical.
 */
@Composable
fun BotanicalScreenBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalLunaCycleColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
        ) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.periodSoft.copy(alpha = 0.55f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.18f),
                    radius = size.width * 0.65f,
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.88f, size.height * 0.18f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.fertileSoft.copy(alpha = 0.50f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.10f, size.height * 0.35f),
                    radius = size.width * 0.55f,
                ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.10f, size.height * 0.35f),
            )
        }
        content()
    }
}

/**
 * Tactile warm paper journal card with soft rounded pebble corners and fine linen border.
 */
@Composable
fun JournalPaperCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalLunaCycleColors.current.paperCard,
    borderColor: Color = LocalLunaCycleColors.current.paperBorder,
    cornerRadius: Dp = 24.dp,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier,
    ) {
        content()
    }
}

/**
 * Soft tactile pebble selection chip with an optional botanical/sensory icon badge.
 */
@Composable
fun PebbleChoiceTile(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val palette = LocalLunaCycleColors.current
    val bgColor = if (selected) {
        accentColor.copy(alpha = 0.15f)
    } else {
        palette.paperCard
    }
    val border = if (selected) {
        BorderStroke(1.5.dp, accentColor)
    } else {
        BorderStroke(1.dp, palette.paperBorder)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = border,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) accentColor.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Elegant section divider with small centered botanical ornament.
 */
@Composable
fun BotanicalSectionDivider(modifier: Modifier = Modifier) {
    val border = LocalLunaCycleColors.current.paperBorder
    val gold = LocalLunaCycleColors.current.botanicalGold
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(border),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(gold.copy(alpha = 0.7f)),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(border),
        )
    }
}
