package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.gear.ServiceCall
import com.sloan.hestia.gear.openLink
import com.sloan.hestia.gear.pressKey

private val PAD_SIZE = 440.dp

private class RemoteKey(val label: String, val icon: ImageVector, val call: ServiceCall)

private val Moves = listOf(
    RemoteKey("Back", Icons.Back, pressKey("BACK")),
    RemoteKey("TV home", Icons.Home, pressKey("HOME")),
    RemoteKey("Play or pause", Icons.PlayPause, pressKey("MEDIA_PLAY_PAUSE")),
)
private val Apps = listOf(
    RemoteKey("Jellyfin", Icons.Clap, openLink("theater://jellyfin")),
    RemoteKey("YouTube", Icons.Video, openLink("https://www.youtube.com")),
)

/** The projector's own remote, beside what's playing when something is. */
@Composable
internal fun RemotePage(onScreen: OnScreen?, viewModel: TheaterViewModel, turnOff: () -> Unit) =
    if (onScreen == null) IdleRemote(viewModel::press, turnOff) else PlayingRemote(onScreen, viewModel, turnOff)

@Composable
private fun PlayingRemote(onScreen: OnScreen, viewModel: TheaterViewModel, turnOff: () -> Unit) {
    val space = LocalSpace.current
    val keys = @Composable { modifier: Modifier ->
        Moves.take(2).forEach { KeyBlock(it, viewModel::press, modifier) }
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
private fun IdleRemote(press: (ServiceCall) -> Unit, turnOff: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
    val room = DpSize(maxWidth, maxHeight)
    val gap = LocalSpace.current.gap
    if (LocalSpace.current == Space.Upright) {
        Column(verticalArrangement = Arrangement.spacedBy(gap * 2), horizontalAlignment = Alignment.CenterHorizontally) {
            Pad(press, min(room.width - 32.dp, room.height - 208.dp).coerceIn(200.dp, PAD_SIZE))
            listOf(Moves, Apps).forEach { keys ->
                Row(Modifier.fillMaxWidth().height(84.dp), Arrangement.spacedBy(gap)) {
                    keys.forEach { KeyBlock(it, press, Modifier.weight(1f)) }
                    if (keys == Apps) OffBlock(turnOff, Modifier.weight(1f))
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
            listOf(Moves, null, Apps).forEach { keys ->
                if (keys == null) Pad(press, pad)
                else Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(gap)) {
                    keys.forEach { KeyBlock(it, press, Modifier.weight(1f)) }
                    if (keys == Apps) OffBlock(turnOff, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun KeyBlock(key: RemoteKey, press: (ServiceCall) -> Unit, modifier: Modifier) = Block(key.label, key.icon, modifier) { press(key.call) }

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

@Composable
private fun Pad(press: (ServiceCall) -> Unit, size: Dp, okLit: Boolean = true) =
    Box(Modifier.size(size).clip(CircleShape).background(Hearth.Well.copy(alpha = 0.35f)).border(3.dp, Hearth.Cream.copy(alpha = 0.35f), CircleShape).padding(size * 0.03f)) {
        listOf(
            Triple(Icons.Up, "Up", Alignment.TopCenter),
            Triple(Icons.Down, "Down", Alignment.BottomCenter),
            Triple(Icons.Left, "Left", Alignment.CenterStart),
            Triple(Icons.Right, "Right", Alignment.CenterEnd),
        ).forEach { (icon, label, place) ->
            Pressable({ press(pressKey("DPAD_${label.uppercase()}")) }, Modifier.align(place).size(size * 0.28f)) { Glyph(icon, label, size * 0.09f) }
        }
        Pressable({ press(pressKey("DPAD_CENTER")) }, Modifier.align(Alignment.Center).size(size * 0.32f), okLit, rest = Hearth.Raised) {
            Heading("OK", (size.value * 0.085f).sp)
        }
    }
