/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import app.opentv.R
import app.opentv.core.ServiceLocator
import app.opentv.core.AppSettings
import app.opentv.data.model.Category
import app.opentv.data.model.Movie
import app.opentv.data.model.PlaybackPosition
import app.opentv.data.model.Series
import app.opentv.data.model.Source
import app.opentv.data.model.SourceKind
import app.opentv.data.model.StreamKind
import app.opentv.testing.ComposeScreen
import app.opentv.ui.vod.MoviesScreen
import app.opentv.ui.vod.SeriesScreen
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The rows on Movies and Shows keep to the provider that was chosen there. Up to 0.15.8 only the
 * list of categories did: someone with a server of their own next to a provider's forty thousand
 * films could not look at their own.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33], qualifiers = "w411dp-h891dp")
class VodRowsTest {

    @get:Rule
    val screen = ComposeScreen()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val graph get() = ServiceLocator.get(app)
    private val watching = CoroutineScope(Dispatchers.Main)
    private lateinit var vm: VodViewModel
    private val added = mutableListOf<Long>()
    private var provider = 0L
    private var server = 0L

    @Before
    fun setUp() = runBlocking<Unit> {
        val db = graph.database
        provider = add("Provider", SourceKind.XTREAM)
        server = add("Attic", SourceKind.JELLYFIN)
        db.movies().upsertAll(listOf(film(provider, "p1"), film(provider, "p2"), film(server, "s1"), film(server, "s2")))
        db.series().upsertAll(listOf(show(provider, "ps"), show(server, "ss")))
        for (id in listOf("p2", "s2")) begun(id)
        vm = VodViewModel(app)
        // The rows are only kept up while a screen looks at them.
        for (flow in listOf(vm.recentlyAddedMovies, vm.recentlyAddedSeries, vm.continueWatchingMovies)) {
            watching.launch { (flow as StateFlow<*>).collect {} }
        }
    }

    @After
    fun tearDown() = runBlocking<Unit> {
        watching.cancel()
        if (::vm.isInitialized) vm.viewModelScope.cancel()
        for (id in added) {
            graph.database.movies().deleteForSource(id)
            graph.database.series().deleteForSource(id)
            graph.database.categories().deleteForSource(id)
            graph.database.sources().delete(id)
        }
        graph.settings.showAllCategories(StreamKind.MOVIE)
        graph.settings.setVodCategorySort(AppSettings.VodCategorySort.PROVIDER)
        graph.playbackPositions.deleteForProfile(graph.settings.activeProfileId.value)
        ServiceLocator.resetForTests()
    }

    private suspend fun add(name: String, kind: SourceKind): Long =
        graph.database.sources().insert(Source(name = name, kind = kind, url = "http://${name.replace(' ', '-')}.example")).also { added += it }

    @Test
    fun `category contents switch between provider and alphabetic order`() = runBlocking<Unit> {
        graph.database.movies().upsertAll(listOf(
            film(provider, "z").copy(name = "Zulu", providerOrder = 0),
            film(provider, "a").copy(name = "Alpha", providerOrder = 1),
        ))
        graph.database.series().upsertAll(listOf(
            show(provider, "z").copy(name = "Zulu", providerOrder = 0),
            show(provider, "a").copy(name = "Alpha", providerOrder = 1),
        ))
        vm.selectVodSource(provider)
        vm.selectMovieCategory("1")
        vm.selectSeriesCategory("1")
        watching.launch { vm.movies.collect {} }
        watching.launch { vm.series.collect {} }
        graph.settings.setVodCategorySort(AppSettings.VodCategorySort.PROVIDER)
        screen.until("provider order") {
            vm.movies.value.filter { it.streamId in setOf("z", "a") }.map { it.streamId } == listOf("z", "a") &&
                vm.series.value.filter { it.seriesId in setOf("z", "a") }.map { it.seriesId } == listOf("z", "a")
        }
        graph.settings.setVodCategorySort(AppSettings.VodCategorySort.ALPHABETICAL)
        screen.until("alphabetic order") {
            vm.movies.value.filter { it.streamId in setOf("z", "a") }.map { it.streamId } == listOf("a", "z") &&
                vm.series.value.filter { it.seriesId in setOf("z", "a") }.map { it.seriesId } == listOf("a", "z")
        }
    }

    @Test
    fun shelvesWaitForTheSelectedScreen() {
        screen.until("local titles available") { vm.recentlyAddedMovies.value.isNotEmpty() }
        assertThat(vm.recommendedMovies.value).isEmpty()
        assertThat(vm.movieGenreRows.value).isEmpty()
        assertThat(vm.seriesGenreRows.value).isEmpty()
        screen.show { Shows() }
        screen.until("only show genres") { vm.seriesGenreRows.value.isNotEmpty() }
        assertThat(vm.movieGenreRows.value).isEmpty()
        assertThat(vm.recommendedMovies.value).isEmpty()
    }

