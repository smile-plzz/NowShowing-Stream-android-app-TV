package com.nowshowing.tv.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nowshowing.tv.ui.theme.*

val ControlShape = RoundedCornerShape(NsShape.smallControlRadius)
val CardShape = RoundedCornerShape(NsShape.cardRadius)

/**
 * The one look of anything focusable: a filled shape that lifts slightly and gains a clear ring. Everything is
 * drawn from one animated number, so moving focus does not lay anything out again.
 */
@Composable
fun Modifier.focusSurface(
    focused: Boolean,
    shape: Shape = ControlShape,
    fill: Color = NsSurface1,
    focusedFill: Color = NsSurface2,
    edge: Color = NsSeparator,
    ring: Color = NsAccent,
    scale: Float = NsMotion.CONTROL_FOCUS_SCALE
): Modifier {
    val amount = animateFloatAsState(if (focused) 1f else 0f, NsMotion.quick(), label = "focus")
    return graphicsLayer {
        val size = 1f + (scale - 1f) * amount.value
        scaleX = size
        scaleY = size
        this.shape = shape
        clip = true
    }.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        // Clipped to the shape, so the inner half of each stroke shows.
        val edgeStroke = Stroke(2.dp.toPx())
        val ringStroke = Stroke(6.dp.toPx())
        onDrawWithContent {
            drawRect(lerp(fill, focusedFill, amount.value))
            drawContent()
            drawOutline(outline, edge, style = edgeStroke)
            if (amount.value > 0f) drawOutline(outline, ring, alpha = amount.value, style = ringStroke)
        }
    }
}

/** A choice within a set: filters, seasons, moods, recent searches. */
@Composable
fun NsChip(
    label: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    leading: String? = null,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier
            .heightIn(min = 44.dp)
            .focusSurface(focused, fill = if (selected) NsSurface2 else NsSurface1,
                edge = if (selected) NsAccent.copy(alpha = 0.7f) else NsSeparator)
            .semantics { this.selected = selected }
            .clickable(interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        leading?.let { Text(it, style = NsTypography.Body) }
        Text(label, style = NsTypography.Micro, fontWeight = FontWeight.SemiBold, maxLines = 1,
            color = if (focused || selected) NsTextPrimary else NsTextSecondary)
    }
}

/** The app's button. [isPrimary] is for the one main action on a page; [isAccent] marks the current choice. */
@Composable
fun NsActionButton(
    label: String,
    icon: ImageVector?,
    isAccent: Boolean = false,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPrimary: Boolean = false,
    isDestructive: Boolean = false,
    focusKey: String? = null,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val returning = focusKey?.let { rememberReturnFocusRequester(it) }
    val content = when {
        !enabled -> NsTextTertiary
        focused || isPrimary -> NsTextPrimary
        isDestructive -> NsDestructive
        isAccent -> NsAccent
        else -> NsTextPrimary
    }
    Row(
        modifier
            .heightIn(min = 48.dp)
            .focusSurface(
                focused,
                fill = when {
                    !enabled -> NsSurface1.copy(alpha = 0.5f)
                    isPrimary -> NsAccent
                    isAccent -> NsAccent.copy(alpha = 0.2f)
                    else -> NsSurface1
                },
                focusedFill = if (isPrimary) NsAccent else NsSurface2,
                edge = if (isAccent) NsAccent.copy(alpha = 0.4f) else NsSeparator,
                // An accent ring would disappear against an accent fill.
                ring = if (isPrimary) NsTextPrimary else if (isDestructive) NsDestructive else NsAccent
            )
            .then(if (returning == null) Modifier else Modifier.returnFocus(returning.first))
            .then(if (enabled) Modifier else Modifier.semantics { disabled() })
            // A button that turns busy when pressed keeps focus; otherwise focus would jump to the rail.
            .clickable(interaction, indication = null, enabled = enabled || focused) {
                if (enabled) { returning?.second?.invoke(); onClick() }
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        icon?.let { Icon(it, null, Modifier.size(18.dp), tint = content) }
        Text(label, style = NsTypography.Micro, color = content, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
