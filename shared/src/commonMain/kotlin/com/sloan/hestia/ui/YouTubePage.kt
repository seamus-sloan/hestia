package com.sloan.hestia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.sloan.hestia.youtube.GOOGLE_CLIENT
import com.sloan.hestia.youtube.GoogleSignIn
import com.sloan.hestia.youtube.Person
import com.sloan.hestia.youtube.Video
import com.sloan.hestia.youtube.YouTubeClient
import com.sloan.hestia.youtube.YouTubeViewModel
import com.sloan.hestia.youtube.age
import io.ktor.client.HttpClient
import kotlin.time.Clock
import kotlin.time.Duration
import kotlinx.coroutines.launch

/** New videos and search for whoever is picked among [people]. [onPeople] keeps a changed list. */
@Composable
internal fun YouTubePage(http: HttpClient, people: List<Person>, onPeople: (List<Person>) -> Unit, onPlay: (Video) -> Unit) {
    val google = remember { GoogleSignIn(http, GOOGLE_CLIENT) }
    var picked by rememberSaveable { mutableIntStateOf(0) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val person = people.getOrNull(picked)

    if (person == null || adding) {
        QuickConnectSetup(
            service = "YouTube",
            signIn = google,
            help = "On your phone or computer, go to google.com/device and enter the code shown here.",
        ) { token ->
            scope.launch {
                val me = YouTubeClient(http, google, token).me()
                val others = people.filterNot { it.name == me.name }
                onPeople(others + Person(me.name, me.pictureUrl, token))
                picked = others.size
                adding = false
            }
        }
        return
    }
    val viewModel = viewModel(key = person.refreshToken.hashCode().toString()) {
        YouTubeViewModel(YouTubeClient(http, google, person.refreshToken))
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(LocalSpace.current.gap)) {
        Tools(state.text, viewModel::search, "Search YouTube") {
            people.forEachIndexed { index, it -> PersonButton(it, selected = index == picked) { picked = index } }
            Pressable({ adding = true }, Modifier.size(48.dp)) { Glyph(Icons.Plus, "Add someone", 22.dp) }
        }
        val videos = if (state.text.isBlank()) state.latest else state.found
        when {
            state.signedOut -> SignedOut(person) { adding = true }
            videos != null && videos.isEmpty() -> Message("Nothing here yet")
            videos != null -> VideoGrid(videos, onPlay)
            state.problem != null -> Message(state.problem.orEmpty())
            else -> Message("Loading")
        }
    }
}

@Composable
private fun SignedOut(person: Person, onSignIn: () -> Unit) = Column(
    Modifier.fillMaxSize(),
    Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) {
    Label("Google signed ${person.name} out", size = 20.sp)
    PillButton("Sign in again", onSignIn)
}

@Composable
private fun PersonButton(person: Person, selected: Boolean, onClick: () -> Unit) =
    Pressable(onClick, Modifier.height(48.dp).semantics { this.selected = selected }, lit = selected, role = Role.Tab) {
        Row(Modifier.padding(start = 6.dp, end = 18.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            AsyncImage(person.pictureUrl, null, Modifier.size(36.dp).clip(CircleShape).background(Hearth.Raised))
            Label(person.name)
        }
    }

@Composable
private fun VideoGrid(videos: List<Video>, onPlay: (Video) -> Unit) {
    val space = LocalSpace.current
    LazyVerticalGrid(
        GridCells.Adaptive(minSize = if (space == Space.Roomy) 330.dp else 250.dp),
        Modifier.fillMaxSize().melting(),
        contentPadding = PaddingValues(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(space.gap + 4.dp),
        horizontalArrangement = Arrangement.spacedBy(space.gap),
    ) {
        items(videos, key = Video::id) { VideoCard(it) { onPlay(it) } }
    }
}

@Composable
private fun VideoCard(video: Video, onClick: () -> Unit) = Column(
    Modifier.clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClickLabel = "Play", onClick = onClick),
    Arrangement.spacedBy(4.dp),
) {
    Art(video.thumbnailUrl, Modifier.fillMaxWidth().aspectRatio(16f / 9f), RoundedCornerShape(20.dp)) {
        Label(
            video.length.clock(),
            Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(CircleShape).background(Hearth.SolidWell)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            size = 14.sp,
        )
    }
    Label(video.title, Modifier.padding(top = 4.dp), maxLines = 2)
    Text("${video.channel}, ${age(video.published, Clock.System.now())}", fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

internal fun Duration.clock() = toComponents { hours, minutes, seconds, _ ->
    val rest = seconds.toString().padStart(2, '0')
    if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$rest" else "$minutes:$rest"
}
