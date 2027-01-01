/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.data.repo

import app.opentv.data.model.Source
import app.opentv.data.model.SourceKind
import org.junit.Assert.*
import org.junit.Test

class M3uPanelTest {
    private val local = Source(id = 1, name = "List", kind = SourceKind.M3U, url = "/local/list.m3u")

    @Test fun `panel identities preserve category and arbitrary remote identifiers`() {
        val first = panelItemId("group:á", "series:42")
        val second = panelItemId("other", "series:42")
        assertNotEquals(first, second)
        assertEquals("series:42", panelRemoteId(first))
        assertEquals("series:42", panelRemoteId(second))
        assertEquals("legacy:42", panelRemoteId("panel:legacy:42"))
        assertNull(panelRemoteId("panel:v2:bad:value"))
        assertNotEquals(panelEpisodeId(first, "ep:1"), panelEpisodeId(second, "ep:1"))
    }

    @Test fun `gets only a panel on the same origin as a local stream`() {
        val panel = m3uPanel(local, listOf("https://example.invalid:8443/iptv/series/u/p/123.mkv"))!!
        assertEquals("https://example.invalid:8443/iptv", panel.url)
        assertEquals("u", panel.username)
        assertEquals("p", panel.password)
    }

    @Test fun `refuses ambiguous local providers`() {
        assertNull(m3uPanel(local, listOf(
            "https://one.invalid/series/u/p/1.mp4", "https://two.invalid/series/u/p/2.mp4",
        )))
    }

    @Test fun `does not infer credentials from arbitrary stream path`() {
        assertNull(m3uPanel(local, listOf("https://example.invalid/video/u/p/1.mp4")))
    }

    @Test fun `get php keeps proxy path and source origin`() {
        val source = local.copy(url = "https://example.invalid/panel/get.php?username=u&password=p&type=m3u")
        assertEquals("https://example.invalid/panel", m3uPanel(source, emptyList())!!.url)
    }
}
