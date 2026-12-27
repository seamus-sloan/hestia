package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.gear.App
import com.sloan.hestia.gear.Key
import kotlin.math.abs

private val PAD_SIZE = 440.dp

/** How far a finger goes before it is a swipe, far enough that a wobbly tap stays a tap. */
private val SWIPE = 32.dp

private class RemoteKey(val label: String, val icon: ImageVector, val press: () -> Unit)

private fun moves(viewModel: TheaterViewModel) = listOf(
    RemoteKey("Back", Icons.Back) { viewModel.press(Key.Back) },
    RemoteKey("TV home", Icons.Home) { viewModel.press(Key.Home) },
    RemoteKey("Play or pause", Icons.PlayPause) { viewModel.press(Key.PlayPause) },
)

private fun apps(viewModel: TheaterViewModel) = listOf(
    RemoteKey("Jellyfin", Icons.Clap) { viewModel.open(App.Jellyfin) },
    RemoteKey("YouTube", Icons.Video) { viewModel.open(App.YouTube) },
)

/** The screen's own remote, beside what's playing when something is. */
@Composable
internal fun RemotePage(onScreen: OnScreen?, viewModel: TheaterViewModel, turnOff: () -> Unit) =
    if (onScreen == null) IdleRemote(viewModel, turnOff) else PlayingRemote(onScreen, viewModel, turnOff)

@Composable
private fun PlayingRemote(onScreen: OnScreen, viewModel: TheaterViewModel, turnOff: () -> Unit) {
    val space = LocalSpace.current
    val keys = @Composable { modifier: Modifier ->
        moves(viewModel).take(2).forEach { KeyBlock(it, modifier) }
        OffBlock(turnOff, modifier)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val room = DpSize(maxWidth, maxHeight)
        when (space) {
            Space.Upright -> Column(Modifier.fillMaxSize(), Arrangement.spacedBy(space.gap), Alignment.CenterHorizontally) {
                Player(onScreen, viewModel, Modifier.fillMaxWidth())
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                    Pad(viewModel::press, min(min(maxWidth, maxHeight), 320.dp), okLit = false)
                }
                Row(Modifier.fillMaxWidth().height(64.dp), Arrangement.spacedBy(space.gap)) { keys(Modifier.weight(1f)) }
            }
            Space.Sideways -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
                Player(onScreen, viewModel, Modifier.weight(1f).fillMaxHeight())
                Pad(viewModel::press, min(room.height, PAD_SIZE), okLit = false)
                Column(Modifier.width(92.dp).fillMaxHeight(), Arrangement.spacedBy(space.gap)) { keys(Modifier.weight(1f)) }
            }
            Space.Roomy -> Row(Modifier.fillMaxSize(), Arrangement.spacedBy(56.dp), Alignment.CenterVertically) {
                Player(onScreen, viewModel, Modifier.weight(1f).fillMaxHeight())
                val pad = min(min(room.height - 104.dp, room.width * 0.34f), PAD_SIZE)
                Column(Modifier.width(pad), Arrangement.spacedBy(20.dp)) {
                    Pad(viewModel::press, pad, okLit = false)
                    Row(Modifier.fillMaxWidth().height(84.dp), Arrangement.spacedBy(space.gap)) { keys(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** A pad with keys either side of it, or under it on a phone held upright. */
@Composable
private fun IdleRemote(viewModel: TheaterViewModel, turnOff: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
    val room = DpSize(maxWidth, maxHeight)
    val gap = LocalSpace.current.gap
    val moves = moves(viewModel)
    val apps = apps(viewModel)
    if (LocalSpace.current == Space.Upright) {
        Column(verticalArrangement = Arrangement.spacedBy(gap * 2), horizontalAlignment = Alignment.CenterHorizontally) {
            Pad(viewModel::press, min(room.width - 32.dp, room.height - 208.dp).coerceIn(200.dp, PAD_SIZE))
            listOf(moves, apps).forEach { keys ->
                Row(Modifier.fillMaxWidth().height(84.dp), Arrangement.spacedBy(gap)) {
                    keys.forEach { KeyBlock(it, Modifier.weight(1f)) }
                    if (keys === apps) OffBlock(turnOff, Modifier.weight(1f))
                }
            }
        }
    } else {
        val pad = min(room.height, PAD_SIZE)
        Row(
            Modifier.height(pad).padding(horizontal = 32.dp),
            Arrangement.spacedBy(gap * 3),
            Alignment.CenterVertically,
        ) {
            listOf(moves, null, apps).forEach { keys ->
                if (keys == null) Pad(viewModel::press, pad)
                else Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(gap)) {
                    keys.forEach { KeyBlock(it, Modifier.weight(1f)) }
                    if (keys === apps) OffBlock(turnOff, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun KeyBlock(key: RemoteKey, modifier: Modifier) = Block(key.label, key.icon, modifier, key.press)

@Composable
private fun OffBlock(turnOff: () -> Unit, modifier: Modifier) =
    TurnOff(turnOff, modifier) { open -> Block("Turn off", Icons.Power, Modifier, open) }

@Composable
private fun Block(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) =
    Pressable(onClick, modifier.fillMaxSize(), shape = RoundedCornerShape(28.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Glyph(icon, null, 28.dp)
            Text(
                label,
                Modifier.padding(horizontal = 6.dp),
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 17.sp),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }

/** Calls [press] once per swipe, with the way it went. */
private fun Modifier.onSwipe(press: (Key) -> Unit) = pointerInput(press) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        while (true) {
            val finger = awaitPointerEvent().changes.firstOrNull { it.id == down.id && it.pressed } ?: break
            val (x, y) = finger.position - down.position
            if (maxOf(abs(x), abs(y)) < SWIPE.toPx()) continue
            finger.consume()
            press(if (abs(x) > abs(y)) (if (x > 0) Key.Right else Key.Left) else (if (y > 0) Key.Down else Key.Up))
            break
        }
    }
}

/** Arrows around OK. A swipe anywhere on it moves too, so nobody has to look down to aim. */
@Composable
internal fun Pad(press: (Key) -> Unit, size: Dp, okLit: Boolean = true) =
    Box(Modifier.size(size).clip(CircleShape).onSwipe(press).background(Hearth.Well.copy(alpha = 0.35f)).border(3.dp, Hearth.Cream.copy(alpha = 0.35f), CircleShape).padding(size * 0.03f)) {
        listOf(
            Triple(Icons.Up, Key.Up, Alignment.TopCenter),
            Triple(Icons.Down, Key.Down, Alignment.BottomCenter),
            Triple(Icons.Left, Key.Left, Alignment.CenterStart),
            Triple(Icons.Right, Key.Right, Alignment.CenterEnd),
        ).forEach { (icon, key, place) ->
            Pressable({ press(key) }, Modifier.align(place).size(size * 0.28f)) { Glyph(icon, key.name, size * 0.09f) }
        }
        Pressable({ press(Key.Ok) }, Modifier.align(Alignment.Center).size(size * 0.32f), okLit, rest = Hearth.Raised) {
            Heading("OK", (size.value * 0.085f).sp)
        }
    }
