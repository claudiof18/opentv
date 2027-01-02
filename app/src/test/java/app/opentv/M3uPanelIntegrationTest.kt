/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.opentv.core.AppSettings
import app.opentv.core.ServiceLocator
import app.opentv.data.model.Source
import app.opentv.data.model.SourceKind
import app.opentv.data.model.StreamKind
import app.opentv.data.model.Series
import app.opentv.data.model.Movie
import app.opentv.data.model.Episode
import app.opentv.data.parser.M3uParser
import app.opentv.testing.FakeHttpServer
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33])
class M3uPanelIntegrationTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before @After fun reset() {
        ServiceLocator.resetForTests()
        app.deleteDatabase("opentv.db")
        app.deleteSharedPreferences("opentv_settings")
    }

    @Test fun `automatically adds provider category and episodes without replacing playlist records`() = runBlocking<Unit> {
        val server = FakeHttpServer { req ->
            val body = when (req.query["action"]) {
                "get_series_categories" -> """[{"category_id":"99","category_name":"Original"}]"""
                "get_series" -> """[{"series_id":42,"name":"Panel show","category_id":"99","cover":"https://example.invalid/art.jpg","rating":"8.2"}]"""
                "get_series_info" -> """{"info":{"plot":"Description"},"episodes":{"1":[{"id":"17","episode_num":1,"title":"Episode 1","container_extension":"mp4"}]}}"""
                else -> "[]"
            }
            FakeHttpServer.Response(200, body)
        }
        try {
            val graph = ServiceLocator.get(app)
            val draft = Source(name = "List", kind = SourceKind.M3U, url = "/local/list.m3u")
            val source = draft.copy(id = graph.database.sources().insert(draft))
            val playlist = "#EXTM3U\n#EXTINF:-1 group-title=\"Original\",Original S01E01\n${server.url}/series/u/p/1.mp4"
            graph.catalogRepository.storePlaylistCopy(source, M3uParser.parse(playlist, source.id).channels, 1)
            val original = graph.catalogRepository.allSeries(source.id).single()
            graph.database.series().setFavourite(original.id, true)
            repeat(2) { assertThat(graph.catalogRepository.enrichM3uMetadata(source, StreamKind.SERIES)).isTrue() }
            val all = graph.catalogRepository.allSeries(source.id)
            assertThat(all.single { it.seriesId == original.seriesId }.id).isEqualTo(original.id)
            assertThat(all.single { it.seriesId == original.seriesId }.favourite).isTrue()
            val extra = all.single { it.categoryId == "panel:99" }
            assertThat(graph.catalogRepository.seriesDetail(extra.id)?.plot).isEqualTo("Description")
            assertThat(extra.rating).isEqualTo(8.2)
            assertThat(graph.catalogRepository.observeSeries("panel:99", source.id).first().map { it.id })
                .containsAtLeast(original.id, extra.id)
            assertThat(graph.catalogRepository.observeCategories(StreamKind.SERIES).first().map { it.name }).contains("Original")
            graph.catalogRepository.ensureEpisodes(source, extra.seriesId)
            assertThat(graph.catalogRepository.observeEpisodes(source.id, extra.seriesId).first()).hasSize(1)
            assertThat(graph.catalogRepository.observeEpisodes(source.id, original.seriesId).first()).hasSize(1)
        } finally { server.close() }
    }

    @Test fun `same provider title remains in both categories across refresh and episodes`() = runBlocking<Unit> {
        val server = FakeHttpServer { req ->
            val body = when (req.query["action"]) {
                "get_series_categories" -> """[{"category_id":"one","category_name":"First"},{"category_id":"two","category_name":"Second"}]"""
                "get_series" -> """[{"series_id":"show-42","name":"Shared show","category_id":"one"},{"series_id":"show-42","name":"Shared show","category_id":"two"}]"""
                "get_series_info" -> """{"info":{"plot":"Series description"},"episodes":{"1":[{"id":"episode-17","episode_num":1,"title":"Episode","container_extension":"mp4"}]}}"""
                "get_vod_categories" -> """[{"category_id":"one","category_name":"First"},{"category_id":"two","category_name":"Second"}]"""
                "get_vod_streams" -> """[{"stream_id":"film-8","name":"Shared film","category_id":"one","container_extension":"mp4"},{"stream_id":"film-8","name":"Shared film","category_id":"two","container_extension":"mp4"}]"""
                "get_vod_info" -> """{"info":{"plot":"Movie description"}}"""
                else -> "[]"
            }
            FakeHttpServer.Response(200, body)
        }
        try {
            val graph = ServiceLocator.get(app)
            val draft = Source(name = "List", kind = SourceKind.M3U, url = "${server.url}/get.php?username=u&password=p")
            val source = draft.copy(id = graph.database.sources().insert(draft))
            assertThat(graph.catalogRepository.enrichM3uMetadata(source, StreamKind.SERIES)).isTrue()
            assertThat(graph.catalogRepository.enrichM3uMetadata(source, StreamKind.MOVIE)).isTrue()

            val shows = graph.catalogRepository.allSeries(source.id).associateBy { it.categoryId }
            val films = graph.catalogRepository.allMovies(source.id).associateBy { it.categoryId }
            assertThat(shows.keys).containsExactly("panel:one", "panel:two")
            assertThat(films.keys).containsExactly("panel:one", "panel:two")
            val first = shows.getValue("panel:one")
            val second = shows.getValue("panel:two")
            assertThat(first.id).isNotEqualTo(second.id)
            assertThat(first.seriesId).isNotEqualTo(second.seriesId)
            assertThat(films.getValue("panel:one").streamId).isNotEqualTo(films.getValue("panel:two").streamId)
            graph.database.series().setFavourite(first.id, true)
            graph.database.movies().setFavourite(films.getValue("panel:one").id, true)
            assertThat(graph.catalogRepository.seriesDetail(first.id)?.plot).isEqualTo("Series description")
            assertThat(graph.catalogRepository.movieDetail(films.getValue("panel:one").id)?.plot).isEqualTo("Movie description")
            graph.catalogRepository.ensureEpisodes(source, first.seriesId)
            graph.catalogRepository.ensureEpisodes(source, second.seriesId)
            val firstEpisode = graph.catalogRepository.observeEpisodes(source.id, first.seriesId).first().single()
            val secondEpisode = graph.catalogRepository.observeEpisodes(source.id, second.seriesId).first().single()
            assertThat(firstEpisode.id).isNotEqualTo(secondEpisode.id)
            assertThat(firstEpisode.episodeId).isNotEqualTo(secondEpisode.episodeId)
            assertThat(firstEpisode.streamUrl).endsWith("/series/u/p/episode-17.mp4")
            assertThat(secondEpisode.streamUrl).isEqualTo(firstEpisode.streamUrl)
            assertThat(server.requests.any { it.query["action"] == "get_series_info" && it.query["series_id"] == "show-42" }).isTrue()
            assertThat(server.requests.any { it.query["action"] == "get_vod_info" && it.query["vod_id"] == "film-8" }).isTrue()

            assertThat(graph.catalogRepository.enrichM3uMetadata(source, StreamKind.SERIES)).isTrue()
            assertThat(graph.catalogRepository.enrichM3uMetadata(source, StreamKind.MOVIE)).isTrue()
            val refreshedShows = graph.catalogRepository.allSeries(source.id).associateBy { it.categoryId }
            val refreshedFilms = graph.catalogRepository.allMovies(source.id).associateBy { it.categoryId }
            assertThat(refreshedShows.getValue("panel:one").id).isEqualTo(first.id)
            assertThat(refreshedShows.getValue("panel:one").favourite).isTrue()
            assertThat(refreshedFilms.getValue("panel:one").id).isEqualTo(films.getValue("panel:one").id)
            assertThat(refreshedFilms.getValue("panel:one").favourite).isTrue()
            graph.catalogRepository.ensureEpisodes(source, first.seriesId)
            assertThat(graph.catalogRepository.observeEpisodes(source.id, first.seriesId).first().single().id).isEqualTo(firstEpisode.id)
        } finally { server.close() }
    }

    @Test fun `legacy panel entries keep favourites and episode identities`() = runBlocking<Unit> {
        val server = FakeHttpServer { req ->
            val body = when (req.query["action"]) {
                "get_series_categories", "get_vod_categories" -> """[{"category_id":"one","category_name":"First"},{"category_id":"two","category_name":"Second"}]"""
                "get_series" -> """[{"series_id":"42","name":"Show","category_id":"one"},{"series_id":"42","name":"Show","category_id":"two"}]"""
                "get_vod_streams" -> """[{"stream_id":"8","name":"Film","category_id":"one"},{"stream_id":"8","name":"Film","category_id":"two"}]"""
                "get_series_info" -> """{"info":{},"episodes":{"1":[{"id":"17","episode_num":1,"title":"Episode","container_extension":"mp4"}]}}"""
                else -> "[]"
            }
            FakeHttpServer.Response(200, body)
        }
        try {
            val graph = ServiceLocator.get(app)
            val draft = Source(name = "List", kind = SourceKind.M3U, url = "${server.url}/get.php?username=u&password=p")
            val source = draft.copy(id = graph.database.sources().insert(draft))
            val shows = graph.database.series()
            val films = graph.database.movies()
            val episodes = graph.database.episodes()
            shows.upsertAll(listOf(Series(sourceId = source.id, seriesId = "panel:42", name = "Show",
                categoryId = "panel:one", posterUrl = null, rating = null, year = null, plot = null, favourite = true)))
            films.upsertAll(listOf(Movie(sourceId = source.id, streamId = "panel:8", name = "Film",
                categoryId = "panel:one", posterUrl = null, rating = null, year = null, plot = null,
                durationSeconds = null, containerExtension = null, streamUrl = "${server.url}/movie/u/p/8.mp4", favourite = true)))
            episodes.upsertAll(listOf(Episode(sourceId = source.id, seriesId = "panel:42", episodeId = "17",
                season = 1, episodeNumber = 1, title = "Episode", plot = null, durationSeconds = null,
                stillUrl = null, streamUrl = "${server.url}/series/u/p/17.mp4")))
            val oldShow = shows.byProviderId(source.id, "panel:42")!!
            val oldFilm = films.byStreamIds(source.id, listOf("panel:8")).single()
            val oldEpisode = episodes.observeForSeries(source.id, oldShow.seriesId).first().single()
            assertThat(graph.catalogRepository.enrichM3uMetadata(source, StreamKind.SERIES)).isTrue()
            assertThat(graph.catalogRepository.enrichM3uMetadata(source, StreamKind.MOVIE)).isTrue()
            val refreshedShow = shows.byProviderId(source.id, "panel:42")!!
            val refreshedFilm = films.byStreamIds(source.id, listOf("panel:8")).single()
            assertThat(refreshedShow.id).isEqualTo(oldShow.id)
            assertThat(refreshedShow.favourite).isTrue()
            assertThat(refreshedFilm.id).isEqualTo(oldFilm.id)
            assertThat(refreshedFilm.favourite).isTrue()
            val otherShow = graph.catalogRepository.allSeries(source.id).single { it.categoryId == "panel:two" }
            assertThat(otherShow.id).isNotEqualTo(oldShow.id)
            graph.catalogRepository.ensureEpisodes(source, oldShow.seriesId)
            graph.catalogRepository.ensureEpisodes(source, otherShow.seriesId)
            assertThat(episodes.observeForSeries(source.id, oldShow.seriesId).first().single().id).isEqualTo(oldEpisode.id)
            assertThat(episodes.observeForSeries(source.id, otherShow.seriesId).first().single().id).isNotEqualTo(oldEpisode.id)
        } finally { server.close() }
    }

    @Test fun `xtream retains a show in multiple provider categories`() = runBlocking<Unit> {
        val server = FakeHttpServer { req ->
            val body = when (req.query["action"]) {
                "get_series_categories" -> """[{"category_id":"one","category_name":"First"},{"category_id":"two","category_name":"Second"}]"""
                "get_series" -> """[{"series_id":"42","name":"Show","category_id":"one"},{"series_id":"42","name":"Show","category_id":"two"}]"""
                "get_series_info" -> """{"info":{"plot":"Description"},"episodes":{"1":[{"id":"17","episode_num":1,"title":"Episode","container_extension":"mp4"}]}}"""
                else -> "[]"
            }
            FakeHttpServer.Response(200, body)
        }
        try {
            val graph = ServiceLocator.get(app)
            val draft = Source(name = "Panel", kind = SourceKind.XTREAM, url = server.url, username = "u", password = "p", syncMovies = false)
            val source = draft.copy(id = graph.database.sources().insert(draft))
            graph.catalogRepository.syncVod(source, 1)
            val first = graph.catalogRepository.allSeries(source.id).single { it.categoryId == "one" }
            val second = graph.catalogRepository.allSeries(source.id).single { it.categoryId == "two" }
            assertThat(first.seriesId).isNotEqualTo(second.seriesId)
            graph.database.series().setFavourite(first.id, true)
            assertThat(graph.catalogRepository.seriesDetail(second.id)?.plot).isEqualTo("Description")
            graph.catalogRepository.ensureEpisodes(source, first.seriesId)
            graph.catalogRepository.ensureEpisodes(source, second.seriesId)
            assertThat(graph.catalogRepository.observeEpisodes(source.id, first.seriesId).first()).hasSize(1)
            assertThat(graph.catalogRepository.observeEpisodes(source.id, second.seriesId).first()).hasSize(1)
            graph.catalogRepository.syncVod(source, 2)
            assertThat(graph.catalogRepository.allSeries(source.id).single { it.categoryId == "one" }.favourite).isTrue()
        } finally { server.close() }
    }

    @Test fun `playlist batch preserves episode identities on refresh`() = runBlocking<Unit> {
        val graph = ServiceLocator.get(app)
        val draft = Source(name = "List", kind = SourceKind.M3U, url = "/local/list.m3u")
        val source = draft.copy(id = graph.database.sources().insert(draft))
        val episodes = graph.database.episodes()
        fun episode(show: String, number: String) = Episode(
            sourceId = source.id, seriesId = show, episodeId = number, season = 1,
            episodeNumber = 1, title = "Episode", plot = null, durationSeconds = null,
            stillUrl = null, streamUrl = "https://example.invalid/$number.mp4",
        )
        val incoming = mapOf("show-a" to listOf(episode("show-a", "1")), "show-b" to listOf(episode("show-b", "2")))
        episodes.storePlaylistBatch(source.id, incoming)
        val before = episodes.observeForSeries(source.id, "show-a").first().single().id
        episodes.storePlaylistBatch(source.id, incoming)
        assertThat(episodes.observeForSeries(source.id, "show-a").first().single().id).isEqualTo(before)
        assertThat(episodes.observeForSeries(source.id, "show-b").first()).hasSize(1)
    }

    @Test fun `credentials never follow a panel redirect to another origin`() = runBlocking<Unit> {
        val destination = FakeHttpServer { FakeHttpServer.Response(200, "[]") }
        val server = FakeHttpServer { FakeHttpServer.Response(302, headers = mapOf("Location" to "${destination.url}/player_api.php")) }
        try {
            val graph = ServiceLocator.get(app)
            val draft = Source(name = "List", kind = SourceKind.M3U, url = "${server.url}/get.php?username=u&password=p")
            val source = draft.copy(id = graph.database.sources().insert(draft))
            assertThat(graph.catalogRepository.enrichM3uMetadata(source, StreamKind.SERIES)).isFalse()
            assertThat(server.requests).isNotEmpty()
            assertThat(destination.requests).isEmpty()
        } finally {
            server.close()
            destination.close()
        }
    }
}
