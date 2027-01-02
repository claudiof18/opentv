/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui.vod

import android.app.Application
import androidx.compose.material3.Text
import androidx.test.core.app.ApplicationProvider
import app.opentv.R
import app.opentv.core.AppSettings
import app.opentv.data.model.Episode
import app.opentv.testing.ComposeScreen
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33], qualifiers = "w960dp-h540dp-land-television-hdpi")
class WideVodDetailsTest {
    @get:Rule val screen = ComposeScreen()
    private val settings get() = AppSettings.get(ApplicationProvider.getApplicationContext())

    @After fun cleanUp() { settings.setVodPreviewEnabled(false) }

    @Test fun episodeChoicePlaysDirectlyWhenPreviewIsOff() {
        settings.setVodPreviewEnabled(false)
        val played = mutableListOf<Long>()
        val one = episode(1, 1, 1)
        val two = episode(2, 2, 2)
        screen.show {
            DetailBackdrop(
                title = "Example show", posterUrl = null, backdropUrl = null, meta = "2024",
                previewUrl = one.streamUrl, previewMediaKey = "ep:1", previewEpisodes = listOf(two, one),
                onPreviewEpisodePlay = { played.add(it.id) }, wideInfo = { Text("Example synopsis") },
            ) { Text("Action") }
        }
        val season1 = screen.activity.getString(R.string.vod_season, 1)
        val season2 = screen.activity.getString(R.string.vod_season, 2)
        val episode1 = screen.activity.getString(R.string.vod_episode, 1)
        val episode2 = screen.activity.getString(R.string.vod_episode, 2)
        assertThat(screen.texts()).containsAtLeast(season1, season2, episode1, "Example synopsis")
        assertThat(screen.texts()).doesNotContain(episode2)
        screen.press(season2)
        assertThat(screen.texts()).contains(episode2)
        assertThat(screen.texts()).doesNotContain(episode1)
        screen.press(episode2)
        assertThat(played).containsExactly(2L)
    }

    private fun episode(id: Long, season: Int, number: Int) = Episode(
        id = id, sourceId = 1, seriesId = "show", episodeId = "$id", season = season,
        episodeNumber = number, title = "", plot = null, durationSeconds = null, stillUrl = null,
        streamUrl = "https://example.invalid/episode/$id",
    )
}
