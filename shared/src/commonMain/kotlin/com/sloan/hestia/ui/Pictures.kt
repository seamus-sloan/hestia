package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sloan.hestia.library.Title
import kotlin.time.Duration

/** A picture cropped to fill, with anything in [over] on top of it. */
@Composable
internal fun Art(
    url: String?,
    modifier: Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    label: String? = null,
    over: @Composable BoxScope.() -> Unit = {},
) = Box(modifier.clip(shape).background(Hearth.Raised)) {
    AsyncImage(url, label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    over()
}

/** A title's poster. Its name shows until the picture arrives. */
@Composable
internal fun Poster(
    name: String,
    url: String?,
    modifier: Modifier = Modifier,
    badge: String? = null,
    watched: Boolean = false,
    onHold: (() -> Unit)? = null,
    onClick: () -> Unit,
) = Box(
    modifier
        .aspectRatio(2f / 3f)
        .clip(RoundedCornerShape(16.dp))
        .background(Hearth.Raised)
        .combinedClickable(role = Role.Button, onLongClickLabel = "More", onLongClick = onHold, onClick = onClick),
) {
    Text(name, Modifier.align(Alignment.Center).padding(12.dp), fontSize = 15.sp, textAlign = TextAlign.Center)
    AsyncImage(url, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    badge?.let {
        Text(
            it,
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp).clip(CircleShape).background(Hearth.SolidWell)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            color = Hearth.Cream,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
    if (watched) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp).clip(CircleShape).background(Hearth.SolidWell), Alignment.Center) {
        Glyph(Icons.Check, "Watched", 16.dp)
    }
}

/** Marks what has an id as watched, or as not. */
internal val LocalMarkWatched = staticCompositionLocalOf<(String, Boolean) -> Unit> { { _, _ -> } }

/** Lets a hold on [content] mark the title or episode with [id] as watched, or undo that. */
@Composable
internal fun HoldToMark(id: String, watched: Boolean, content: @Composable (onHold: () -> Unit) -> Unit) {
    val mark = LocalMarkWatched.current
    MenuButton(content) { close ->
        MenuChoice(if (watched) "Mark as not watched" else "Mark as watched", selected = false) {
            close()
            mark(id, !watched)
        }
    }
}

/** The poster of something in the library. */
@Composable
internal fun TitlePoster(title: Title, url: String?, modifier: Modifier = Modifier, onClick: () -> Unit) =
    HoldToMark(title.id, title.watched) { Poster(title.name, url, modifier, watched = title.watched, onHold = it, onClick = onClick) }

/** Lets a scrolling list melt away at its top and bottom instead of being cut off. */
internal fun Modifier.melting() = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
    drawContent()
    val edge = 14.dp.toPx() / size.height
    drawRect(
        Brush.verticalGradient(0f to Color.Transparent, edge to Color.Black, 1f - edge to Color.Black, 1f to Color.Transparent),
        blendMode = BlendMode.DstIn,
    )
}

internal fun runtime(length: Duration) = length.toComponents { hours, minutes, _, _ ->
    if (hours > 0) "$hours h $minutes min" else "$minutes min"
}
