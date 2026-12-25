package com.nowshowing.tv.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowshowing.tv.ui.common.CardShape
import com.nowshowing.tv.ui.common.focusSurface
import com.nowshowing.tv.ui.common.rememberReturnFocusRequester
import com.nowshowing.tv.ui.common.returnFocus
import com.nowshowing.tv.ui.theme.*

@Composable
internal fun TagBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(NsSurface2)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = text, color = NsTextTertiary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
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

    Column(
        modifier = Modifier
            .width(220.dp)
            .focusSurface(isFocused, CardShape, edge = if (isSelected) NsAccent.copy(alpha = 0.7f) else NsSeparator)
            .returnFocus(episodeFocus)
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
                    color = NsRatingStar,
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

