package com.nowshowing.tv.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nowshowing.tv.ui.theme.*

/**
 * 1. NsPosterCard: 2:3 stable aspect ratio, flat Surface 1 placeholder,
 * calm focus ring (3dp NsAccent) with subtle 1.06x scale and soft shadow.
 */
@Composable
fun NsPosterCard(
    title: String,
    posterUrl: String,
    year: String = "",
    rating: String = "",
    badge: String? = null,
    progressFraction: Float? = null,
    width: Dp = 150.dp,
    height: Dp = 225.dp,
    focusKey: String = "$title:$posterUrl",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onContextAction: (() -> Unit)? = null
) {
    val (returnRequester, rememberSelection) = rememberReturnFocusRequester(focusKey)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Column(
        modifier = modifier
            .width(width)
            .focusScale(isFocused, NsMotion.CARD_FOCUS_SCALE)
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .focusSurface(isFocused, CardShape, scale = 1f)
                .semantics { contentDescription = listOf(title, year, badge.orEmpty()).filter { it.isNotBlank() }.joinToString(", ") }
                .returnFocus(returnRequester)
                .then(if (onContextAction == null) Modifier else Modifier.tvKeys {
                    if (it == TvKey.Menu || it == TvKey.LongSelect) { onContextAction(); true } else false
                })
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = { rememberSelection(); onClick() }
                )
        ) {
            var artworkFailed by remember(posterUrl) { mutableStateOf(false) }
            val isMissing = artworkFailed || posterUrl.isBlank() || posterUrl == "N/A"

            if (isMissing) {
                // Flat Surface 1 placeholder, no heavy CPU shimmer
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = NsTextTertiary,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "No Poster",
                        style = NsTypography.Micro,
                        color = NsTextTertiary
                    )
                }
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(posterUrl)
                        .size(300, 450)
                        .crossfade(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onError = { artworkFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Subtle dark bottom gradient on focus for title readability
            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, NsBackground.copy(alpha = 0.92f))
                            )
                        )
                )
            }

            if (progressFraction != null && progressFraction > 0f) {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier.fillMaxWidth().height(4.dp).align(Alignment.BottomCenter),
                    color = NsAccent,
                    trackColor = NsSurface2
                )
            }

            if (!badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(NsShape.smallControlRadius))
                        .background(NsSurface2.copy(alpha = 0.90f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badge,
                        style = NsTypography.Micro,
                        color = NsTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Caption below poster
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = NsTypography.Micro,
            color = if (isFocused) NsTextPrimary else NsTextSecondary,
            fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (year.isNotBlank() || rating.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (year.isNotBlank()) {
                    Text(text = year, style = NsTypography.Micro, color = NsTextTertiary, fontSize = 16.sp, maxLines = 1)
                }
                if (year.isNotBlank() && rating.isNotBlank()) {
                    Text(text = " \u2022 ", style = NsTypography.Micro, color = NsTextTertiary, fontSize = 16.sp)
                }
                if (rating.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Rating",
                        tint = NsRatingStar,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(text = rating, style = NsTypography.Micro, color = NsRatingStar, fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

/** Quiet placeholders avoid an animation clock for every poster on low-powered TVs. */
@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(NsSurface2)
            .border(1.dp, NsSeparator, RoundedCornerShape(12.dp))
    )
}

/**
 * One truthful sentence, one clear recovery action.
 */
@Composable
fun NsStateMessage(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector = Icons.Default.Info,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(NsSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isError) NsDestructive else NsTextTertiary,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(NsSpacing.sm))
        Text(
            text = title,
            style = NsTypography.Title,
            color = NsTextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(NsSpacing.xs))
        Text(
            text = message,
            style = NsTypography.Body,
            color = NsTextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 500.dp)
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(NsSpacing.md))
            NsActionButton(actionLabel, null, isPrimary = true, onClick = onAction)
        }
    }
}

/**
 * Non-intrusive bottom notification, auto-dismissing, never steals focus.
 */
@Composable
fun NsToast(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = NsSpacing.xl),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(NsShape.cardRadius))
                .background(NsSurface2.copy(alpha = 0.95f))
                .border(1.dp, NsSeparator, RoundedCornerShape(NsShape.cardRadius))
                .padding(horizontal = NsSpacing.md, vertical = NsSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NsSpacing.sm)
        ) {
            Text(
                text = message,
                style = NsTypography.Body,
                color = NsTextPrimary
            )
            if (actionLabel != null && onAction != null) {
                Text(
                    text = actionLabel,
                    style = NsTypography.Body,
                    color = NsAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onAction)
                )
            }
        }
    }
}

