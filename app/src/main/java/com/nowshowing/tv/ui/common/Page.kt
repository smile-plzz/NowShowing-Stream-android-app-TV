package com.nowshowing.tv.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nowshowing.tv.R
import com.nowshowing.tv.ui.theme.NsSpacing
import com.nowshowing.tv.ui.theme.NsTextPrimary
import com.nowshowing.tv.ui.theme.NsTextSecondary
import com.nowshowing.tv.ui.theme.NsTypography

/** The heading of a section: its name, and a short fact about it on the right. */
@Composable
fun PageHeader(title: String, note: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = NsSpacing.pageMargin, end = NsSpacing.pageMargin, top = NsSpacing.safeMarginVertical),
        horizontalArrangement = Arrangement.spacedBy(NsSpacing.lg), verticalAlignment = Alignment.Bottom
    ) {
        Text(title, Modifier.weight(1f), style = NsTypography.Title, color = NsTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        note?.let { Text(it, style = NsTypography.Micro, color = NsTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}

/** The heading of a row or group within a page. */
@Composable
fun SectionHeading(title: String, modifier: Modifier = Modifier.padding(horizontal = NsSpacing.pageMargin)) =
    Text(title, modifier, style = NsTypography.Headline, color = NsTextPrimary, maxLines = 1)

/** Holds the shape of a poster grid while its titles load, so nothing jumps when they arrive. */
@Composable
fun PosterGridPlaceholder(contentPadding: PaddingValues = PaddingValues(horizontal = NsSpacing.pageMargin, vertical = 12.dp)) {
    LazyVerticalGrid(
        GridCells.Adaptive(145.dp), Modifier.fillMaxSize(), contentPadding = contentPadding, userScrollEnabled = false,
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(10) { ShimmerBox(Modifier.padding(4.dp).height(218.dp)) }
    }
}

/** Holds the shape of a title page while it loads. */
@Composable
fun TitlePagePlaceholder() {
    Row(
        Modifier.fillMaxWidth().height(380.dp).padding(horizontal = NsSpacing.pageMargin, vertical = 20.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        ShimmerBox(Modifier.width(180.dp).height(270.dp))
        Spacer(Modifier.width(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf<Pair<Dp, Dp>>(320.dp to 38.dp, 420.dp to 26.dp, 520.dp to 72.dp, 380.dp to 48.dp)
                .forEach { (width, height) -> ShimmerBox(Modifier.width(width).height(height)) }
        }
    }
}

/** Picks a release year from the current one back to 1888, the year of the first film. */
@Composable
internal fun YearPanel(selected: Int?, onDismiss: () -> Unit, onApply: (Int?) -> Unit) {
    val any = stringResource(R.string.filter_any)
    val years = listOf<Int?>(null) + (java.time.Year.now().value downTo 1888)
    SidePanel(stringResource(R.string.filter_title_year), onDismiss, years.map { year ->
        PanelChoice(year?.toString() ?: any, selected = year == selected) { onApply(year) }
    })
}
