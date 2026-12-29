package com.sloan.hestia.library

import com.sloan.hestia.send
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.appendPathSegments
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val IMDB_ID = Regex("tt\\d+")
private val NAMELESS = Regex("Q\\d+")

/** Looks up where titles were filmed in Wikidata, which knows about half of them. */
class FilmingPlaces(private val http: HttpClient, private val server: String = "https://query.wikidata.org") {
    private val json = Json { ignoreUnknownKeys = true }

    /** Returns the places' names, or none when Wikidata doesn't know. May throw [kotlinx.io.IOException]. */
    suspend fun of(imdbId: String): List<String> {
        if (!IMDB_ID.matches(imdbId)) return emptyList()
        val answer = http.send(server) {
            url {
                appendPathSegments("sparql")
                parameters.append(
                    "query",
                    """SELECT DISTINCT ?placeLabel WHERE { ?title wdt:P345 "$imdbId"; wdt:P915 ?place.
                        SERVICE wikibase:label { bd:serviceParam wikibase:language "en". } }""",
                )
            }
            header(HttpHeaders.Accept, "application/sparql-results+json")
            header(HttpHeaders.UserAgent, "Hestia")
        }.bodyAsText()
        return json.decodeFromString<AnswerDto>(answer).results.bindings.map { it.placeLabel.value }.filterNot(NAMELESS::matches)
    }
}

@Serializable
private class AnswerDto(val results: ResultsDto)

@Serializable
private class ResultsDto(val bindings: List<BindingDto>)

@Serializable
private class BindingDto(val placeLabel: ValueDto)

@Serializable
private class ValueDto(val value: String)
