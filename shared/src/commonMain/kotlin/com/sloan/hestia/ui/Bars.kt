package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sloan.hestia.TheaterState
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.gear.Key
import com.sloan.hestia.gear.Lights
import com.sloan.hestia.gear.Link
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.Picture
import com.sloan.hestia.gear.RECEIVER
import com.sloan.hestia.gear.Room
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.gear.pictureLabel
import com.sloan.hestia.gear.setLight
import com.sloan.hestia.picture
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

/** The lights worth a button on every page of the theater. The gaming area is in the same basement. */
private val EVERYDAY_LIGHTS = listOf(Lights.Theater, Lights.Gaming)

internal val TheaterState.mode: Mode?
    get() = when {
        entities.isEmpty() -> null
        entities[tv.remote]?.state != "on" -> Mode.Off
        tv != Tv.Theater -> Mode.Movie
        entities[RECEIVER]?.text("source") == "PlayStation 5" -> Mode.PlayStation
        entities[RECEIVER]?.text("source") == "TV Audio" -> Mode.Movie
        else -> null
    }

/** Writes a time the way a wall clock is read aloud, such as `9:05 PM`. */
internal fun clockText(time: LocalTime): String {
    val hour = (time.hour + 11) % 12 + 1
    return "$hour:${time.minute.toString().padStart(2, '0')} ${if (time.hour < 12) "AM" else "PM"}"
}

@Composable
internal fun rememberClock(): String {
    fun read() = clockText(Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).time)
    var text by remember { mutableStateOf(read()) }
    LaunchedEffect(Unit) {
        while (true) {
            text = read()
            delay(5.seconds)
        }
    }
    return text
}

