package com.sloan.hestia.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sloan.hestia.TheaterState
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.brightness
import com.sloan.hestia.gear.Brightness
import com.sloan.hestia.gear.Key
import com.sloan.hestia.gear.Lights
import com.sloan.hestia.gear.Link
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.RECEIVER
import com.sloan.hestia.gear.Room
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.gear.pictureLabel
import com.sloan.hestia.gear.setLight
import com.sloan.hestia.gear.setProjectorBrightness
import com.sloan.hestia.picture
import kotlin.math.roundToInt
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

/** Whether the bars above a wall of posters are out of its way. A scroll down the wall tucks them away, and a scroll back up returns them. */
internal class Tuck : NestedScrollConnection {
    var away by mutableStateOf(false)

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed.y < 0) away = true else if (consumed.y > 0 || available.y > 0) away = false
        return Offset.Zero
    }
}

/** Holds a bar and the [gap] below it, and slides both up and out of sight while [tuck] says so. */
@Composable
internal fun Tucked(tuck: Tuck, gap: Dp, bar: @Composable BoxScope.() -> Unit) {
    val away by animateFloatAsState(if (tuck.away) 1f else 0f, label = "tuck")
    Box(
        Modifier.clipToBounds().layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val full = placeable.height + gap.roundToPx()
            val shown = (full * (1 - away)).roundToInt()
            layout(placeable.width, shown) { placeable.place(0, shown - full) }
        },
        content = bar,
    )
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
    notice: Notice?,
    openPlaying: () -> Unit,
) {
    BoxWithConstraints {
        val showsClock = maxWidth >= if (onScreen == null) 860.dp else 1_000.dp
        // A phone's bar has no spare room, so its lamps make way for a notice.
        val lampsFit = notice == null || maxWidth >= 860.dp
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showsClock) Heading(rememberClock(), 30.sp, Modifier.padding(start = 8.dp, end = 10.dp), maxLines = 1)
            if (room == Room.Theater && lampsFit) {
                EVERYDAY_LIGHTS.forEach { lights ->
                    val on = state.entities[lights.id]?.state == "on"
                    Lamp(lights.name, on) { viewModel.press(setLight(lights.id, !on)) }
                }
            }
            Box(Modifier.weight(1f)) { if (notice != null) NoticePill(notice) else if (onScreen != null) PlayingPill(onScreen, openPlaying) }
            RoomMenu(room, goToRoom)
            if (room.tv != null && room.tv != Tv.LivingRoom) {
                PictureMenu(state, viewModel::setPicture) { viewModel.turnDial(setProjectorBrightness(it)) }
                VolumePill(state, viewModel, volume)
            }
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
private fun PlayingPill(onScreen: OnScreen, onClick: () -> Unit) =
    Pressable(onClick, Modifier.height(LocalSpace.current.bar), label = "Open") {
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
internal fun RoomMenu(current: Room, onSelect: (Room) -> Unit) = MenuButton(
    button = { open ->
        Pressable(open, Modifier.height(LocalSpace.current.bar), role = Role.DropdownList, label = "Change room") {
            Row(Modifier.padding(start = 16.dp, end = 14.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                Glyph(Icons.Door, null, 22.dp)
                Label(current.label)
                Glyph(Icons.Down, null, 20.dp)
            }
        }
    },
) { close ->
    Room.entries.forEach { room ->
        MenuChoice(room.label, selected = room == current) {
            close()
            onSelect(room)
        }
    }
}

/** How the room's screen shows its picture. It stays in place while there is nothing to pick, and says why. */
@Composable
internal fun PictureMenu(state: TheaterState, onSelect: (String) -> Unit, onBrightness: (Int) -> Unit) {
    val picture = state.picture
    MenuButton(
        button = { open ->
            Pressable(open, Modifier.size(LocalSpace.current.bar), role = Role.DropdownList, label = "Change the picture") {
                val mode = picture?.let { ", ${pictureLabel(it.mode)}" }.orEmpty()
                Box(Modifier.alpha(if (picture == null) 0.45f else 1f)) { Glyph(Icons.Frame, "Picture$mode", 24.dp) }
            }
        },
    ) { close ->
        if (picture == null) {
            val why = if (state.mode == Mode.Off) "Turn it on to change the picture" else "No picture modes right now"
            Detail(why, Modifier.padding(horizontal = 20.dp, vertical = 14.dp))
        }
        // First, so a phone shows it without a scroll past the modes.
        state.brightness?.let { BrightnessDial(it, onBrightness) }
        picture?.choices?.forEach { choice ->
            MenuChoice(pictureLabel(choice), selected = choice == picture.mode) {
                close()
                onSelect(choice)
            }
        }
    }
}

/** The projector's own brightness, which goes low enough to sleep under. */
@Composable
private fun BrightnessDial(brightness: Brightness, onChange: (Int) -> Unit) {
    val dial = rememberDialState(brightness.level, brightness.most, onChange)
    Column(Modifier.width(240.dp).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Detail("Brightness ${dial.shown}")
        Slider("Brightness", dial, brightness.most)
    }
}

@Composable
internal fun MenuButton(button: @Composable (open: () -> Unit) -> Unit, choices: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        button { open = true }
        Menu(open, { open = false }) { choices { open = false } }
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
            lineHeight = 22.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    },
    onClick = onClick,
    modifier = Modifier.height(56.dp).semantics { this.selected = selected },
    contentPadding = PaddingValues(horizontal = 20.dp),
)

/** The room's volume. Tapping the number mutes, and dragging it sideways turns the volume. */
@Composable
internal fun VolumePill(state: TheaterState, viewModel: TheaterViewModel, dial: DialState) {
    val muted = state.entities[state.tv.speaker]?.flag("is_volume_muted") == true
    Row(Modifier.height(LocalSpace.current.bar).clip(CircleShape).background(Hearth.Well), verticalAlignment = Alignment.CenterVertically) {
        IconButton(Icons.Minus, "Volume down", { dial.moveTo(dial.shown - 1) })
        Row(
            Modifier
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
        Modifier.fillMaxWidth().height(LocalSpace.current.bar + 4.dp).clip(CircleShape).background(Hearth.Well).padding(4.dp),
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
                        Glyph(page.icon, null, 21.dp)
                        Label(page.name, size = 15.sp)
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

/** What is happening or what went wrong, and what a tap on it does. */
internal class Notice(val text: String, val onTap: (() -> Unit)?)

/** Returns what needs saying, or null when all is well. */
internal fun TheaterState.notice(onDismiss: () -> Unit, signIn: SignInAgain): Notice? {
    val problem = local.problem
    return when {
        link == Link.TokenRejected -> Notice("Home Assistant rejected this device. Tap to sign in again", signIn.homeAssistant)
        local.signedOut -> Notice("Jellyfin signed this device out. Tap to sign in again", signIn.jellyfin)
        link == Link.Connecting -> Notice("Connecting to Home Assistant", null)
        problem != null -> Notice(problem, onDismiss)
        else -> local.busyWith?.let { Notice(it, null) }
    }
}

/** A [notice] in the top bar's spare room, so nothing on the page moves when it comes and goes. */
@Composable
private fun NoticePill(notice: Notice) = Box(
    Modifier
        .height(LocalSpace.current.bar)
        .clip(CircleShape)
        .background(Hearth.Well)
        .clickable(enabled = notice.onTap != null) { notice.onTap?.invoke() }
        .padding(horizontal = 18.dp),
    Alignment.CenterStart,
) { Label(notice.text, size = 14.sp, maxLines = 2) }

/** A question over everything else. Tapping anywhere beside it runs [onDismiss]. */
@Composable
internal fun Sheet(dismissLabel: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize(), Alignment.Center) {
    Box(Modifier.matchParentSize().background(Hearth.SolidWell.copy(alpha = 0.7f)).clickable(null, null, onClickLabel = dismissLabel, onClick = onDismiss))
    Column(
        Modifier.padding(24.dp).widthIn(max = 460.dp).clip(RoundedCornerShape(30.dp)).background(Hearth.Raised)
            .pointerInput(Unit) { detectTapGestures {} }.verticalScroll(rememberScrollState()).padding(24.dp),
        Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** What a [Sheet] can be answered with. */
@Composable
internal fun Answers(buttons: @Composable () -> Unit) =
    FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(10.dp)) { buttons() }

/** Asks whether to end what's [playing] for something else, or to turn off when [to] is null, so a stray tap can't. */
@Composable
internal fun SwitchQuestion(playing: String, to: String?, answer: (Boolean) -> Unit) = Sheet("Keep watching", { answer(false) }) {
    Heading(if (to == null) "Turn it off?" else "Switch to $to?", 26.sp, maxLines = 3)
    Detail("$playing will stop", maxLines = 2)
    Answers {
        PillButton(if (to == null) "Turn off" else "Switch", { answer(true) })
        PillButton("Keep watching", { answer(false) }, lit = false)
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
