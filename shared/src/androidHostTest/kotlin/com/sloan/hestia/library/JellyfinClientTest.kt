package com.sloan.hestia.library

import com.sloan.hestia.Env
import com.sloan.hestia.Stop
import com.sloan.hestia.theaterHttp
import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer

private const val LIBRARIES = """{"Items":[{"Id":"lib-anime","Name":"Anime"},{"Id":"lib-movies","Name":"Movies"}]}"""

private fun session(device: String, remote: Boolean, playing: String = "") =
    """{"Id":"session-$device","DeviceName":"$device","SupportsRemoteControl":$remote $playing}"""

class JellyfinClientTest : DescribeSpec({
    lateinit var server: MockWebServer
    lateinit var jellyfin: JellyfinClient

    beforeEach {
        server = MockWebServer().apply { start() }
        jellyfin = JellyfinClient(theaterHttp(), server.url("/").toString(), "secret")
    }
    afterEach { server.close() }

    fun answer(body: String) = server.enqueue(MockResponse.Builder().body(body).build())

    describe("titles") {
        it("returns each title with its details") {
            answer(LIBRARIES)
            answer(
                """{"Items":[{"Id":"m1","Name":"Ray Gunn","Type":"Movie","ProductionYear":2026,"RunTimeTicks":60000000000,
                    "Overview":"A detective.","Genres":["Animation","Mystery"],"RemoteTrailers":[{"Url":"https://www.youtube.com/watch?v=abc"}],
                    "UserData":{"Played":true,"PlaybackPositionTicks":300000000}},{"Id":"s1","Name":"Bleach","Type":"Series"}]}""",
            )

            jellyfin.titles(Shelf.Movies) shouldBe listOf(
                Title(
                    id = "m1",
                    name = "Ray Gunn",
                    isSeries = false,
                    year = 2026,
                    length = 100.minutes,
                    overview = "A detective.",
                    watched = true,
                    resumeAt = 30.seconds,
                    trailer = "https://www.youtube.com/watch?v=abc",
                    genres = listOf("Animation", "Mystery"),
                ),
                Title(id = "s1", name = "Bleach", isSeries = true),
            )
        }

        it("asks only for the library with the shelf's name") {
            answer(LIBRARIES)
            answer("""{"Items":[]}""")
            jellyfin.titles(Shelf.Anime)

            server.takeRequest()
            server.takeRequest().url.queryParameter("parentId") shouldBe "lib-anime"
        }

        it("signs in with the header Jellyfin 12 requires") {
            answer(LIBRARIES)
            answer("""{"Items":[]}""")
            jellyfin.titles(Shelf.Movies)
            server.takeRequest().headers["Authorization"] shouldBe "MediaBrowser Token=\"secret\""
        }
    }

    describe("about") {
        it("returns the cast with their ages when it came out") {
            answer(
                """{"Id":"m1","Name":"Scream 2","PremiereDate":"1997-12-12T05:00:00.0000000Z","OfficialRating":"R","Taglines":["One step too far."],
                    "ProviderIds":{"Imdb":"tt0120082","Tmdb":"4233"},"People":[
                    {"Id":"p1","Name":"Neve Campbell","Role":"Sidney Prescott","Type":"Actor"},
                    {"Id":"p2","Name":"Cathy Konrad","Type":"Producer"},
                    {"Id":"p3","Name":"Nobody Known","Type":"GuestStar"}]}""",
            )
            answer("""{"Items":[{"Id":"p1","Name":"Neve Campbell","PremiereDate":"1973-10-03T04:00:00.0000000Z"},{"Id":"p3","Name":"Nobody Known"}]}""")
            answer("""{"Items":[{"Id":"m3","Name":"Scream 3"}]}""")

            jellyfin.about("m1") shouldBe About(
                tagline = "One step too far.",
                certificate = "R",
                released = LocalDate(1997, 12, 12),
                imdbId = "tt0120082",
                tmdbId = 4233,
                cast = listOf(
                    CastMember(Stop.Actor("p1"), "Neve Campbell", "Sidney Prescott", jellyfin.posterUrl("p1"), age = 24),
                    CastMember(Stop.Actor("p3"), "Nobody Known", "", jellyfin.posterUrl("p3"), age = null),
                ),
                similar = listOf("m3"),
            )
        }

        it("copes with a title nothing is known about") {
            answer("""{"Id":"m1","Name":"Home video"}""")
            answer("""{"Items":[]}""")

            jellyfin.about("m1") shouldBe About()
        }
    }

    describe("actor") {
        it("returns their life and what the library has them in") {
            answer(
                """{"Id":"p1","Name":"Neve Campbell","PremiereDate":"1973-10-03T04:00:00.0000000Z","ProductionLocations":["Guelph, Ontario, Canada"],
                    "Overview":"A Canadian actress.","ProviderIds":{"Imdb":"nm0000117","Tmdb":"9206"}}""",
            )
            answer("""{"Items":[{"Id":"m1","Name":"Scream"},{"Id":"m2","Name":"Scream 2"}]}""")

            jellyfin.actor("p1") shouldBe Actor(
                name = "Neve Campbell",
                photoUrl = jellyfin.posterUrl("p1"),
                born = LocalDate(1973, 10, 3),
                died = null,
                birthplace = "Guelph, Ontario, Canada",
                story = "A Canadian actress.",
                imdbId = "nm0000117",
                tmdbId = 9206,
                titles = listOf("m1", "m2"),
            )
            server.takeRequest()
            server.takeRequest().url.queryParameter("personIds") shouldBe "p1"
        }
    }

    describe("episodes") {
        it("returns episodes with their season and number") {
            answer(
                """{"Items":[{"Id":"e1","Name":"Existence","ParentIndexNumber":2,"IndexNumber":12,
                    "RunTimeTicks":14400000000,"UserData":{"Played":true}}]}""",
            )
            jellyfin.episodes("s1") shouldBe listOf(
                Episode("e1", season = 2, number = 12, name = "Existence", length = 24.minutes, watched = true),
            )
        }
    }

    describe("upNext") {
        val arrietty = """{"Id":"m1","Name":"Arrietty","RunTimeTicks":60000000000,
            "UserData":{"PlaybackPositionTicks":15000000000,"LastPlayedDate":"2026-12-20T20:00:00Z"}}"""

        fun answers(halfWatched: String = "", nextEpisodes: String = "", watched: String = "", removed: String = "") {
            listOf(halfWatched, nextEpisodes, watched).forEach { answer("""{"Items":[$it]}""") }
            answer("""{"CustomPrefs":{"chromecastVersion":"stable","tvhome":null$removed}}""")
        }

        it("puts what was watched last first and each series once") {
            answers(
                """$arrietty,{"Id":"e12","Name":"Existence","SeriesName":"Ramparts","SeriesId":"s1","ParentIndexNumber":2,"IndexNumber":12,
                    "RunTimeTicks":12000000000,"UserData":{"PlaybackPositionTicks":3000000000,"LastPlayedDate":"2026-12-19T20:00:00Z"}}""",
                """{"Id":"e20","Name":"Shadow","SeriesName":"Bleach","SeriesId":"s2","ParentIndexNumber":1,"IndexNumber":20},
                    {"Id":"e12","Name":"Existence","SeriesName":"Ramparts","SeriesId":"s1"},
                    {"Id":"e7","Name":"Spider","SeriesName":"Dororo","SeriesId":"s3","ParentIndexNumber":1,"IndexNumber":7}""",
                """{"Id":"e19","Name":"Ichigo","SeriesId":"s2","UserData":{"LastPlayedDate":"2026-12-21T20:00:00Z"}},
                    {"Id":"e18","Name":"Reunion","SeriesId":"s2","UserData":{"LastPlayedDate":"2026-11-01T20:00:00Z"}},
                    {"Id":"e11","Name":"Thaw","SeriesId":"s1","UserData":{"LastPlayedDate":"2026-12-18T20:00:00Z"}}""",
            )

            jellyfin.upNext() shouldBe listOf(
                UpNext("e20", artId = "s2", name = "Bleach", detail = "S1 E20, Shadow", lastWatched = "2026-12-21T20:00:00Z"),
                UpNext("m1", artId = "m1", name = "Arrietty", resumeAt = 25.minutes, progress = 0.25f, lastWatched = "2026-12-20T20:00:00Z"),
                UpNext("e12", "s1", "Ramparts", "S2 E12, Existence", 5.minutes, 0.25f, "2026-12-19T20:00:00Z"),
                UpNext("e7", artId = "s3", name = "Dororo", detail = "S1 E7, Spider"),
            )
        }

        it("leaves out what was barely started") {
            answers("""{"Id":"m2","Name":"Kraken","UserData":{"PlaybackPositionTicks":1190000000,"LastPlayedDate":"2026-12-26T20:00:00Z"}},$arrietty""")
            jellyfin.upNext().map(UpNext::name) shouldBe listOf("Arrietty")
        }

        listOf("2026-12-20T20:00:00Z" to emptyList(), "2026-12-19T20:00:00Z" to listOf("Arrietty")).forEach { (removedAt, shown) ->
            it("shows $shown when it was last watched on December 20 and removed after $removedAt") {
                answers(arrietty, removed = ""","m1":"$removedAt"""")
                jellyfin.upNext().map(UpNext::name) shouldBe shown
            }
        }
    }

    describe("removeUpNext") {
        it("remembers it beside what was removed before") {
            answer("""{"CustomPrefs":{"tvhome":null,"s1":"2026-12-01T20:00:00Z"}}""")
            answer("")
            jellyfin.removeUpNext(UpNext("m1", artId = "m1", name = "Arrietty", lastWatched = "2026-12-20T20:00:00Z"))

            server.takeRequest()
            val request = server.takeRequest()
            request.method shouldBe "POST"
            request.url.encodedPath shouldBe "/DisplayPreferences/continue-watching"
            Json.parseToJsonElement(request.body!!.utf8()) shouldBe Json.parseToJsonElement(
                """{"CustomPrefs":{"s1":"2026-12-01T20:00:00Z","m1":"2026-12-20T20:00:00Z"}}""",
            )
        }
    }

    describe("episodeAfter") {
        val existence = NowPlaying("e12", artId = "s1", title = "Ramparts")

        it("returns the episode that follows the one playing") {
            answer(
                """{"Items":[{"Id":"e12","Name":"Existence","ParentIndexNumber":2,"IndexNumber":12},
                    {"Id":"e13","Name":"The Thaw","ParentIndexNumber":2,"IndexNumber":13}]}""",
            )

            jellyfin.episodeAfter(existence) shouldBe Episode("e13", season = 2, number = 13, name = "The Thaw")
            server.takeRequest().url.queryParameter("startItemId") shouldBe "e12"
        }

        it("returns nothing after the last episode") {
            answer("""{"Items":[{"Id":"e12","Name":"Existence"}]}""")
            jellyfin.episodeAfter(existence) shouldBe null
        }

        it("asks nothing about a movie") {
            jellyfin.episodeAfter(NowPlaying("m1", artId = "m1", title = "Ray Gunn")) shouldBe null
            server.requestCount shouldBe 0
        }
    }

    describe("projector") {
        it("finds the projector among other devices") {
            answer("[${session("Kitchen", true)},${session(Env.JELLYFIN_PROJECTOR, true)}]")
            jellyfin.projector() shouldBe Player("session-${Env.JELLYFIN_PROJECTOR}", nowPlaying = null)
        }

        it("reports what is playing") {
            val playing = ""","NowPlayingItem":{"Id":"m1","Name":"Ray Gunn","RunTimeTicks":71400000000,"MediaStreams":[
                {"Type":"Video","Index":0},{"Type":"Subtitle","Index":3,"DisplayTitle":"English SDH"}]},
                "PlayState":{"IsPaused":true,"PositionTicks":610000000,"SubtitleStreamIndex":3}"""
            answer("[${session(Env.JELLYFIN_PROJECTOR, true, playing)}]")
            jellyfin.projector()?.nowPlaying shouldBe NowPlaying(
                itemId = "m1",
                artId = "m1",
                title = "Ray Gunn",
                paused = true,
                position = 61.seconds,
                length = 119.minutes,
                captions = listOf(Track(3, "English SDH")),
                activeCaptions = 3,
            )
        }

        it("names an episode after its series") {
            val playing = ""","NowPlayingItem":{"Id":"e1","Name":"Existence","SeriesName":"Ramparts","SeriesId":"s1",
                "ParentIndexNumber":2,"IndexNumber":12}"""
            answer("[${session(Env.JELLYFIN_PROJECTOR, true, playing)}]")
            jellyfin.projector()?.nowPlaying shouldBe
                NowPlaying(itemId = "e1", artId = "s1", title = "Ramparts", detail = "S2 E12, Existence")
        }

        it("lists English captions first without their file format") {
            val playing = ""","NowPlayingItem":{"Id":"m1","Name":"Ray Gunn","MediaStreams":[
                {"Type":"Subtitle","Index":2,"DisplayTitle":"Arabic - Default - SUBRIP","Codec":"subrip","Language":"ara"},
                {"Type":"Subtitle","Index":8,"DisplayTitle":"English - SUBRIP","Codec":"subrip","Language":"eng"}]}"""
            answer("[${session(Env.JELLYFIN_PROJECTOR, true, playing)}]")
            jellyfin.projector()?.nowPlaying?.captions shouldBe
                listOf(Track(8, "English"), Track(2, "Arabic - Default"))
        }

        it("lists the sound tracks English first and says which one plays") {
            val playing = ""","NowPlayingItem":{"Id":"m1","Name":"Ray Gunn","MediaStreams":[
                {"Type":"Audio","Index":1,"DisplayTitle":"Japanese - FLAC - Stereo - Default","Codec":"flac","Language":"jpn"},
                {"Type":"Audio","Index":2,"DisplayTitle":"English - Dolby Digital - 5.1","Codec":"ac3","Language":"eng"}]},
                "PlayState":{"AudioStreamIndex":1}"""
            answer("[${session(Env.JELLYFIN_PROJECTOR, true, playing)}]")
            jellyfin.projector()?.nowPlaying shouldBe NowPlaying(
                itemId = "m1",
                artId = "m1",
                title = "Ray Gunn",
                soundtracks = listOf(Track(2, "English - Dolby Digital - 5.1"), Track(1, "Japanese - FLAC - Stereo")),
                activeSoundtrack = 1,
            )
        }

        it("reports no active captions when they are off") {
            val playing = ""","NowPlayingItem":{"Id":"m1","Name":"Ray Gunn"},"PlayState":{"SubtitleStreamIndex":-1}"""
            answer("[${session(Env.JELLYFIN_PROJECTOR, true, playing)}]")
            jellyfin.projector()?.nowPlaying?.activeCaptions shouldBe null
        }

        it("ignores a projector that cannot be controlled") {
            answer("[${session(Env.JELLYFIN_PROJECTOR, false)}]")
            jellyfin.projector() shouldBe null
        }

        it("finds a screen that is known not to be controllable") {
            answer("[${session("Roku", false)}]")
            JellyfinClient(theaterHttp(), server.url("/").toString(), "secret", "Roku", controllable = false).projector() shouldBe
                Player("session-Roku", nowPlaying = null)
        }
    }

    describe("showCaptions") {
        listOf(3 to "3", null to "-1").forEach { (index, sent) ->
            it("sends $sent for ${index ?: "no captions"}") {
                answer("")
                jellyfin.showCaptions(Player("s1", null), index)

                val request = server.takeRequest()
                request.url.encodedPath shouldBe "/Sessions/s1/Command"
                Json.parseToJsonElement(request.body!!.utf8()) shouldBe Json.parseToJsonElement(
                    """{"Name":"SetSubtitleStreamIndex","Arguments":{"Index":"$sent"}}""",
                )
            }
        }
    }

    describe("creditsAt") {
        val length = """"Id":"m1","Name":"Gifted","RunTimeTicks":60000000000"""

        it("believes the server when it has found the credits") {
            answer("""{"Items":[{"StartTicks":54000000000}]}""")
            jellyfin.creditsAt("m1") shouldBe 90.minutes
        }

        listOf(
            "the last credits chapter" to """{"Name":"End Credits","StartPositionTicks":54000000000},{"Name":"End Credits Continued","StartPositionTicks":55800000000}""" to 93.minutes,
            "no scene after the credits" to """{"Name":"Credits","StartPositionTicks":54000000000},{"Name":"Post-Credits Scene","StartPositionTicks":59400000000}""" to 90.minutes,
            "no opening credits" to """{"Name":"Opening Credits","StartPositionTicks":600000000}""" to null,
        ).forEach { (case, expected) ->
            it("picks ${case.first} from the chapters") {
                answer("""{"Items":[]}""")
                answer("""{$length,"Chapters":[${case.second}]}""")
                jellyfin.creditsAt("m1") shouldBe expected
            }
        }
    }

    describe("setWatched") {
        listOf(true to "POST", false to "DELETE").forEach { (watched, method) ->
            it("sends $method when watched is $watched") {
                answer("{}")
                jellyfin.setWatched("m1", watched)

                val request = server.takeRequest()
                request.method shouldBe method
                request.url.encodedPath shouldBe "/UserPlayedItems/m1"
            }
        }
    }

    describe("playSoundtrack") {
        it("asks the projector for the track") {
            answer("")
            jellyfin.playSoundtrack(Player("s1", null), 2)

            val request = server.takeRequest()
            request.url.encodedPath shouldBe "/Sessions/s1/Command"
            Json.parseToJsonElement(request.body!!.utf8()) shouldBe
                Json.parseToJsonElement("""{"Name":"SetAudioStreamIndex","Arguments":{"Index":"2"}}""")
        }
    }

    describe("approve") {
        it("lets the device showing the code in as this user") {
            answer("true")
            jellyfin.approve("123456")

            val request = server.takeRequest()
            request.method shouldBe "POST"
            request.url.encodedPath shouldBe "/QuickConnect/Authorize"
            request.url.queryParameter("code") shouldBe "123456"
            request.headers["Authorization"] shouldBe "MediaBrowser Token=\"secret\""
        }
    }

    describe("seek") {
        it("jumps to the position in ticks") {
            answer("")
            jellyfin.seek(Player("s1", null), 90.seconds)

            val request = server.takeRequest()
            request.method shouldBe "POST"
            request.url.encodedPath shouldBe "/Sessions/s1/Playing/Seek"
            request.url.queryParameter("seekPositionTicks") shouldBe "900000000"
        }
    }

    describe("play") {
        listOf(30.seconds to "300000000", Duration.ZERO to null).forEach { (from, ticks) ->
            it("starts the item $from in") {
                answer("")
                jellyfin.play(Player("s1", null), "m1", from)

                val request = server.takeRequest()
                request.method shouldBe "POST"
                request.url.encodedPath shouldBe "/Sessions/s1/Playing"
                request.url.queryParameter("playCommand") shouldBe "PlayNow"
                request.url.queryParameter("itemIds") shouldBe "m1"
                request.url.queryParameter("startPositionTicks") shouldBe ticks
            }
        }
    }
})
