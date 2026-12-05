package com.capiqlo.gallery.ui.components

import android.view.KeyEvent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Keyboard shortcuts (4449bfe). Delete, F (favourite) and E (edit) act on the photo on screen, so
 * a key typed into a search or rename field must never reach them; and the screen on top must
 * answer before the one under it.
 */
@RunWith(RobolectricTestRunner::class)
class CapiqloKeysTest {

    private val tokens = ArrayList<Any>()

    @After
    fun clear() {
        tokens.forEach(CapiqloKeys::remove)
    }

    private fun on(layer: CapiqloKeys.Layer, log: MutableList<String>, name: String, wants: (KeyEvent) -> Boolean = { true }) {
        tokens += CapiqloKeys.add(layer) { e -> if (wants(e)) { log += name; true } else false }
    }

    private fun down(code: Int, meta: Int = 0) = KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, 0, meta)
    private fun up(code: Int) = KeyEvent(0, 0, KeyEvent.ACTION_UP, code, 0, 0)

    @Test
    fun nothingFiresWhileTyping() {
        val log = ArrayList<String>()
        on(CapiqloKeys.Layer.Viewer, log, "viewer")
        on(CapiqloKeys.Layer.Anywhere, log, "anywhere")
        for (code in listOf(KeyEvent.KEYCODE_FORWARD_DEL, KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_SLASH, KeyEvent.KEYCODE_SPACE)) {
            assertFalse(CapiqloKeys.dispatch(down(code), typing = true))
        }
        assertFalse(CapiqloKeys.dispatch(down(KeyEvent.KEYCODE_A, KeyEvent.META_CTRL_ON), typing = true))
        assertTrue("a shortcut fired while typing: $log", log.isEmpty())
    }

    @Test
    fun theViewerAnswersBeforeTheGridAndTheGridBeforeAnywhere() {
        val log = ArrayList<String>()
        on(CapiqloKeys.Layer.Anywhere, log, "anywhere")
        on(CapiqloKeys.Layer.Viewer, log, "viewer")
        on(CapiqloKeys.Layer.Grid, log, "grid")
        assertTrue(CapiqloKeys.dispatch(down(KeyEvent.KEYCODE_DPAD_RIGHT), typing = false))
        assertEquals(listOf("viewer"), log)
    }

    @Test
    fun aHandlerThatDoesntWantAKeyPassesItOn() {
        val log = ArrayList<String>()
        on(CapiqloKeys.Layer.Anywhere, log, "anywhere")
        on(CapiqloKeys.Layer.Viewer, log, "viewer") { it.keyCode == KeyEvent.KEYCODE_SPACE }
        assertTrue(CapiqloKeys.dispatch(down(KeyEvent.KEYCODE_ESCAPE), typing = false))
        assertEquals(listOf("anywhere"), log)
    }

    @Test
    fun aKeyNobodyWantsIsLeftForAndroid() {
        val log = ArrayList<String>()
        on(CapiqloKeys.Layer.Viewer, log, "viewer") { it.keyCode == KeyEvent.KEYCODE_SPACE }
        assertFalse(CapiqloKeys.dispatch(down(KeyEvent.KEYCODE_Z), typing = false))
        assertTrue(log.isEmpty())
    }

    @Test
    fun aPageOpenedOnTopAnswersBeforeTheOneUnder() {
        val log = ArrayList<String>()
        on(CapiqloKeys.Layer.Grid, log, "library grid")
        on(CapiqloKeys.Layer.Grid, log, "album grid") // opened later, on top
        CapiqloKeys.dispatch(down(KeyEvent.KEYCODE_ENTER), typing = false)
        assertEquals(listOf("album grid"), log)
    }

    @Test
    fun releasesDontFireShortcuts() {
        val log = ArrayList<String>()
        on(CapiqloKeys.Layer.Viewer, log, "viewer")
        assertFalse(CapiqloKeys.dispatch(up(KeyEvent.KEYCODE_FORWARD_DEL), typing = false))
        assertTrue(log.isEmpty())
    }

    @Test
    fun aRemovedHandlerIsGone() {
        val log = ArrayList<String>()
        val token = CapiqloKeys.add(CapiqloKeys.Layer.Viewer) { log += "viewer"; true }
        CapiqloKeys.remove(token)
        assertFalse(CapiqloKeys.dispatch(down(KeyEvent.KEYCODE_FORWARD_DEL), typing = false))
        assertTrue("a closed viewer still answered Delete", log.isEmpty())
    }

    @Test
    fun shiftAndCtrlAreKnownEvenWhileTyping() {
        CapiqloKeys.dispatch(down(KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.META_SHIFT_ON), typing = true)
        assertTrue(CapiqloKeys.shift)
        CapiqloKeys.dispatch(down(KeyEvent.KEYCODE_META_LEFT, KeyEvent.META_META_ON), typing = false)
        assertTrue("Command counts as Ctrl", CapiqloKeys.ctrl)
        CapiqloKeys.dispatch(up(KeyEvent.KEYCODE_SHIFT_LEFT), typing = false)
        assertFalse(CapiqloKeys.shift)
    }
}
