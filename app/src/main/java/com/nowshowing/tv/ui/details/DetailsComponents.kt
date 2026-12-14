package com.nowshowing.tv.ui.details

import com.nowshowing.tv.ui.common.NsActionButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import com.nowshowing.tv.ui.common.rememberReturnFocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nowshowing.tv.domain.source.SourceRegistry
import com.nowshowing.tv.ui.common.TvContentRow
import com.nowshowing.tv.ui.common.TvTopBar
import com.nowshowing.tv.ui.theme.*

@Composable
internal fun TagBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(SurfaceVariant)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = text, color = TextMuted, fontSize = 16.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun DetailActionButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPrimary: Boolean,
    isWatched: Boolean = false,
    onClick: () -> Unit
) {
    val (actionFocus, rememberAction) = rememberReturnFocusRequester(if (isPrimary) "details-action:play" else "details-action:$label")
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 150, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "detail_action_btn_scale"
    )

    val bg = when {
        isPrimary -> if (isFocused) NsAccent.copy(alpha = 0.9f) else NsAccent
        isFocused -> NsSurface2
        isWatched -> NsSurface2.copy(alpha = 0.8f)
        else -> NsSurface1
    }

    val contentColor = when {
        isPrimary || isFocused -> NsTextPrimary
        isWatched -> NsAccent
        else -> NsTextSecondary
    }

    Row(
        modifier = Modifier
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 10.dp else 0.dp,
                shape = RoundedCornerShape(NsShape.smallControlRadius),
                spotColor = NsFocusShadow
            )
            .clip(RoundedCornerShape(NsShape.smallControlRadius))
            .background(bg)
            .border(
                width = if (isFocused) 3.dp else 1.dp,
                color = if (isFocused) NsAccent else NsSeparator,
                shape = RoundedCornerShape(NsShape.smallControlRadius)
            )
            .focusRequester(actionFocus)
            .clickable(interactionSource = interactionSource, indication = null, onClick = { rememberAction(); onClick() })
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, color = contentColor, fontSize = 16.sp, fontWeight = if (isPrimary || isFocused) FontWeight.SemiBold else FontWeight.Medium)
    }
}

@Composable
internal fun SourceChip(
    source: com.nowshowing.tv.domain.source.VideoSource,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg = when {
        isFocused -> NsSurface2
        isSelected -> NsSurface2.copy(alpha = 0.8f)
        else -> NsSurface1
    }

    val textColor = when {
        isFocused || isSelected -> NsTextPrimary
        else -> NsTextSecondary
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(NsShape.smallControlRadius))
            .background(bg)
            .border(
                width = if (isFocused) 2.dp else if (isSelected) 1.5.dp else 1.dp,
                color = if (isFocused) NsAccent else if (isSelected) NsAccent.copy(alpha = 0.6f) else NsSeparator,
                shape = RoundedCornerShape(NsShape.smallControlRadius)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = source.name,
            color = textColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(6.dp))
        val tagText = if (source.isNativeCompatible) "NATIVE" else "EMBED"
        val tagColor = if (source.isNativeCompatible) NsAccent else Color(0xFFFF6B6B)
        Text(
            text = "[$tagText]",
            color = tagColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun SeasonPill(
    season: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = androidx.compose.animation.core.tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "season_pill_scale"
    )

    Box(
        modifier = Modifier
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 10.dp else 0.dp,
                shape = RoundedCornerShape(NsShape.smallControlRadius),
                spotColor = NsFocusShadow
            )
            .clip(RoundedCornerShape(NsShape.smallControlRadius))
            .background(if (isFocused) NsSurface2 else if (isSelected) NsSurface2.copy(alpha = 0.9f) else NsSurface1)
            .border(
                width = if (isFocused) 3.dp else if (isSelected) 1.5.dp else 1.dp,
                color = if (isFocused) NsAccent else if (isSelected) NsAccent.copy(alpha = 0.7f) else NsSeparator,
                shape = RoundedCornerShape(NsShape.smallControlRadius)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Text(
            text = "Season $season",
            color = if (isFocused) NsTextPrimary else if (isSelected) NsAccent else NsTextSecondary,
            fontSize = 16.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
internal fun EpisodeCard(
    episode: com.nowshowing.tv.data.model.OmdbEpisode,
    isSelected: Boolean,
    isWatched: Boolean,
    onClick: () -> Unit
) {
    val (episodeFocus, rememberEpisode) = rememberReturnFocusRequester("episode:${episode.imdbID}")
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFocused) 1.05f else 1.0f,
        animationSpec = androidx.compose.animation.core.tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "episode_card_scale"
    )

    Column(
        modifier = Modifier
            .width(220.dp)
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 10.dp else 0.dp,
                shape = RoundedCornerShape(NsShape.cardRadius),
                spotColor = NsFocusShadow
            )
            .clip(RoundedCornerShape(NsShape.cardRadius))
            .background(if (isFocused) NsSurface2 else NsSurface1)
            .border(
                width = if (isFocused) 3.dp else if (isSelected) 1.5.dp else 1.dp,
                color = if (isFocused) NsAccent else if (isSelected) NsAccent.copy(alpha = 0.6f) else NsSeparator,
                shape = RoundedCornerShape(NsShape.cardRadius)
            )
            .focusRequester(episodeFocus)
            .clickable(interactionSource = interactionSource, indication = null, onClick = { rememberEpisode(); onClick() })
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "EPISODE ${episode.episode}",
                    color = if (isFocused) NsAccent else NsTextSecondary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                if (isWatched) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Watched",
                        tint = NsAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            if (!episode.imdbRating.isNullOrBlank() && episode.imdbRating != "N/A") {
                Text(
                    text = "★ ${episode.imdbRating}",
                    color = AccentGold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = episode.title,
            color = if (isFocused) NsTextPrimary else NsTextPrimary.copy(alpha = 0.9f),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

