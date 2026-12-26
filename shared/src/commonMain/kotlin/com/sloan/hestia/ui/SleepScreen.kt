package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.gear.Entity
import com.sloan.hestia.library.Title
import kotlin.math.cos
import kotlin.math.sin

private const val ROWS = 3
private const val DRIFT_DP_PER_SECOND = 14f

/** Fills an idle screen with the fire while something plays, or lets the library drift by under the time. */
@Composable
internal fun SleepScreen(onScreen: OnScreen?, entities: Map<String, Entity>, library: List<Title>, viewModel: TheaterViewModel) =
    Box(Modifier.fillMaxSize().background(Color(0xFF0D0407))) {
        if (onScreen != null) {
            Box(Modifier.padding(LocalSpace.current.margin)) { MantelPage(onScreen, entities, viewModel) }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
        } else {
            Drift(library, viewModel::posterUrl)
            WanderingClock()
        }
    }

/** The time, never quite in the same place, so it can't burn into the screen. */
@Composable
private fun BoxScope.WanderingClock() {
    val seconds by rememberSeconds()
    val size = when (LocalSpace.current) {
        Space.Upright -> 68.sp
        Space.Sideways -> 84.sp
        Space.Roomy -> 136.sp
    }
    Box(
        Modifier
            .align(Alignment.Center)
            .graphicsLayer {
                translationX = sin(seconds / 47f) * 60.dp.toPx()
                translationY = cos(seconds / 71f) * 80.dp.toPx()
            }
            .background(Brush.radialGradient(0f to Color(0xD90D0407), 0.6f to Color(0x990D0407), 1f to Color.Transparent))
            .padding(horizontal = 90.dp, vertical = 70.dp),
    ) { Text(rememberClock(), color = Color(0xFFFFD7A8), fontSize = size, lineHeight = size, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
}

@Composable
private fun Drift(library: List<Title>, posterUrl: (String) -> String) {
    if (library.isEmpty()) return
    val shuffled = remember(library) { library.shuffled() }
    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp)) {
        repeat(ROWS) { row ->
            DriftingRow(shuffled, posterUrl, start = row * shuffled.size / ROWS, Modifier.weight(1f))
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF0D0407).copy(alpha = 0.58f)))
}

@Composable
private fun DriftingRow(titles: List<Title>, posterUrl: (String) -> String, start: Int, modifier: Modifier) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = start)
    val speed = with(LocalDensity.current) { DRIFT_DP_PER_SECOND.dp.toPx() }
    LaunchedEffect(list) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            list.scrollBy(speed * (now - last) / 1_000_000_000f)
            last = now
        }
    }
    LazyRow(modifier.fillMaxWidth(), list, horizontalArrangement = Arrangement.spacedBy(12.dp), userScrollEnabled = false) {
        items(Int.MAX_VALUE) { index ->
            AsyncImage(
                posterUrl(titles[index % titles.size].id),
                null,
                Modifier.fillMaxHeight().aspectRatio(2f / 3f).clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
