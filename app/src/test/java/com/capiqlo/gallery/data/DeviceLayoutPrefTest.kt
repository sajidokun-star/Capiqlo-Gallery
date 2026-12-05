package com.capiqlo.gallery.data

import android.content.Context
import com.capiqlo.gallery.ui.components.DeviceLayout
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Settings → Appearance → Layout (0b245e4): Automatic until chosen, and every choice kept. */
@RunWith(RobolectricTestRunner::class)
class DeviceLayoutPrefTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val raw get() = context.getSharedPreferences("capiqlo", Context.MODE_PRIVATE)

    @Before
    fun fresh() {
        raw.edit().clear().commit()
    }

    @Test
    fun automaticUntilChosen() {
        assertEquals(DeviceLayout.Auto, CapiqloPrefs(context).deviceLayout)
    }

    @Test
    fun everyChoiceIsKept() {
        for (layout in DeviceLayout.entries) {
            CapiqloPrefs(context).deviceLayout = layout
            assertEquals(layout, CapiqloPrefs(context).deviceLayout)
        }
    }

    @Test
    fun anUnknownChoiceFromANewerVersionIsAutomatic() {
        raw.edit().putString("device_layout", "Foldable").commit()
        assertEquals(DeviceLayout.Auto, CapiqloPrefs(context).deviceLayout)
    }
}
