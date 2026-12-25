package com.nowshowing.tv.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.unit.dp
import com.nowshowing.tv.data.model.OmdbTitleDetail

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun TvContentRow(
    title: String,
    items: List<OmdbTitleDetail>,
    onItemClick: (OmdbTitleDetail) -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false
) {
    if (items.isEmpty() && !isLoading) return

    val listState = rememberLazyListState()
    val actions = LocalTitleActions.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        SectionHeading(title)
        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth().focusRestorer()
        ) {
            if (items.isEmpty() && isLoading) {
                items(6) { ShimmerBox(Modifier.width(150.dp).height(270.dp)) }
            }
            items(items, key = { it.imdbID }) { movie ->
                NsPosterCard(
                    focusKey = FocusKey.of(title, movie.imdbID),
                    title = movie.title,
                    posterUrl = if (movie.poster != "N/A") movie.poster ?: "" else "",
                    year = movie.year,
                    rating = if (movie.imdbRating != "N/A") movie.imdbRating ?: "" else "",
                    onClick = { onItemClick(movie) },
                    onContextAction = { actions(TitleRef(movie.imdbID, movie.title, movie.year, if (movie.type == "series") "series" else "movie", movie.poster?.takeIf { it != "N/A" }.orEmpty())) }
                )
            }
        }
    }
}
