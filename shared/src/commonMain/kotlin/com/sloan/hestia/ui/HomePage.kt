package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.TheaterState
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.gear.Tv
import com.sloan.hestia.library.Shelf
import com.sloan.hestia.library.Title
import com.sloan.hestia.library.UpNext

private const val ARRIVALS_PER_SHELF = 6

private class Action(val label: String, val icon: ImageVector, val lit: Boolean = false, val turnOffs: TurnOffs? = null, val run: () -> Unit = {})

/** Where the app opens: what to carry on with, the things done every night, and what's new. */
@Composable
internal fun HomePage(state: TheaterState, viewModel: TheaterViewModel, goTo: (Page, String?) -> Unit) {
    val space = LocalSpace.current
    val local = state.local
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(space.gap + 4.dp)) {
        if (local.upNext.isNotEmpty()) {
            Heading("Continue watching", if (space == Space.Roomy) 28.sp else 26.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(space.gap)) {
                items(local.upNext, key = UpNext::itemId) { item ->
                    val home = local.shelves.entries.find { (_, titles) -> titles.any { it.id == item.artId } }?.key
                    val playing = item.itemId == local.player?.nowPlaying?.itemId
                    UpNextCard(
                        item,
                        viewModel.backdropUrl(item.artId),
                        onPlay = { if (playing) goTo(Page.Remote, null) else viewModel.play(item) },
                        onDetails = home?.let { { goTo(it.page, item.artId) } },
                        onRemove = { viewModel.remove(item) },
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(space.gap)) {
            actions(state, viewModel, goTo).forEach { ActionPill(it, Modifier.weight(1f)) }
        }
        val arrivals = Shelf.entries.flatMap { shelf -> local.shelves[shelf].orEmpty().take(ARRIVALS_PER_SHELF).map { shelf to it } }
        if (arrivals.isNotEmpty()) {
            Heading("New in your library", 22.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(space.gap)) {
                items(arrivals, key = { (_, title) -> title.id }) { (shelf, title) ->
                    Poster(title.name, viewModel.posterUrl(title.id), Modifier.width(130.dp)) { goTo(shelf.page, title.id) }
                }
            }
        }
    }
}

private fun actions(state: TheaterState, viewModel: TheaterViewModel, goTo: (Page, String?) -> Unit): List<Action> {
    val unwatched = state.local.shelves[Shelf.Movies].orEmpty().filterNot(Title::watched)
    val modes = when (state.tv) {
        Tv.Theater -> listOf(
            Action("Movie", Icons.Clap, lit = state.mode == Mode.Movie) { viewModel.switchTo(Mode.Movie) },
            Action("PlayStation", Icons.Gamepad, lit = state.mode == Mode.PlayStation) { viewModel.switchTo(Mode.PlayStation) },
        )
        Tv.Bedroom, Tv.LivingRoom -> listOf(Action("Turn on", Icons.Tv, lit = state.mode == Mode.Movie) { viewModel.switchTo(Mode.Movie) })
    }
    return modes + listOf(
        Action("Turn off", Icons.Power, turnOffs = viewModel.turnOffs(state.tv)),
        Action("Surprise me", Icons.Shuffle) { unwatched.randomOrNull()?.let { goTo(Page.Movies, it.id) } },
    )
}

internal fun TheaterViewModel.turnOffs(tv: Tv) =
    TurnOffs(everything = { switchTo(Mode.Off) }, screen = if (tv == Tv.Theater) ::turnScreenOff else null)

private val Shelf.page get() = Page.valueOf(name)

/** Something to carry on with. Its picture plays it, and its name opens its details. */
@Composable
private fun UpNextCard(item: UpNext, artUrl: String, onPlay: () -> Unit, onDetails: (() -> Unit)?, onRemove: () -> Unit) {
    val width = if (LocalSpace.current == Space.Roomy) 264.dp else 224.dp
    Column(Modifier.width(width), Arrangement.spacedBy(8.dp)) {
        val shape = RoundedCornerShape(20.dp)
        val play = "${if (item.left == null) "Play" else "Resume"} ${item.name}"
        Art(artUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(shape).clickable(role = Role.Button, onClick = onPlay), shape, play) {
            Box(Modifier.align(Alignment.BottomStart).padding(14.dp).size(44.dp).clip(CircleShape).background(Hearth.SolidWell), Alignment.Center) {
                Glyph(Icons.Play, null, 20.dp)
            }
            if (item.progress > 0) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(6.dp).background(Hearth.SolidWell)) {
                Box(Modifier.fillMaxWidth(item.progress.coerceIn(0f, 1f)).fillMaxHeight().background(Hearth.Highlight))
            }
        }
        Row {
            Column(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                    .clickable(onDetails != null, "Details", Role.Button) { onDetails?.invoke() }.padding(horizontal = 4.dp),
            ) {
                Label(item.name, size = 18.sp)
                Detail(listOfNotNull(item.left?.let { "${runtime(it)} left" } ?: "Next up", item.detail).joinToString(", "))
            }
            RemoveMenu(item.name, onRemove)
        }
    }
}

@Composable
private fun RemoveMenu(name: String, onRemove: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(Icons.More, "More for $name", { open = true }, Modifier.size(48.dp))
        Menu(open, { open = false }) {
            MenuChoice("Remove from this list", selected = false) {
                open = false
                onRemove()
            }
        }
    }
}

@Composable
private fun ActionPill(action: Action, modifier: Modifier) =
    if (action.turnOffs != null) TurnOff(action.turnOffs, modifier) { open -> ActionPill(action, Modifier.fillMaxWidth(), open) }
    else ActionPill(action, modifier, action.run)

@Composable
private fun ActionPill(action: Action, modifier: Modifier, onClick: () -> Unit) = Pressable(
    onClick,
    modifier.height(LocalSpace.current.bar),
    action.lit,
    onHold = action.turnOffs?.everything,
    holdLabel = EVERYTHING_OFF,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(action.icon, null, 23.dp)
        Label(action.label)
    }
}
