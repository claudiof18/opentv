/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.data.repo

import app.opentv.data.model.Source
import app.opentv.data.model.SourceKind
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Stable per-category identity; a panel may repeat a single title in many categories. */
internal fun panelItemId(categoryId: String?, remoteId: String): String {
    val category = categoryId.orEmpty()
    return "panel:v2:${category.length}:$category:$remoteId"
}

/** Reverse a panel identity for API calls; legacy `panel:<id>` records remain readable. */
internal fun panelRemoteId(value: String): String? {
    if (!value.startsWith("panel:")) return null
    val raw = value.removePrefix("panel:")
    if (!raw.startsWith("v2:")) return raw.takeIf { it.isNotEmpty() }
    val rest = raw.removePrefix("v2:")
    val separator = rest.indexOf(':')
    if (separator < 1) return null
    val categoryLength = rest.substring(0, separator).toIntOrNull()?.takeIf { it >= 0 } ?: return null
    val payload = rest.substring(separator + 1)
    if (categoryLength >= payload.length || payload[categoryLength] != ':') return null
    return payload.substring(categoryLength + 1).takeIf { it.isNotEmpty() }
}

/** Episode identities must not collide when the same show appears under different categories. */
internal fun panelEpisodeId(seriesId: String, remoteEpisodeId: String): String =
    "panel-episode:${seriesId.length}:$seriesId:$remoteEpisodeId"

/** A panel is inferred only from a get.php link or unambiguous Xtream-shaped stream URLs. */
internal fun m3uPanel(source: Source, streams: List<String>): Source? {
    if (source.kind != SourceKind.M3U) return null
    val list = source.url.toHttpUrlOrNull()
    if (list != null && list.pathSegments.last().equals("get.php", ignoreCase = true)) {
        val user = list.queryParameter("username")?.takeIf { it.isNotBlank() } ?: return null
        val pass = list.queryParameter("password")?.takeIf { it.isNotBlank() } ?: return null
        val root = list.newBuilder().removePathSegment(list.pathSize - 1).query(null).fragment(null).build()
        return source.copy(kind = SourceKind.XTREAM, url = root.toString().trimEnd('/'), username = user, password = pass)
    }
    val candidates = streams.mapNotNull { raw ->
        val url = raw.substringBefore('|').toHttpUrlOrNull() ?: return@mapNotNull null
        val parts = url.pathSegments
        val index = parts.indexOfFirst { it == "movie" || it == "series" }
        if (index < 0 || parts.size != index + 4) return@mapNotNull null
        val user = parts[index + 1].takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val pass = parts[index + 2].takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val root = url.newBuilder().query(null).fragment(null).apply {
            repeat(parts.size - index) { removePathSegment(index) }
        }.build()
        Triple(root.toString().trimEnd('/'), user, pass)
    }.distinct()
    if (candidates.size != 1) return null
    val (root, user, pass) = candidates.single()
    return source.copy(kind = SourceKind.XTREAM, url = root, username = user, password = pass)
}

/** Keep the old row in one category and add stable identities for every other occurrence. */
internal fun <T> providerItemIdentities(
    items: List<T>, id: (T) -> String, category: (T) -> String?, previous: Map<String, String?>,
): List<String> {
    val preferred = items.groupBy(id).mapValues { (key, copies) ->
        val old = previous[key]
        if (key in previous && copies.any { category(it) == old }) old else category(copies.first())
    }
    return items.map { item ->
        val raw = id(item)
        if (category(item) == preferred[raw]) raw else panelItemId(category(item), raw)
    }
}
