package com.capiqlo.gallery.data.backup

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Settings → Backup → Folders: which folders' photos and videos go into a backup. */
@RunWith(RobolectricTestRunner::class)
class BackupFoldersTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Before
    fun fresh() {
        context.getSharedPreferences("capiqlo-backup-choices", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun everyFolderIsInUntilTurnedOff() {
        // Nothing chosen yet, so nothing is left out, and a folder made tomorrow is in too.
        assertTrue(CapiqloBackup.foldersOff(context).isEmpty())
    }

    @Test
    fun turningAFolderOffAndOnAgainLeavesNoTrace() {
        CapiqloBackup.setFolderOn(context, "Download/", false)
        assertEquals(setOf("Download/"), CapiqloBackup.foldersOff(context))
        CapiqloBackup.setFolderOn(context, "Download/", true)
        assertTrue(CapiqloBackup.foldersOff(context).isEmpty())
    }

    @Test
    fun eachFolderIsItsOwnChoice() {
        CapiqloBackup.setFolderOn(context, "Pictures/Instagram/", false)
        CapiqloBackup.setFolderOn(context, "Download/", false)
        CapiqloBackup.setFolderOn(context, "Download/", false) // twice: still once
        CapiqloBackup.setFolderOn(context, "DCIM/Camera/", true) // on already: nothing changes
        assertEquals(setOf("Pictures/Instagram/", "Download/"), CapiqloBackup.foldersOff(context))
        // A folder inside one that's off is a folder of its own, as the list shows it.
        assertTrue("Pictures/Instagram/wildpaoli/" !in CapiqloBackup.foldersOff(context))
        CapiqloBackup.setFolderOn(context, "Pictures/Instagram/", true)
        assertEquals(setOf("Download/"), CapiqloBackup.foldersOff(context))
    }

    @Test
    fun choicesLastBeyondTheScreenThatMadeThem() {
        CapiqloBackup.setFolderOn(context, "Movies/Screen recordings/", false)
        // Read back through a fresh preferences lookup, as the next backup (in its service) does.
        val stored = context.getSharedPreferences("capiqlo-backup-choices", Context.MODE_PRIVATE)
            .getStringSet("photo-folders-off", null)
        assertEquals(setOf("Movies/Screen recordings/"), stored)
    }

    @Test
    fun theStoredSetIsntChangedInPlace() {
        // SharedPreferences hands out its own set: changing that copy in place corrupts what's stored.
        CapiqloBackup.setFolderOn(context, "A/", false)
        val first = CapiqloBackup.foldersOff(context)
        CapiqloBackup.setFolderOn(context, "B/", false)
        assertEquals(setOf("A/"), first)
        assertEquals(setOf("A/", "B/"), CapiqloBackup.foldersOff(context))
    }
}
