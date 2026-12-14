package com.cookbookanything.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val STAMP_RAISED = 1.6f

/**
 * A rubber stamp on the page: capitals in a frame, a little askew, in the family red. [text] comes in
 * capitals from the strings, so Greek is written without accents. A [fresh] stamp is pressed on: it
 * comes down onto the page with a tap the hand can feel, then tells [onPressed] so it is inked once.
 */
@Composable
fun Stamp(text: String, modifier: Modifier = Modifier, tilt: Float = -4f, fresh: Boolean = false, onPressed: () -> Unit = {}) {
    val ink = MaterialTheme.colorScheme.primary
    val haptics = LocalHapticFeedback.current
    val press = remember { Animatable(if (fresh) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!fresh) return@LaunchedEffect
        haptics.performHapticFeedback(Touch.Done)
        press.animateTo(1f, PaperSpring)
        onPressed()
    }
    Text(
        text = text,
        color = ink,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
        maxLines = 1,
        modifier = modifier
            .graphicsLayer {
                val scale = STAMP_RAISED - (STAMP_RAISED - 1f) * press.value
                scaleX = scale
                scaleY = scale
                alpha = press.value.coerceIn(0f, 1f)
                rotationZ = tilt
            }
            .border(1.5.dp, ink, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

private val TabShape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)

/**
 * A divider tab of a cookbook: round at the top, square where it meets the page. The open section's
 * tab stands taller and is inked, so it is told apart by shape as well as by colour. Set a row of
 * them on a hairline: an ink rule cuts hard across the recipes that scroll under it.
 */
@Composable
fun IndexTab(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val height by animateDpAsState(if (selected) 40.dp else 34.dp, spring(dampingRatio = 0.75f, stiffness = 400f), label = "tab")
    // 48 dp to touch, of which the tab itself fills the lower part.
    Box(
        modifier = modifier
            .height(48.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .height(height)
                .clip(TabShape)
                .background(if (selected) scheme.onSurface else scheme.surfaceContainerHighest)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) scheme.surface else scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/**
 * What use leaves on a page of a cookbook that is cooked from: a folded corner after [DOG_EAR_AT]
 * cooks, the ring of a cup after [RING_AT], and a little dust on one nobody opened for a year.
 */
data class Wear(val dogEar: Boolean, val ring: Boolean, val dusty: Boolean)

private const val DOG_EAR_AT = 5
private const val RING_AT = 10
private const val DUSTY_AFTER_MS = 365L * 24 * 60 * 60 * 1000

/** [updatedAt] counts as a touch too: a recipe edited last month is not forgotten. */
fun wearOf(timesCooked: Int, lastCookedAt: Long?, updatedAt: Long, now: Long = System.currentTimeMillis()) = Wear(
    dogEar = timesCooked >= DOG_EAR_AT,
    ring = timesCooked >= RING_AT,
    dusty = now - maxOf(lastCookedAt ?: 0, updatedAt) > DUSTY_AFTER_MS,
)

private val CupStain = Color(0xFF8A5A2B)

/** Draws [wear] over the content: earned by cooking, never switched on, and it says nothing a screen reader needs. */
@Composable
fun Modifier.worn(wear: Wear, ear: Dp = 22.dp): Modifier {
    if (!wear.dogEar && !wear.ring && !wear.dusty) return this
    val page = MaterialTheme.colorScheme.background
    val underside = MaterialTheme.colorScheme.surfaceContainerHighest
    val edge = MaterialTheme.colorScheme.outline
    return drawWithContent {
        drawContent()
        if (wear.dusty) {
            // A veil and a few specks, the same ones each time.
            drawRect(page.copy(alpha = 0.3f))
            repeat(14) { speck ->
                val x = size.width * ((speck * 37 % 100) / 100f)
                val y = size.height * ((speck * 61 % 100) / 100f)
                drawCircle(edge.copy(alpha = 0.35f), radius = (1 + speck % 2).dp.toPx(), center = Offset(x, y))
            }
        }
        if (wear.ring) {
            // Not a whole circle: the cup never sat quite flat.
            val radius = minOf(size.minDimension * 0.22f, 26.dp.toPx())
            val corner = Offset(size.width * 0.12f, size.height - radius * 2 - size.height * 0.1f)
            drawArc(CupStain.copy(alpha = 0.4f), 25f, 300f, false, corner, Size(radius * 2, radius * 2), style = Stroke(radius * 0.14f, cap = StrokeCap.Round))
            drawArc(CupStain.copy(alpha = 0.18f), 60f, 200f, false, corner + Offset(radius * 0.12f, radius * 0.12f), Size(radius * 1.76f, radius * 1.76f), style = Stroke(radius * 0.08f))
        }
        if (wear.dogEar) {
            val fold = ear.toPx()
            // The corner is gone from the page, and lies folded over it.
            drawPath(Path().apply { moveTo(size.width - fold, 0f); lineTo(size.width, 0f); lineTo(size.width, fold); close() }, page)
            val flap = Path().apply { moveTo(size.width - fold, 0f); lineTo(size.width - fold, fold); lineTo(size.width, fold); close() }
            drawPath(flap, underside)
            drawPath(flap, edge.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
        }
    }
}
