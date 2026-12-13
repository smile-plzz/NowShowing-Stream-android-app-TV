package com.nowshowing.tv.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowshowing.tv.ui.theme.*

/** Shared action button (moved out of ui/player so screens do not depend on the player package). */
@Composable
fun NsActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    isAccent: Boolean = false,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFocused && enabled) 1.04f else 1.0f,
        animationSpec = androidx.compose.animation.core.tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "action_btn_scale"
    )

    val bg = when {
        !enabled -> SurfaceDark.copy(alpha = 0.5f)
        isFocused -> if (isAccent) AccentCyan else SurfaceVariant
        isAccent -> AccentCyan.copy(alpha = 0.25f)
        else -> SurfaceDark
    }

    val textColor = when {
        !enabled -> TextMuted
        isFocused -> TextPrimary
        isAccent -> AccentCyan
        else -> TextPrimary
    }

    Row(
        modifier = modifier
            .scale(scale)
            .heightIn(min = 48.dp)
            .shadow(
                elevation = if (isFocused && enabled) 10.dp else 0.dp,
                shape = RoundedCornerShape(10.dp),
                spotColor = NsFocusShadow
            )
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(
                width = if (isFocused && enabled) 3.dp else 1.dp,
                color = if (isFocused && enabled) FocusBorder else if (isAccent) AccentCyan.copy(alpha = 0.4f) else CardBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = enabled, interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
