package com.sloan.hestia

import com.sloan.hestia.library.CastMember
import com.sloan.hestia.library.FilmingPlaces
import com.sloan.hestia.library.JellyfinClient
import com.sloan.hestia.requests.Ratings
import com.sloan.hestia.requests.SeerrClient
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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
        "/api/v1/movie/2" -> MockResponse(body = """{"credits":{"crew":[{"name":"Wes Craven","job":"Director"}]}}""")
        "/sparql" -> MockResponse(body = """{"results":{"bindings":[{"placeLabel":{"value":"Atlanta"}}]}}""")
        else -> MockResponse(body = """{"Items":[]}""")
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AboutViewModelTest : DescribeSpec({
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
            viewModel.loadTitle("m1", isSeries = false)

            val state = stateOnce { "m1" in it.ratings && "m1" in it.makers && "m1" in it.places }
            state.titles.getValue("m1").cast shouldBe listOf(CastMember("p1", "Neve Campbell", "Sidney", age = null))
            state.ratings["m1"] shouldBe Ratings(imdb = 6.4)
            state.makers["m1"] shouldBe listOf("Wes Craven")
            state.places["m1"] shouldBe listOf("Atlanta")
        }

        it("goes on without a source that is down") {
            sources.broken["/api/v1/movie/2/ratingscombined"] = MockResponse(code = 500)

            viewModel.loadTitle("m1", isSeries = false)

            stateOnce { "m1" in it.makers && "m1" in it.places }.titles.keys shouldBe setOf("m1")
        }

        it("goes on without a source that answers nonsense") {
            sources.broken["/sparql"] = MockResponse(body = "<html>Too many requests</html>")

            viewModel.loadTitle("m1", isSeries = false)

            stateOnce { "m1" in it.ratings && "m1" in it.makers }.places shouldBe emptyMap()
        }

        it("asks again the next time for what was missing") {
            sources.broken["/sparql"] = MockResponse(code = 429)
            viewModel.loadTitle("m1", isSeries = false)
            stateOnce { "m1" in it.ratings && "m1" in it.makers }

            sources.broken.clear()
            viewModel.loadTitle("m1", isSeries = false)

            stateOnce { "m1" in it.places }.places["m1"] shouldBe listOf("Atlanta")
        }
    }
})
