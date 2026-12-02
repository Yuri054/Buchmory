package com.buchmory.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * A vertical scroll wheel that snaps to one value, with the selected row highlighted.
 * [count] values are shown via [label]; [onSelected] receives the selected index.
 */
@Composable
fun WheelPicker(
    count: Int,
    initialIndex: Int,
    onSelected: (Int) -> Unit,
    label: (Int) -> String,
    modifier: Modifier = Modifier,
    visibleRows: Int = 5,
) {
    val rowHeight = 48.dp
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex.coerceIn(0, (count - 1).coerceAtLeast(0)))
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val scope = rememberCoroutineScope()
    val selected by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index ?: initialIndex
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { selected }.distinctUntilChanged().collect(onSelected)
    }

    Box(modifier.height(rowHeight * visibleRows), contentAlignment = Alignment.Center) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().height(rowHeight),
        ) {}
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = rowHeight * (visibleRows / 2)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(count) { index ->
                val distance = abs(index - selected)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .clickable { scope.launch { state.animateScrollToItem(index) } }
                        .graphicsLayer {
                            alpha = when (distance) { 0 -> 1f; 1 -> 0.7f; else -> 0.4f }
                            val scale = if (distance == 0) 1f else 0.88f
                            scaleX = scale
                            scaleY = scale
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(index),
                        style = if (distance == 0) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        color = if (distance == 0) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
