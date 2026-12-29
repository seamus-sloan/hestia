package com.sloan.hestia

import com.sloan.hestia.library.CastMember
import com.sloan.hestia.library.FilmingPlaces
import com.sloan.hestia.library.JellyfinClient
import com.sloan.hestia.requests.Availability
import com.sloan.hestia.requests.Ratings
import com.sloan.hestia.requests.SeerrClient
import com.sloan.hestia.requests.Wanted
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest

/** Knows one film and answers for Jellyfin, Seerr and Wikidata, except on the [broken] paths. */
private class FakeSources : Dispatcher() {
    val broken = mutableMapOf<String, MockResponse>()

    override fun dispatch(request: RecordedRequest): MockResponse = broken[request.url.encodedPath] ?: when (request.url.encodedPath) {
        "/Items/m1" -> MockResponse(body = """{"Id":"m1","Name":"Scream 2","ProviderIds":{"Imdb":"tt1","Tmdb":"2"},
            "People":[{"Id":"p1","Name":"Neve Campbell","Role":"Sidney","Type":"Actor"}]}""")
        "/api/v1/movie/2/ratingscombined" -> MockResponse(body = """{"imdb":{"criticsScore":6.4}}""")
        "/api/v1/movie/2" -> MockResponse(body = """{"id":2,"title":"Scream 2","releaseDate":"1997-12-12","externalIds":{"imdbId":"tt1"},
            "credits":{"cast":[{"id":3,"name":"Neve Campbell"}],"crew":[{"name":"Wes Craven","job":"Director"}]}}""")
        "/api/v1/movie/2/recommendations" -> MockResponse(body = """{"results":[{"id":4,"mediaType":"movie","title":"Halloween"}]}""")
        "/api/v1/person/3" -> MockResponse(body = """{"id":3,"name":"Neve Campbell","birthday":"1973-10-03"}""")
        "/api/v1/request" -> MockResponse()
        "/sparql" -> MockResponse(body = """{"results":{"bindings":[{"placeLabel":{"value":"Atlanta"}}]}}""")
        else -> MockResponse(body = """{"Items":[]}""")
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AboutViewModelTest : DescribeSpec({
    val film = Stop.Title("m1")
    val outside = Stop.Request(2, isSeries = false)
    lateinit var server: MockWebServer
    lateinit var sources: FakeSources
    lateinit var viewModel: AboutViewModel

    beforeEach {
        Dispatchers.setMain(Dispatchers.Unconfined)
        sources = FakeSources()
        server = MockWebServer().apply {
            dispatcher = sources
            start()
        }
        val http = theaterHttp()
        val address = server.url("/").toString()
        viewModel = AboutViewModel(
            JellyfinClient(http, address, "secret"),
            SeerrClient(http, address, "connect.sid=abc") { "connect.sid=new" },
            FilmingPlaces(http, address),
        )
    }
    afterEach {
        server.close()
        Dispatchers.resetMain()
    }

    suspend fun stateOnce(ready: (AboutState) -> Boolean) = withTimeout(5.seconds) { viewModel.state.first(ready) }

    describe("loadTitle") {
        it("gathers what every source knows") {
            viewModel.loadTitle(film, isSeries = false)

            val state = stateOnce { film in it.ratings && film in it.details && film in it.places }
            state.titles.getValue(film).cast shouldBe listOf(CastMember(Stop.Actor("p1"), "Neve Campbell", "Sidney", "${server.url("/")}Items/p1/Images/Primary?maxWidth=360"))
            state.ratings[film] shouldBe Ratings(imdb = 6.4)
            state.details.getValue(film).makers shouldBe listOf("Wes Craven")
            state.places[film] shouldBe listOf("Atlanta")
        }

        it("goes on without a source that is down") {
            sources.broken["/api/v1/movie/2/ratingscombined"] = MockResponse(code = 500)

            viewModel.loadTitle(film, isSeries = false)

            stateOnce { film in it.details && film in it.places }.titles.keys shouldBe setOf(film)
        }

        it("goes on without a source that answers nonsense") {
            sources.broken["/sparql"] = MockResponse(body = "<html>Too many requests</html>")

            viewModel.loadTitle(film, isSeries = false)

            stateOnce { film in it.ratings && film in it.details }.places shouldBe emptyMap()
        }

        it("asks again the next time for what was missing") {
            sources.broken["/sparql"] = MockResponse(code = 429)
            viewModel.loadTitle(film, isSeries = false)
            stateOnce { film in it.ratings && film in it.details }

            sources.broken.clear()
            viewModel.loadTitle(film, isSeries = false)

            stateOnce { film in it.places }.places[film] shouldBe listOf("Atlanta")
        }
    }

    describe("loadRequest") {
        it("gathers what every source knows with the cast's birthdays") {
            viewModel.loadRequest(outside)

            val state = stateOnce { outside in it.ratings && outside in it.places && outside in it.alike && Stop.Person(3) in it.actors }
            state.wanted.getValue(outside).name shouldBe "Scream 2"
            state.alike.getValue(outside).map(Wanted::name) shouldBe listOf("Halloween")
            state.actors.getValue(Stop.Person(3)).born shouldBe LocalDate(1973, 10, 3)
        }
    }

    describe("request") {
        val wanted = Wanted(2, false, "Scream 2", 1997, "", null, null, Availability.Missing)

        it("marks the title as requested") {
            viewModel.remember(wanted)

            viewModel.request(wanted)

            stateOnce { it.wanted[outside]?.availability == Availability.Requested }.turnedDown shouldBe false
        }

        it("tells when Seerr turns it down") {
            sources.broken["/api/v1/request"] = MockResponse(code = 409)
            viewModel.remember(wanted)

            viewModel.request(wanted)

            stateOnce(AboutState::turnedDown).wanted[outside]?.availability shouldBe Availability.Missing
        }
    }
})
