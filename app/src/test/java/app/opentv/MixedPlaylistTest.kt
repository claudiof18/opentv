/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.opentv.core.ServiceLocator
import app.opentv.data.model.Source
import app.opentv.data.model.SourceKind
import app.opentv.data.model.StreamKind
import app.opentv.data.parser.M3uParser
import app.opentv.data.parser.MixedPlaylist
import app.opentv.data.repo.CatalogRepository
import app.opentv.testing.FakeHttpServer
import app.opentv.trakt.forgetOtherTests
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
class MixedPlaylistTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val sample = """
        #EXTM3U
        #EXTINF:-1 group-title="Grupo",Exemplo 1
        https://example.invalid/outros/usuario/senha/1
        #EXTINF:-1 group-title="Filmes",Exemplo 2
        https://example.invalid/outros/usuario/senha/2
        #EXTINF:-1 group-title="Séries",Exemplo 3
        https://example.invalid/outros/usuario/senha/3
        #EXTINF:-1 group-title="Grupo",Exemplo 4
        https://example.invalid/movie/usuario/senha/4.mp4
        #EXTINF:-1 group-title="Grupo",Exemplo 5 1x02
        https://example.invalid/movie/usuario/senha/5.mp4
        #EXTINF:-1 group-title="Séries",Exemplo 6 S01E02
        https://example.invalid/series/usuario/senha/6.mp4
        #EXTINF:-1 group-title="Grupo",Exemplo 7 S01E02
        https://example.invalid/series/usuario/senha/7.mp4
        #EXTINF:-1 group-title="Séries",Exemplo 8 S01E02
        https://example.invalid/series/usuario/senha/8.mkv
    """.trimIndent()

    @Before
    @After
    fun reset() {
        ServiceLocator.resetForTests()
        forgetOtherTests()
        app.deleteDatabase("opentv.db")
        app.deleteSharedPreferences("opentv_settings")
    }

    @Test
    fun importAndRefreshMixedSource() = runBlocking<Unit> {
        val graph = ServiceLocator.get(app)
        val repo = graph.catalogRepository
        val server = FakeHttpServer { FakeHttpServer.Response(200, sample, "audio/x-mpegurl") }
        try {
            val draft = Source(name = "Mixed", kind = SourceKind.M3U, url = "${server.url}/sample.m3u")
            val id = graph.database.sources().insert(draft)
            val source = draft.copy(id = id)
            repeat(2) {
                assertThat(repo.sync(source, 1000L + it)).isEqualTo(CatalogRepository.SyncResult.Success(3, 1, 4))
                assertThat(repo.observeChannels(id).first().map { it.name })
                    .containsExactly("Exemplo 1", "Exemplo 2", "Exemplo 3")
                assertThat(repo.allMovies(id).single().name).isEqualTo("Exemplo 4")
                val shows = repo.allSeries(id)
                assertThat(shows.map { it.name }).containsExactly("Exemplo 5", "Exemplo 6", "Exemplo 7", "Exemplo 8")
                for (show in shows) {
                    val episode = repo.observeEpisodes(id, show.seriesId).first().single()
                    assertThat(episode.season).isEqualTo(1)
                    assertThat(episode.episodeNumber).isEqualTo(2)
                    assertThat(sample).contains(episode.streamUrl)
                }
            }
        } finally {
            server.close()
        }
    }

    @Test
    fun playlistTitleOrderSurvivesRefreshAndFavourites() = runBlocking<Unit> {
        val graph = ServiceLocator.get(app)
        val source = Source(name = "Mixed", kind = SourceKind.M3U, url = "https://example.invalid/playlist")
            .let { it.copy(id = graph.database.sources().insert(it)) }
        fun entries(reversed: Boolean): List<app.opentv.data.model.Channel> {
            val items = listOf(
                "#EXTINF:-1 group-title=\"Films\",Zulu\nhttps://example.invalid/movie/1.mp4",
                "#EXTINF:-1 group-title=\"Films\",Alpha\nhttps://example.invalid/movie/2.mp4",
                "#EXTINF:-1 group-title=\"Shows\",Zulu S01E01\nhttps://example.invalid/series/1.mp4",
                "#EXTINF:-1 group-title=\"Shows\",Alpha S01E01\nhttps://example.invalid/series/2.mp4",
            )
            return M3uParser.parse("#EXTM3U\n" + (if (reversed) items.reversed() else items).joinToString("\n"), source.id).channels
        }
        graph.catalogRepository.storePlaylistCopy(source, entries(false), 1000)
        val before = graph.catalogRepository.allMovies(source.id).single { it.name == "Zulu" }
        graph.database.movies().setFavourite(before.id, true)
        graph.catalogRepository.storePlaylistCopy(source, entries(true), 2000)
        val movies = graph.catalogRepository.allMovies(source.id).sortedBy { it.providerOrder }
        val shows = graph.catalogRepository.allSeries(source.id).sortedBy { it.providerOrder }
        assertThat(movies.map { it.name }).containsExactly("Alpha", "Zulu").inOrder()
        assertThat(shows.map { it.name }).containsExactly("Alpha", "Zulu").inOrder()
        assertThat(movies.last().id).isEqualTo(before.id)
        assertThat(movies.last().favourite).isTrue()
    }

    @Test
    fun playlistCategoriesKeepFirstAppearanceOrderAfterRefresh() = runBlocking<Unit> {
        val text = """
            #EXTM3U
            #EXTINF:-1 group-title="Zebra",First
            https://example.invalid/movie/1.mp4
            #EXTINF:-1 group-title="Alpha",Second
            https://example.invalid/movie/2.mp4
        """.trimIndent()
        val graph = ServiceLocator.get(app)
        val server = FakeHttpServer { FakeHttpServer.Response(200, text, "audio/x-mpegurl") }
        try {
            val draft = Source(name = "Mixed", kind = SourceKind.M3U, url = "${server.url}/sample.m3u")
            val source = draft.copy(id = graph.database.sources().insert(draft))
            repeat(2) {
                graph.catalogRepository.sync(source, 1000L + it)
                assertThat(graph.catalogRepository.observeCategories(StreamKind.MOVIE).first().map { it.name })
                    .containsExactly("Zebra", "Alpha").inOrder()
            }
        } finally { server.close() }
    }

    @Test
    fun keepProtectedStreamsAndGroupEpisodes() {
        val entries = M3uParser.parse(sample, 1L).channels
        val mixed = MixedPlaylist()
        mixed.add(entries[3], true)
        mixed.add(entries[4].copy(streamUrl = "https://example.invalid/live/5"), false)
        mixed.add(entries.last(), false)
        mixed.add(entries.last().copy(name = "Exemplo 8 S02E03", streamId = "next"), false)
        assertThat(mixed.live).hasSize(2)
        assertThat(mixed.shows).hasSize(1)
        assertThat(mixed.episodes.values.single().map { it.season }).containsExactly(1, 2)
    }

    @Test
    fun seriesUsesAnAvailablePosterFromLaterEpisodes() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 group-title="Shows",Example S01E01
            https://example.invalid/series/1.mp4
            #EXTINF:-1 tvg-logo="https://example.invalid/poster.jpg" group-title="Shows",Example S01E02
            https://example.invalid/series/2.mp4
        """.trimIndent()
        val catalog = MixedPlaylist()
        M3uParser.parse(playlist, 1L).channels.forEach { catalog.add(it, false) }
        assertThat(catalog.shows.values.single().posterUrl).isEqualTo("https://example.invalid/poster.jpg")
    }

    @Test
    fun largeSyntheticCatalogueKeepsAllEntries() {
        val text = buildString {
            appendLine("#EXTM3U")
            repeat(10_000) { i ->
                appendLine("#EXTINF:-1 group-title=\"Filmes\",TV $i")
                appendLine("https://example.invalid/other/$i")
                appendLine("#EXTINF:-1,Film $i")
                appendLine("https://example.invalid/movie/$i.mp4")
                repeat(3) { episode ->
                    appendLine("#EXTINF:-1,Show $i S01E0${episode + 1}")
                    appendLine("https://example.invalid/series/$i/$episode.mkv")
                }
            }
        }
        val catalog = MixedPlaylist()
        M3uParser.parse(text, 1L).channels.forEach { catalog.add(it, false) }
        assertThat(catalog.live).hasSize(10_000)
        assertThat(catalog.films).hasSize(10_000)
        assertThat(catalog.shows).hasSize(10_000)
        assertThat(catalog.episodes.values.all { it.size == 3 }).isTrue()
    }

    @Test
    fun sharedGuideIdDoesNotDiscardDifferentMovieAddresses() {
        val entry = "#EXTINF:-1 tvg-id=\"same\" group-title=\"Films\",Title"
        val list = listOf(1, 2, 2, 3, 4).joinToString("\n") { "$entry\nhttps://example.invalid/movie/$it.mp4" }
        val channels = M3uParser.parse(list, 1L).channels
        assertThat(channels.map { it.streamUrl }.distinct()).hasSize(4)
    }
}
