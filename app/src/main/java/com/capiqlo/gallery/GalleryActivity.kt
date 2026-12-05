package com.capiqlo.gallery

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.capiqlo.gallery.data.LauncherIcon
import com.capiqlo.gallery.data.MediaItem
import com.capiqlo.gallery.ui.CapiqloApp
import com.capiqlo.gallery.ui.PickRequest
import com.capiqlo.gallery.ui.setCapiqloContent

/**
 * Capiqlo's main screen. The Home screen doesn't open it by this name but through one of the
 * aliases in the manifest, one per app icon ([LauncherIcon]).
 */
class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showChosenIconInRecents()
        val pick = PickRequest.from(intent)
        // A photo reminder's notification: open its photo (not again when recreated).
        if (savedInstanceState == null) com.capiqlo.gallery.data.PhotoReminders.handle(intent)
        // Software Update: once a day, if it's on (Settings → About).
        if (savedInstanceState == null) com.capiqlo.gallery.ui.settings.UpdateSession.checkIfDue(applicationContext)
        setCapiqloContent {
            CapiqloApp(
                pick = pick,
                onPicked = ::returnPicked,
                onCancelPick = {
                    setResult(Activity.RESULT_CANCELED)
                    finish()
                },
            )
        }
    }

    // Keyboard shortcuts (a tablet's keyboard, desktop mode): Capiqlo's own first, unless a text
    // field has the keyboard. Esc goes back, like the Back gesture.
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val typing = getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.isAcceptingText == true
        if (com.capiqlo.gallery.ui.components.CapiqloKeys.dispatch(event, typing)) return true
        if (!typing && event.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE) {
            if (event.action == android.view.KeyEvent.ACTION_UP) onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    // The list Android shows for Meta + / (or the keyboard's own key for it).
    override fun onProvideKeyboardShortcuts(
        data: MutableList<android.view.KeyboardShortcutGroup>,
        menu: android.view.Menu?,
        deviceId: Int,
    ) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data += com.capiqlo.gallery.ui.components.shortcutGroups(this)
    }

    // A new app icon goes on once Capiqlo is out of sight (see LauncherIcon.applyPending).
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) LauncherIcon.applyPending(this)
    }

    // Already open (the notification brings it to the front): same request, through the new intent.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        com.capiqlo.gallery.data.PhotoReminders.handle(intent)
    }

    /** Recents draws the activity's own icon, not the alias's, unless told which one is in use. */
    private fun showChosenIconInRecents() {
        val icon = LauncherIcon.chosen(this).icon
        @Suppress("DEPRECATION")
        setTaskDescription(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ActivityManager.TaskDescription.Builder().setIcon(icon).build()
            else ActivityManager.TaskDescription(null, icon),
        )
    }

    /** Hands the chosen items back to the app that asked, with permission to read them. */
    private fun returnPicked(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val clip = ClipData.newUri(contentResolver, "Capiqlo Gallery", items.first().uri)
        items.drop(1).forEach { clip.addItem(ClipData.Item(it.uri)) }
        val result = Intent().apply {
            data = items.first().uri
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        setResult(Activity.RESULT_OK, result)
        finish()
    }
}
