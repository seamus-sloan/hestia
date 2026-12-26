package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sloan.hestia.TheaterState
import com.sloan.hestia.TheaterViewModel
import com.sloan.hestia.gear.Mode
import com.sloan.hestia.library.Shelf
import com.sloan.hestia.library.Title
import com.sloan.hestia.library.UpNext

private const val ARRIVALS_PER_SHELF = 6

private class Action(val label: String, val icon: ImageVector, val lit: Boolean = false, val turnsOff: Boolean = false, val run: () -> Unit)

/** Where the app opens: what to carry on with, the things done every night, and what's new. */
@Composable
internal fun HomePage(state: TheaterState, viewModel: TheaterViewModel, goTo: (Page, String?) -> Unit) {
    val space = LocalSpace.current
    val local = state.local
    var pickedId by rememberSaveable { mutableStateOf<String?>(null) }
    val picked = local.upNext.find { it.itemId == pickedId } ?: local.upNext.firstOrNull()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(space.gap + 4.dp)) {
        picked?.let { item ->
            val home = local.shelves.entries.find { (_, titles) -> titles.any { it.id == item.artId } }?.key
            Lead(item, viewModel.backdropUrl(item.artId), { viewModel.play(item) }, home?.let { { goTo(it.page, item.artId) } })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(space.gap)) {
                items(local.upNext, key = UpNext::itemId) {
                    UpNextCard(it, viewModel.backdropUrl(it.artId), selected = it == item) { pickedId = it.itemId }
                }
            }
        }
        actions(state, viewModel, goTo).chunked(if (space == Space.Upright) 2 else 4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(space.gap)) {
                row.forEach { ActionPill(it, Modifier.weight(1f)) }
            }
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
    return listOf(
        Action("Movie", Icons.Clap, lit = state.mode == Mode.Movie) { viewModel.switchTo(Mode.Movie) },
        Action("PlayStation", Icons.Gamepad, lit = state.mode == Mode.PlayStation) { viewModel.switchTo(Mode.PlayStation) },
        Action("Turn off", Icons.Power, turnsOff = true) { viewModel.switchTo(Mode.Off) },
        Action("Surprise me", Icons.Shuffle) { unwatched.randomOrNull()?.let { goTo(Page.Movies, it.id) } },
    )
}

private val Shelf.page get() = Page.valueOf(name)

/** The picked title, large, with the button to carry on. */
@Composable
private fun Lead(item: UpNext, artUrl: String, onResume: () -> Unit, onDetails: (() -> Unit)?) {
    val space = LocalSpace.current
    val words = @Composable { modifier: Modifier ->
        Column(modifier, Arrangement.spacedBy(12.dp)) {
            Heading(item.name, if (space == Space.Roomy) 58.sp else 34.sp)
            Label(listOfNotNull(item.detail, item.left?.let { "${runtime(it)} left" }).joinToString(", "), size = 19.sp, maxLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(if (item.resumeAt.isPositive()) "Resume" else "Play", onResume, Icons.Play)
                onDetails?.let { PillButton("Details", it, lit = false) }
            }
        }
    }
    if (space == Space.Upright) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Art(artUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            words(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
            words(Modifier.weight(1f))
            Art(artUrl, Modifier.height(if (space == Space.Roomy) 300.dp else 176.dp).aspectRatio(16f / 9f))
        }
    }
}

@Composable
private fun UpNextCard(item: UpNext, artUrl: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Art(
        artUrl,
        Modifier
            .height(if (LocalSpace.current == Space.Roomy) 154.dp else 104.dp)
            .aspectRatio(16f / 9f)
            .then(if (selected) Modifier.border(4.dp, Hearth.Highlight, shape) else Modifier)
            .clickable(role = Role.Tab, onClickLabel = "Pick", onClick = onClick)
            .semantics { this.selected = selected },
        shape,
        item.name,
    ) {
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth(item.progress.coerceIn(0f, 1f)).height(6.dp).background(Hearth.Highlight),
        )
    }
}

@Composable
private fun ActionPill(action: Action, modifier: Modifier) =
    if (action.turnsOff) TurnOff(action.run, modifier) { open -> ActionPill(action, Modifier.fillMaxWidth(), open) }
    else ActionPill(action, modifier, action.run)

@Composable
private fun ActionPill(action: Action, modifier: Modifier, onClick: () -> Unit) = Pressable(onClick, modifier.height(LocalSpace.current.bar), action.lit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(action.icon, null, 23.dp)
        Label(action.label)
    }
}