/** The room, and in the theater its lights, the volume where it fits, and what's playing unless that fills the page. */
@Composable
internal fun TopBar(
    room: Room,
    goToRoom: (Room) -> Unit,
    state: TheaterState,
    viewModel: TheaterViewModel,
    volume: DialState,
    onScreen: OnScreen?,
    openPlaying: () -> Unit,
) {
    val upright = LocalSpace.current == Space.Upright
    val hasLamps = room == Room.Theater
    BoxWithConstraints {
        val showsClock = maxWidth >= if (onScreen == null) 860.dp else 1_000.dp
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(if (upright) 6.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showsClock) Heading(rememberClock(), 30.sp, Modifier.padding(start = 8.dp, end = 10.dp), maxLines = 1)
                if (hasLamps) {
                    EVERYDAY_LIGHTS.forEach { lights ->
                        val on = state.entities[lights.id]?.state == "on"
                        Lamp(lights.name, on) { viewModel.press(setLight(lights.id, !on)) }
                    }
                }
                if (!hasLamps) state.picture?.let { PictureMenu(it, viewModel::setPicture, named = true) }
                Box(Modifier.weight(1f)) { if (onScreen != null && !upright) PlayingPill(onScreen, openPlaying) }
                RoomMenu(room, goToRoom)
                if (!upright && hasLamps) state.picture?.let { PictureMenu(it, viewModel::setPicture, named = false) }
                if (!upright && room.tv != null) VolumePill(state, viewModel, volume)
            }
            if (onScreen != null && upright) PlayingPill(onScreen, openPlaying, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Lamp(name: String, on: Boolean, onClick: () -> Unit) = Pressable(
    onClick,
    Modifier.height(LocalSpace.current.bar).semantics { selected = on },
    lit = on,
    role = Role.Switch,
    label = if (on) "Turn off" else "Turn on",
) {
    Row(Modifier.padding(start = 12.dp, end = 16.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Glyph(Icons.Bulb, null, 22.dp)
        Label(name)
    }
}

/** A way back to what's playing from any other page. */
@Composable
private fun PlayingPill(onScreen: OnScreen, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Pressable(onClick, modifier.height(LocalSpace.current.bar), label = "Open") {
        Row(
            Modifier.fillMaxHeight().padding(start = 6.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            AsyncImage(
                onScreen.artUrl, null,
                Modifier.fillMaxHeight().width(72.dp).clip(CircleShape).background(Hearth.Raised),
                contentScale = ContentScale.Crop,
            )
            Column(Modifier.widthIn(max = 220.dp)) {
                Label(onScreen.title, size = 15.sp)
                Detail(onScreen.film?.timeLeft ?: onScreen.detail.orEmpty(), size = 13.sp)
            }
        }
    }

/** Which room this device is in. The rest of the app follows it. */
@Composable
internal fun RoomMenu(current: Room, onSelect: (Room) -> Unit) =
    PillMenu(current.name, Room.entries.map(Room::name), Icons.Door.takeIf { LocalSpace.current != Space.Upright }, "Change room") { onSelect(Room.valueOf(it)) }

/** How the screen shows its picture. It says which mode that is only when it is [named], where there is room for it. */
@Composable
internal fun PictureMenu(picture: Picture, onSelect: (String) -> Unit, named: Boolean) = if (named) {
    PillMenu(picture.mode, picture.choices, Icons.Picture, "Change the picture", onSelect)
} else {
    ChoiceMenu(picture.mode, picture.choices, onSelect) { open ->
        Pressable(open, Modifier.size(LocalSpace.current.bar), role = Role.DropdownList) { Glyph(Icons.Picture, "Picture, ${pictureLabel(picture.mode)}", 22.dp) }
    }
}

/** A pill that says which of [choices] is [current], and opens them all. */
@Composable
private fun PillMenu(current: String, choices: List<String>, icon: ImageVector?, label: String, onSelect: (String) -> Unit) =
    ChoiceMenu(current, choices, onSelect) { open ->
        Pressable(open, Modifier.height(LocalSpace.current.bar), role = Role.DropdownList, label = label) {
            Row(Modifier.padding(start = 16.dp, end = 14.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                icon?.let { Glyph(it, null, 22.dp) }
                Label(pictureLabel(current))
                Glyph(Icons.Down, null, 20.dp)
            }
        }
    }

@Composable
private fun ChoiceMenu(current: String, choices: List<String>, onSelect: (String) -> Unit, button: @Composable (open: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        button { open = true }
        Menu(open, { open = false }) {
            choices.forEach { choice ->
                MenuChoice(pictureLabel(choice), selected = choice == current) {
                    open = false
                    onSelect(choice)
                }
            }
        }
    }
}

/** Turning the theater off takes two taps, because it happens once a night. [button] opens the menu with the second. */
@Composable
internal fun TurnOff(turnOff: () -> Unit, modifier: Modifier = Modifier, button: @Composable (open: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        button { open = true }
        Menu(open, { open = false }) {
            MenuChoice("Turn everything off", selected = false) {
                open = false
                turnOff()
            }
        }
    }
}

@Composable
internal fun Menu(open: Boolean, onDismiss: () -> Unit, choices: @Composable () -> Unit) = DropdownMenu(
    open,
    onDismiss,
    shape = RoundedCornerShape(22.dp),
    containerColor = Hearth.SolidWell,
) { choices() }

@Composable
internal fun MenuChoice(label: String, selected: Boolean, onClick: () -> Unit) = DropdownMenuItem(
    text = {
        Text(
            label,
            color = if (selected) Hearth.Highlight else Hearth.Cream,
            fontSize = 18.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    },
    onClick = onClick,
    modifier = Modifier.height(56.dp).semantics { this.selected = selected },
    contentPadding = PaddingValues(horizontal = 20.dp),
)

/** The room's volume. Tapping the number mutes, and dragging it sideways turns the volume. */
@Composable
internal fun VolumePill(state: TheaterState, viewModel: TheaterViewModel, dial: DialState, modifier: Modifier = Modifier) {
    val muted = state.entities[state.tv.speaker]?.flag("is_volume_muted") == true
    Row(modifier.height(LocalSpace.current.bar).clip(CircleShape).background(Hearth.Well), verticalAlignment = Alignment.CenterVertically) {
        IconButton(Icons.Minus, "Volume down", { dial.moveTo(dial.shown - 1) })
        Row(
            (if (LocalSpace.current == Space.Upright) Modifier.weight(1f) else Modifier)
                .fillMaxHeight()
                .clickable(role = Role.Button, onClickLabel = if (muted) "Unmute" else "Mute") { viewModel.press(state.tv.setMuted(!muted)) }
                .turns(dial, "Volume", state.tv.maxVolume, travel = 320.dp),
            Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            Glyph(if (muted) Icons.Muted else Icons.Sound, null, 20.dp)
            Text(dial.shown.toString(), Modifier.width(34.dp), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
        IconButton(Icons.Plus, "Volume up", { dial.moveTo(dial.shown + 1) })
    }
}

private val Page.icon: ImageVector
    get() = when (this) {
        Page.Home -> Icons.Home
        Page.Movies -> Icons.Clap
        Page.Shows -> Icons.Tv
        Page.Anime -> Icons.Sparkle
        Page.YouTube -> Icons.Video
        Page.Seerr -> Icons.Plus
        Page.Remote -> Icons.Remote
        Page.Lights -> Icons.Bulb
    }

/** The [pages] this room has. */
@Composable
internal fun Dock(pages: List<Page>, current: Page, goTo: (Page) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val beside = maxWidth >= 860.dp
    Row(
        Modifier.fillMaxWidth().height(LocalSpace.current.bar + 12.dp).clip(CircleShape).background(Hearth.Well).padding(6.dp),
    ) {
        pages.forEach { page ->
            Pressable(
                { goTo(page) },
                Modifier.weight(1f).fillMaxHeight().semantics { selected = page == current },
                lit = page == current,
                rest = Color.Transparent,
                role = Role.Tab,
            ) {
                if (beside) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(page.icon, null, 23.dp)
                        Label(page.name, size = 16.sp)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Glyph(page.icon, null, 22.dp)
                        Text(page.name, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/** One line for what is happening or what went wrong. Takes no room when all is well. */
@Composable
internal fun Status(state: TheaterState, onDismiss: () -> Unit, signIn: SignInAgain) {
    val problem = state.local.problem
    val (text, action) = when {
        state.link == Link.TokenRejected -> "Home Assistant rejected this device. Tap to sign in again" to signIn.homeAssistant
        state.local.signedOut -> "Jellyfin signed this device out. Tap to sign in again" to signIn.jellyfin
        state.link == Link.Connecting -> "Connecting to Home Assistant" to null
        problem != null -> problem to onDismiss
        else -> (state.local.busyWith ?: return) to null
    }
    Label(
        text,
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Hearth.Well)
            .clickable(enabled = action != null) { action?.invoke() }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        size = 16.sp,
        maxLines = 2,
    )
}

/** Asks whether to end what's [playing] for something else, so a stray tap can't. Tapping anywhere else keeps it. */
@Composable
internal fun SwitchQuestion(playing: String, to: String, answer: (Boolean) -> Unit) = Box(
    Modifier.fillMaxSize().background(Hearth.SolidWell.copy(alpha = 0.7f)).clickable(null, null, onClickLabel = "Keep watching") { answer(false) },
    Alignment.Center,
) {
    Column(
        Modifier.padding(24.dp).widthIn(max = 460.dp).clip(RoundedCornerShape(30.dp)).background(Hearth.Raised)
            .pointerInput(Unit) { detectTapGestures {} }.padding(24.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        Heading("Switch to $to?", 26.sp, maxLines = 3)
        Detail("$playing will stop", maxLines = 2)
        FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp)) {
            PillButton("Switch", { answer(true) })
            PillButton("Keep watching", { answer(false) }, lit = false)
        }
    }
}

/** YouTube asks for a profile before the first video, and the projector's own remote may be across the room. */
@Composable
internal fun WhoIsWatching(press: (Key) -> Unit) = Row(
    Modifier.fillMaxWidth().clip(CircleShape).background(Hearth.Well).padding(horizontal = 12.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
        Label("Who's watching?")
        Detail("Pick a YouTube profile", size = 14.sp)
    }
    IconButton(Icons.Left, "Previous profile", { press(Key.Left) })
    IconButton(Icons.Right, "Next profile", { press(Key.Right) })
    IconButton(Icons.Check, "Choose profile", { press(Key.Ok) })
}
