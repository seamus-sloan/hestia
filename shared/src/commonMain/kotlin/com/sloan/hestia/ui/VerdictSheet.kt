package com.sloan.hestia.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.Verdict
import com.sloan.hestia.score
import com.sloan.hestia.scoreText
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private const val COUNT_FROM = 3

/** Scores go up in halves. */
private const val HALVES = 20
private const val MIDDLE = 5.0

/** Counts everyone down to say their score of the movie out loud, then takes the scores. [before] is what they gave it earlier. */
@Composable
internal fun VerdictSheet(movie: String, raters: List<String>, before: Verdict?, onSave: (Verdict) -> Unit, onDismiss: () -> Unit) = Sheet("Not now", onDismiss) {
    var count by remember { mutableStateOf(if (before == null) null else 0) }
    var verdict by remember { mutableStateOf(before.orEmpty()) }
    LaunchedEffect(count) {
        val left = count ?: return@LaunchedEffect
        if (left == 0) return@LaunchedEffect
        delay(1.seconds)
        count = left - 1
    }
    when (val left = count) {
        null -> {
            Heading("How was $movie?", 26.sp, maxLines = 3)
            Detail("Pick your scores, then say them together", maxLines = 2)
            Answers {
                PillButton("3, 2, 1", { count = COUNT_FROM }, Icons.Star)
                PillButton("Not now", onDismiss, lit = false)
            }
        }
        0 -> {
            Heading(if (before == null) "Say it!" else movie, 26.sp)
            raters.forEach { who -> Score(who, verdict[who]) { verdict = verdict + (who to it) } }
            if (verdict.isEmpty()) Detail("Slide to what you said")
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Detail("Together", size = 19.sp)
                Heading(verdict.score, 34.sp)
            }
            Answers {
                if (verdict.isNotEmpty()) PillButton("Save", { onSave(verdict) })
                PillButton("Not now", onDismiss, lit = false)
            }
        }
        else -> Text(
            left.toString(),
            Modifier.fillMaxWidth(),
            color = Hearth.Highlight,
            fontSize = 150.sp,
            lineHeight = 160.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Score(who: String, score: Double?, onChange: (Double) -> Unit) = Row(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    val dial = rememberDialState(((score ?: MIDDLE) * 2).roundToInt(), HALVES) { onChange(it / 2.0) }
    Label(who, Modifier.width(84.dp), size = 19.sp)
    Slider("$who's score", dial, HALVES, Modifier.weight(1f))
    Label(score?.let(::scoreText) ?: "-", Modifier.width(40.dp), size = 22.sp)
}
