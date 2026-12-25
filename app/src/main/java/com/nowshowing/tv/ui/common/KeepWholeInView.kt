package com.nowshowing.tv.ui.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.toSize

/**
 * TV lists scroll a focused element to the upper third of the screen. For a button inside a tall header that
 * would push the header's own title off the top, so this asks the list to show all of the header instead.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.keepWholeInView(): Modifier = composed {
    val responder = remember { WholeInView() }
    onSizeChanged { responder.size = it.toSize() }.bringIntoViewResponder(responder)
}

@OptIn(ExperimentalFoundationApi::class)
private class WholeInView : BringIntoViewResponder {
    var size = Size.Zero
    override fun calculateRectForParent(localRect: Rect) = Rect(androidx.compose.ui.geometry.Offset.Zero, size)
    override suspend fun bringChildIntoView(localRect: () -> Rect?) = Unit
}
