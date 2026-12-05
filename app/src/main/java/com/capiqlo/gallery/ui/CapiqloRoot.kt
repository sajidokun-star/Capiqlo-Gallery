package com.capiqlo.gallery.ui

import com.capiqlo.gallery.ui.components.swallowSecondaryClicks
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.capiqlo.gallery.R
import com.capiqlo.gallery.data.CapiqloPrefs
import com.capiqlo.gallery.ui.theme.Appearance
import com.capiqlo.gallery.ui.theme.AppearanceSetting
import com.capiqlo.gallery.ui.theme.LocalAppearance
import com.capiqlo.gallery.ui.theme.LocalMotion
import com.capiqlo.gallery.ui.theme.DesignStyle
import com.capiqlo.gallery.ui.theme.GlassSetting
import com.capiqlo.gallery.ui.theme.LocalStyle
import com.capiqlo.gallery.ui.theme.StyleSetting
import androidx.compose.ui.graphics.toArgb
import com.capiqlo.gallery.ui.theme.LocalGlass
import com.capiqlo.gallery.ui.theme.MotionSetting
import android.provider.Settings
import com.capiqlo.gallery.ui.theme.CapiqloTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.capiqlo.gallery.data.HiddenLockStore
import com.capiqlo.gallery.ui.hidden.HiddenLock
import com.capiqlo.gallery.ui.hidden.HiddenLockScreen
import com.capiqlo.gallery.ui.hidden.LockFlow

/**
 * Edge-to-edge content in Capiqlo's theme, honouring Settings → Appearance. Call before
 * super.onCreate's content is set, in place of setContent.
 */
fun ComponentActivity.setCapiqloContent(content: @Composable () -> Unit) {
    enableEdgeToEdge()
    val prefs = CapiqloPrefs(this)
    setContent {
        var appearance by remember { mutableStateOf(prefs.appearance) }
        // Android's "Remove animations" (animator duration scale 0) until the user picks in Settings.
        val systemReduce = remember {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }
        var reduceMotion by remember { mutableStateOf(prefs.reduceMotion ?: systemReduce) }
        var designStyle by remember { mutableStateOf(prefs.designStyle) }
        var accent by remember { mutableStateOf(prefs.materialAccent) }
        var palette by remember { mutableStateOf(prefs.materialPalette) }
        var pureBlack by remember { mutableStateOf(prefs.pureBlack) }
        var liquidGlass by remember { mutableStateOf(prefs.liquidGlass) }
        var deviceLayout by remember { mutableStateOf(prefs.deviceLayout) }
        var reduceBlur by remember { mutableStateOf(prefs.reduceBlur) }
        val dark = when (appearance) {
            Appearance.System -> isSystemInDarkTheme()
            Appearance.Light -> false
            Appearance.Dark -> true
        }
        // Status and navigation bar icons follow Capiqlo's theme, not the phone's.
        DisposableEffect(dark) {
            val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            onDispose { }
        }
        CompositionLocalProvider(
            LocalAppearance provides AppearanceSetting(appearance) {
                appearance = it
                prefs.appearance = it
            },
            com.capiqlo.gallery.ui.components.LocalLayout provides com.capiqlo.gallery.ui.components.LayoutSetting(deviceLayout) {
                deviceLayout = it
                prefs.deviceLayout = it
            },
            LocalMotion provides MotionSetting(reduceMotion) {
                reduceMotion = it
                prefs.reduceMotion = it
            },
            LocalStyle provides StyleSetting(
                current = designStyle,
                accent = accent?.let { androidx.compose.ui.graphics.Color(it) },
                palette = palette,
                pureBlack = pureBlack,
                onChange = {
                    designStyle = it
                    prefs.designStyle = it
                },
                onAccent = { color ->
                    accent = color?.toArgb()
                    prefs.materialAccent = accent
                },
                onPalette = {
                    palette = it
                    prefs.materialPalette = it
                },
                onPureBlack = {
                    pureBlack = it
                    prefs.pureBlack = it
                },
            ),
            LocalGlass provides GlassSetting(
                // Glass belongs to Capiqlo's own style; Material's surfaces are solid.
                liquid = liquidGlass && designStyle == DesignStyle.Capiqlo,
                reduceBlur = reduceBlur,
                onLiquid = {
                    liquidGlass = it
                    prefs.liquidGlass = it
                },
                onReduceBlur = {
                    reduceBlur = it
                    prefs.reduceBlur = it
                },
            ),
        ) {
            CapiqloTheme(darkTheme = dark) {
                Box(Modifier.fillMaxSize().swallowSecondaryClicks()) {
                    content()
                    // App Lock covers whatever Capiqlo screen this is; it takes every touch.
                    if (AppLock.locked) {
                        val activity = this@setCapiqloContent
                        val store = remember { HiddenLockStore(activity) }
                        HiddenLockScreen(
                            flow = LockFlow.Unlock,
                            store = store,
                            lockedName = activity.getString(R.string.app_name),
                            onDone = { AppLock.unlock() },
                            onCancel = { activity.finish() },
                            onForgot = {
                                // The phone's own screen lock can vouch for whoever forgot Capiqlo's.
                                if (HiddenLock.deviceLockSet(activity)) HiddenLock.deviceCredential(activity, activity.getString(R.string.main_unlock_capiqlo)) { AppLock.unlock() }
                            },
                        )
                    }
                }
            }
        }
    }
}
