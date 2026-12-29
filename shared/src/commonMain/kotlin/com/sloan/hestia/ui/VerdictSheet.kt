package com.sloan.hestia.ui

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.scoreText
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val STARS = 10
private const val HALVES = STARS * 2

/** Takes the household's score of [movie] in stars out of ten, starting from the one it had [before]. */
@Composable
internal fun VerdictSheet(movie: String, before: Double?, onSave: (Double) -> Unit, onDismiss: () -> Unit) = Sheet("Not now", onDismiss) {
    var score by remember { mutableStateOf(before) }
    Heading("Rate it", 26.sp)
    Detail(movie, maxLines = 2)
    Stars(score) { score = it }
    Label(score?.let { "${scoreText(it)} out of $STARS" } ?: "Tap or slide across the stars", size = 19.sp)
    Answers {
        score?.let { PillButton("Save", { onSave(it) }) }
        PillButton("Not now", onDismiss, lit = false)
    }
}

/** Ten stars filled up to [score], half a star at a time. A tap or a slide across them gives another. */
@Composable
private fun Stars(score: Double?, onChange: (Double) -> Unit) {
    val give by rememberUpdatedState { halves: Int -> onChange(halves.coerceIn(1, HALVES) / 2.0) }
    val empty = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier
            .padding(vertical = 6.dp)
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = "Stars"
                stateDescription = score?.let { "${scoreText(it)} out of $STARS" } ?: "None yet"
                progressBarRangeInfo = ProgressBarRangeInfo((score ?: 0.0).toFloat(), 0f..STARS.toFloat(), HALVES - 1)
                setProgress { target ->
                    give((target * 2).roundToInt())
                    true
                }
            }
            .pointerInput(Unit) { detectTapGestures { give(ceil(it.x / size.width * HALVES).toInt()) } }
            .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> give(ceil(change.position.x / size.width * HALVES).toInt()) } },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(STARS) { star ->
            val filled = ((score ?: 0.0) - star).coerceIn(0.0, 1.0).toFloat()
            Box(Modifier.weight(1f), Alignment.Center) {
                Icon(Icons.Star, null, Modifier.size(32.dp), empty)
                Icon(Icons.StarFull, null, Modifier.size(32.dp).drawWithContent { clipRect(right = size.width * filled) { this@drawWithContent.drawContent() } }, Hearth.Highlight)
            }
        }
    }
}