    @Test
    fun `phone picker opens favourites and recent lists for the selected provider`() = runBlocking<Unit> {
        screen.show { Movies() }
        screen.press("Category: All")
        screen.until("shortcuts in the picker") { "Favourites" in screen.texts() && "Recently added" in screen.texts() }
        screen.press("Favourites")
        screen.until("empty favourites") { screen.activity.getString(R.string.addon_empty_list) in screen.texts() }
        val film = graph.database.movies().all().single { it.streamId == "s1" }
        graph.database.movies().setFavourite(film.id, true)
        screen.until("favourite is shown") { "Film s1" in screen.texts() }
        vm.selectVodSource(provider)
        screen.until("other provider has no favourite") { screen.activity.getString(R.string.addon_empty_list) in screen.texts() }
        screen.press("Category: Favourites")
        screen.press("Recently added")
        screen.until("the provider's recently added movies") { "Film p1" in screen.texts() && "Film p2" in screen.texts() }
        assertThat(screen.texts()).doesNotContain("Film s1")
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-hdpi")
    fun `television rail exposes the shortcuts without selecting a provider`() {
        screen.show {
            MoviesScreen(onOpenMovie = {}, onResume = { _, _, _ -> }, onOpenSearch = {},
                hasSources = false, isSyncing = false, isTelevision = true, viewModel = vm)
        }
        screen.until("shortcuts in the rail") { "Favourites" in screen.texts() && "Recently added" in screen.texts() }
        screen.press("Favourites")
        screen.until("empty favourites") { screen.activity.getString(R.string.addon_empty_list) in screen.texts() }
        assertThat(vm.selectedVodSource.value).isNull()
    }

    @Test
    fun `cursor shelves match the full catalogue ranking and genre limits`() = runBlocking<Unit> {
        graph.database.movies().upsertAll((1..150).map { i ->
            film(provider, "extra$i").copy(
                genre = if (i % 3 == 0) "Drama, Action" else "Comedy",
                rating = (i % 11).toDouble(),
                addedMillis = i.toLong(),
            )
        })
        val catalog = graph.catalogRepository
        val movies = catalog.allMovies(provider)
        for (profile in listOf(graph.settings.activeProfileId.value, -1L)) {
            val (recommended, genres) = catalog.movieHome(profile, provider)
            assertThat(recommended).isEqualTo(catalog.recommendedMoviesFrom(movies, profile))
            assertThat(genres).isEqualTo(catalog.moviesByGenreFrom(movies))
        }
    }

    @Test
    fun `without a choice every provider is shown`() {
        shows("p1", "p2", "s1", "s2")
    }

    @Test
    fun `choosing a provider keeps every row to it`() {
        vm.selectVodSource(server)
        shows("s1", "s2")
        assertThat(vm.recentlyAddedSeries.value.map { it.seriesId }).containsExactly("ss")
        assertThat(vm.seriesGenreRows.value).isEmpty()
        val seriesWatcher = watching.launch { vm.watchHomeFeeds(StreamKind.SERIES) }
        screen.until("series opened") { vm.seriesGenreRows.value.flatMap { it.items }.map { it.seriesId } == listOf("ss") }
        seriesWatcher.cancel()

        vm.selectVodSource(provider)
        shows("p1", "p2")

        vm.selectVodSource(null)
        shows("p1", "p2", "s1", "s2")
    }

    @Test
    fun `going from one to another and back at once leaves the last choice filled in`() {
        vm.selectVodSource(server)
        shows("s1", "s2")
        vm.selectVodSource(provider)
        vm.selectVodSource(server)
        shows("s1", "s2")
    }

    @Test
    fun `a provider that is switched off is in none of the rows`() {
        runBlocking { graph.database.sources().byId(provider)!!.let { graph.database.sources().update(it.copy(enabled = false)) } }
        watchMovies()
        screen.until("the genre rows leave it out") { genres() == setOf("s1", "s2") }
        screen.until("the newest leave it out") { vm.recentlyAddedMovies.value.map { it.streamId }.toSet() == setOf("s1", "s2") }
        screen.until("nothing of it is there to carry on with") { vm.continueWatchingMovies.value.map { it.title } == listOf("Film s2") }
    }

    @Test
    fun `hiding a category takes its films off the page that is open, and showing it brings them back`() {
        runBlocking { graph.database.categories().upsertAll(listOf(Category("1", provider, "Films", StreamKind.MOVIE))) }
        shows("p1", "p2", "s1", "s2")

        graph.settings.toggleCategoryHidden(StreamKind.MOVIE, "$provider:1")
        screen.until("the genre rows leave it out") { genres() == setOf("s1", "s2") }
        screen.until("the newest leave it out") { vm.recentlyAddedMovies.value.map { it.streamId }.toSet() == setOf("s1", "s2") }
        screen.until("nothing from it is recommended") { vm.recommendedMovies.value.map { it.streamId } == listOf("s1") }
        // Somebody is in the middle of this one.
        assertThat(vm.continueWatchingMovies.value.map { it.title.takeLast(2) }).containsExactly("p2", "s2")

        graph.settings.toggleCategoryHidden(StreamKind.MOVIE, "$provider:1")
        shows("p1", "p2", "s1", "s2")
    }

    @Test
    fun `the choice falls away with the provider`() {
        vm.selectVodSource(server)
        shows("s1", "s2")
        runBlocking {
            graph.database.movies().deleteForSource(server)
            graph.database.sources().delete(server)
        }
        screen.until("no provider is chosen any more") { vm.selectedVodSource.value == null }
        screen.until("the other films are back") { genres() == setOf("p1", "p2") }
    }

    /**
     * What to carry on with is worked out film by film, so its row often comes after the others. It
     * belongs above them, and used to be put there beyond the edge of the screen.
     */
    @Test
    fun `a row that comes late is seen all the same`() {
        runBlocking { graph.playbackPositions.deleteForProfile(graph.settings.activeProfileId.value) }
        screen.show { Movies() }
        screen.until("the page is there") { "Recently added" in screen.texts() }
        assertThat(screen.texts()).doesNotContain("Continue watching")

        runBlocking { begun("s2") }
        screen.until("there is something to carry on with") { vm.continueWatchingMovies.value.isNotEmpty() }
        screen.settle()
        assertThat(screen.texts()).contains("Continue watching")
    }

    @Test
    fun `the provider that is chosen can be seen among many`() {
        val last = runBlocking {
            repeat(12) { add("Provider $it", SourceKind.XTREAM) }
            add("The last one", SourceKind.XTREAM)
        }
        screen.show { Movies() }
        screen.until("the providers are there") { "Provider" in screen.texts() }
        assertThat(screen.texts()).doesNotContain("The last one")

        vm.selectVodSource(last)
        screen.settle()
        assertThat(screen.texts()).contains("The last one")
    }

    @Test
    fun `only providers with films are offered on Movies, and with shows on Shows`() {
        runBlocking {
            add("Playlist", SourceKind.M3U)
            add("Tuner", SourceKind.HDHOMERUN)
            graph.database.sources().setContent(server, live = true, movies = true, series = false)
        }
        var showsPage by mutableStateOf(false)
        screen.show { if (showsPage) Shows() else Movies() }
        screen.until("the providers are there") { "Attic" in screen.texts() && "Provider" in screen.texts() }
        assertThat(screen.texts()).containsNoneOf("Playlist", "Tuner")
        vm.selectVodSource(server)
        shows("s1", "s2")

        // The two pages share the choice. This one has no shows, and nobody could tell why the page is empty.
        showsPage = true
        screen.until("no provider is chosen any more") { vm.selectedVodSource.value == null }
        screen.until("the other one's shows are there") { "Show ps" in screen.texts() }
        assertThat(screen.texts()).doesNotContain("Attic")
    }

    @Composable
    private fun Movies() = MoviesScreen(
        onOpenMovie = {}, onResume = { _, _, _ -> }, onOpenSearch = {}, hasSources = false, isSyncing = false, viewModel = vm,
    )

    @Composable
    private fun Shows() = SeriesScreen(
        onOpenSeries = {}, onResume = { _, _, _ -> }, onOpenSearch = {}, hasSources = false, isSyncing = false, viewModel = vm,
    )

    /** Somebody has watched a minute of film [id]. */
    private suspend fun begun(id: String) {
        val film = graph.database.movies().all().single { it.streamId == id }
        val now = System.currentTimeMillis()
        graph.playbackPositions.upsert(PlaybackPosition(graph.settings.activeProfileId.value, "movie:${film.id}", 60_000, 6_000_000, now))
    }

    /** Every row of films together shows just [ids]: the newest, by genre, what to carry on with, and what to watch. */
    private val movieWatcher by lazy { watching.launch { vm.watchHomeFeeds(StreamKind.MOVIE) } }
    private fun watchMovies() { movieWatcher.start() }

    private fun shows(vararg ids: String) {
        watchMovies()
        val all = ids.toSet()
        screen.until("newest") { vm.recentlyAddedMovies.value.map { it.streamId }.toSet() == all }
        screen.until("by genre") { genres() == all }
        screen.until("done working it out") { !vm.homeFeedsLoading.value }
        screen.until("carry on") { vm.continueWatchingMovies.value.map { it.title.takeLast(2) }.toSet() == all.filter { it.endsWith("2") }.toSet() }
        screen.until("recommended") { vm.recommendedMovies.value.map { it.streamId }.toSet() == all.filter { it.endsWith("1") }.toSet() }
    }

    private fun genres() = vm.movieGenreRows.value.flatMap { it.items }.map { it.streamId }.toSet()

    private fun film(source: Long, id: String) = Movie(
        sourceId = source, streamId = id, name = "Film $id", categoryId = "1", posterUrl = null, rating = 7.0, year = 1922,
        plot = null, durationSeconds = 6000, containerExtension = "mkv", streamUrl = "http://$source.example/$id", genre = "Drama",
        addedMillis = 1_000,
    )

    private fun show(source: Long, id: String) = Series(
        sourceId = source, seriesId = id, name = "Show $id", categoryId = "1", posterUrl = null, rating = 7.0, year = 1922,
        plot = null, genre = "Drama", addedMillis = 1_000,
    )
}
