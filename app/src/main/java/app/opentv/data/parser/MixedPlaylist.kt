/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.data.parser

import app.opentv.data.model.Channel
import app.opentv.data.model.Episode
import app.opentv.data.model.Movie
import app.opentv.data.model.Series

/** Classify before live-name normalization removes episode and quality information. */
internal class MixedPlaylist {
    val live = mutableListOf<Channel>()
    val films = mutableListOf<Movie>()
    val shows = linkedMapOf<String, Series>()
    val episodes = mutableMapOf<String, MutableList<Episode>>()

    fun add(c: Channel, keepLive: Boolean) {
        val path = c.streamUrl.substringBefore('|').substringBefore('?').substringBefore('#').lowercase()
        if (keepLive || c.radio || c.tvArchive || "/live/" in path) {
            live.add(c)
            return
        }
        val group = c.categoryId.orEmpty()
        val match = episode.find(c.name)
        if (match != null || "/series/" in path || (seriesGroup.containsMatchIn(group) && video.containsMatchIn(path))) {
            val name = c.name.take(match?.range?.first ?: c.name.length).trimEnd(' ', '-', '|', ':', '.').ifBlank { c.name }
            val id = "m3u:${group.length}:$group:${name.lowercase()}"
            shows.getOrPut(id) {
                Series(sourceId = c.sourceId, seriesId = id, name = name, categoryId = c.categoryId,
                    posterUrl = c.logoUrl, rating = null, year = null, plot = null, providerOrder = c.sortIndex)
            }
            if (shows[id]?.posterUrl.isNullOrBlank() && !c.logoUrl.isNullOrBlank()) {
                shows[id] = shows.getValue(id).copy(posterUrl = c.logoUrl)
            }
            val items = episodes.getOrPut(id) { mutableListOf() }
            items.add(Episode(sourceId = c.sourceId, seriesId = id, episodeId = c.streamId,
                season = match?.groupValues?.get(1)?.toIntOrNull() ?: 1,
                episodeNumber = match?.groupValues?.get(2)?.toIntOrNull() ?: (items.size + 1),
                title = c.name, plot = null, durationSeconds = null, stillUrl = c.logoUrl, streamUrl = c.streamUrl))
        } else if ("/movie/" in path || (video.containsMatchIn(path) && movieGroup.containsMatchIn(group))) {
            films.add(Movie(sourceId = c.sourceId, streamId = c.streamId, name = c.name, categoryId = c.categoryId,
                posterUrl = c.logoUrl, rating = null, year = null, plot = null, durationSeconds = null,
                containerExtension = null, streamUrl = c.streamUrl, providerOrder = c.sortIndex))
        } else {
            live.add(c)
        }
    }

    private companion object {
        val episode = Regex("""(?i)(?<![\p{L}\d])(?:s(?=\d)|(?=\d{1,2}x))(\d{1,2})[ ._-]*[ex](\d{1,4})(?!\d)""")
        val video = Regex("""\.(mp4|mkv|avi|m4v|webm)$""")
        val movieGroup = Regex("""(?i)\b(filmes?|movies?|vod)\b""")
        val seriesGroup = Regex("""(?i)\bs[eé]ries?\b""")
    }
}
