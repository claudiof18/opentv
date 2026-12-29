/*
 * This file is part of OpenTV.
 * Copyright (C) 2026 The OpenTV Contributors
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.ui

import android.app.Application
import android.view.KeyEvent
import androidx.test.platform.app.InstrumentationRegistry
import app.opentv.testing.ComposeScreen
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [33])
class SectionMenuTest {
    @get:Rule val screen = ComposeScreen()
    private val sections = startSections(visibleTabs(true, true, true, radio = true))

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun phoneSelectsEachSection() {
        val selected = mutableListOf<Tab>()
        screen.show { SectionMenu(sections, Tab.LIVE, false) { selected.add(it) } }
        sections.forEach { screen.press(screen.activity.getString(it.labelRes)) }
        assertThat(selected).containsExactly(Tab.LIVE, Tab.MOVIES, Tab.SHOWS).inOrder()
        assertThat(startSections(visibleTabs(false, true, false))).containsExactly(Tab.MOVIES)
    }

    @Test
    @Config(qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun remoteStartsOnLastChoiceAndMovesRight() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        val selected = mutableListOf<Tab>()
        screen.show { SectionMenu(sections, Tab.MOVIES, true) { selected.add(it) } }
        screen.key(KeyEvent.KEYCODE_DPAD_CENTER)
        screen.key(KeyEvent.KEYCODE_DPAD_RIGHT)
        screen.key(KeyEvent.KEYCODE_DPAD_CENTER)
        assertThat(selected).containsExactly(Tab.MOVIES, Tab.SHOWS).inOrder()
    }
}
