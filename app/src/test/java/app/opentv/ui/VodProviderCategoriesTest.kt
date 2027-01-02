package app.opentv.ui

import app.opentv.data.model.Category
import app.opentv.data.model.StreamKind
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class VodProviderCategoriesTest {
    @Test fun `only playlist category duplicated by its own provider is hidden`() {
        val categories = listOf(
            Category("m3u", 1, " Netflix ", StreamKind.SERIES, 0),
            Category("panel:1", 1, "NETFLIX", StreamKind.SERIES, 1),
            Category("m3u", 2, "Netflix", StreamKind.SERIES, 2),
            Category("panel:2", 1, "NETFLIX", StreamKind.SERIES, 3),
            Category("local", 1, "Other", StreamKind.SERIES, 4),
        )
        assertThat(deduplicateProviderCategories(categories)).containsExactlyElementsIn(categories.drop(1)).inOrder()
    }
}
