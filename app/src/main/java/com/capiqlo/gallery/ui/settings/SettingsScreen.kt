package com.capiqlo.gallery.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import com.capiqlo.gallery.ui.components.appleBackwardTransform
import com.capiqlo.gallery.ui.components.appleForwardTransform
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.delay
import com.capiqlo.gallery.ui.library.SectionMode
import com.capiqlo.gallery.ui.theme.LocalMotion
import com.capiqlo.gallery.data.HdrMode
import com.capiqlo.gallery.data.FilmStripSize
import androidx.compose.runtime.mutableStateOf
import com.capiqlo.gallery.data.CapiqloPrefs
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.capiqlo.gallery.ui.theme.LocalDarkTheme
import com.capiqlo.gallery.ui.theme.Capiqlo
import androidx.compose.foundation.shape.CircleShape
import com.capiqlo.gallery.ui.theme.Appearance
import com.capiqlo.gallery.ui.theme.DesignStyle
import com.capiqlo.gallery.ui.theme.MaterialPalette
import com.capiqlo.gallery.ui.theme.LocalAppearance
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.annotation.StringRes
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.capiqlo.gallery.data.PhotoReminders
import com.capiqlo.gallery.ui.components.Confirmation
import com.capiqlo.gallery.R
import com.capiqlo.gallery.ui.icons.CapiqloIcons

/** Settings' pages. The main page lists these; each opens its own page. */
enum class SettingsCategory(val key: String, @StringRes val titleRes: Int) {
    Appearance("appearance", R.string.settings_category_appearance),
    Library("library", R.string.settings_category_library),
    PhotosVideos("photos", R.string.settings_category_photos_videos),
    Privacy("privacy", R.string.settings_category_privacy),
    Storage("storage", R.string.settings_category_storage),
    Permissions("permissions", R.string.settings_category_permissions),
    Backup("backup", R.string.settings_category_backup),
    About("about", R.string.settings_category_about),
    Developer("developer", R.string.settings_category_developer);

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }
    }
}

/** One searchable setting: where it lives and the words people might look for it by. */
private data class SettingEntry(
    val id: String,
    @StringRes val title: Int,
    val category: SettingsCategory,
    @StringRes val keywords: Int,
)

private val Entries = listOf(
    SettingEntry("theme", R.string.settings_theme, SettingsCategory.Appearance, R.string.settings_kw_theme),
    SettingEntry("layout", R.string.settings_layout, SettingsCategory.Appearance, R.string.settings_kw_layout),
    SettingEntry("reduce-motion", R.string.settings_reduce_motion, SettingsCategory.Appearance, R.string.settings_kw_reduce_motion),
    SettingEntry("style", R.string.settings_style, SettingsCategory.Appearance, R.string.settings_kw_style),
    SettingEntry("accent", R.string.settings_accent, SettingsCategory.Appearance, R.string.settings_kw_accent),
    SettingEntry("palette", R.string.settings_palette, SettingsCategory.Appearance, R.string.settings_kw_palette),
    SettingEntry("pure-black", R.string.settings_pure_black, SettingsCategory.Appearance, R.string.settings_kw_pure_black),
    SettingEntry("liquid-glass", R.string.settings_liquid_glass, SettingsCategory.Appearance, R.string.settings_kw_liquid_glass),
    SettingEntry("app-icon", R.string.settings_app_icon, SettingsCategory.Appearance, R.string.settings_kw_app_icon),
    SettingEntry("reduce-blur", R.string.settings_reduce_blur, SettingsCategory.Appearance, R.string.settings_kw_reduce_blur),
    SettingEntry("date-headers", R.string.settings_date_headers, SettingsCategory.Library, R.string.settings_kw_date_headers),
    SettingEntry("excluded", R.string.settings_excluded_folders, SettingsCategory.Library, R.string.settings_kw_excluded),
    SettingEntry("storage", R.string.settings_category_storage, SettingsCategory.Storage, R.string.settings_kw_storage),
    SettingEntry("curved-edge", R.string.settings_curved_edge, SettingsCategory.Library, R.string.settings_kw_curved_edge),
    SettingEntry("ultra-hdr", R.string.settings_ultra_hdr, SettingsCategory.PhotosVideos, R.string.settings_kw_ultra_hdr),
    SettingEntry("film-strip", R.string.settings_film_strip, SettingsCategory.PhotosVideos, R.string.settings_kw_film_strip),
    SettingEntry("swipe-up-details", R.string.settings_swipe_up_details, SettingsCategory.PhotosVideos, R.string.settings_kw_swipe_up_details),
    SettingEntry("maps", R.string.settings_maps, SettingsCategory.PhotosVideos, R.string.settings_kw_maps),
    SettingEntry("autoplay", R.string.settings_autoplay_videos, SettingsCategory.PhotosVideos, R.string.settings_kw_autoplay),
    SettingEntry("loop", R.string.settings_loop_videos, SettingsCategory.PhotosVideos, R.string.settings_kw_loop),
    SettingEntry("slide-time", R.string.settings_entry_slide_time, SettingsCategory.PhotosVideos, R.string.settings_kw_slide_time),
    SettingEntry("slide-transition", R.string.settings_entry_slide_transition, SettingsCategory.PhotosVideos, R.string.settings_kw_slide_transition),
    SettingEntry("slide-shuffle", R.string.settings_entry_slide_shuffle, SettingsCategory.PhotosVideos, R.string.settings_kw_slide_shuffle),
    SettingEntry("slide-repeat", R.string.settings_entry_slide_repeat, SettingsCategory.PhotosVideos, R.string.settings_kw_slide_repeat),
    SettingEntry("capiqlo-lock", R.string.settings_capiqlo_lock, SettingsCategory.Privacy, R.string.settings_kw_capiqlo_lock),
    SettingEntry("biometrics", R.string.settings_biometrics, SettingsCategory.Privacy, R.string.settings_kw_biometrics),
    SettingEntry("app-lock", R.string.settings_app_lock, SettingsCategory.Privacy, R.string.settings_kw_app_lock),
    SettingEntry("lock-after", R.string.settings_lock_after, SettingsCategory.Privacy, R.string.settings_kw_lock_after),
    SettingEntry("hidden", R.string.settings_hidden, SettingsCategory.Privacy, R.string.settings_kw_hidden),
    SettingEntry("encrypt", R.string.settings_encrypt_hidden, SettingsCategory.Privacy, R.string.settings_kw_encrypt),
    SettingEntry("hidden-screenshots", R.string.settings_hidden_screenshots, SettingsCategory.Privacy, R.string.settings_kw_hidden_screenshots),
    SettingEntry("pretend-slow", R.string.settings_pretend_slow, SettingsCategory.Developer, R.string.settings_kw_pretend_slow),
    SettingEntry("search-details", R.string.settings_search_details, SettingsCategory.Developer, R.string.settings_kw_search_details),
    SettingEntry("photo-reminders", R.string.settings_photo_reminders, SettingsCategory.Developer, R.string.settings_kw_photo_reminders),
    SettingEntry("media-management", R.string.settings_media_management, SettingsCategory.Permissions, R.string.settings_kw_media_management),
    SettingEntry("all-files", R.string.settings_all_files, SettingsCategory.Permissions, R.string.settings_kw_all_files),
    SettingEntry("location", R.string.settings_location_in_photos, SettingsCategory.Permissions, R.string.settings_kw_location),
    SettingEntry("export", R.string.settings_entry_export, SettingsCategory.Backup, R.string.settings_kw_export),
    SettingEntry("import", R.string.settings_entry_import, SettingsCategory.Backup, R.string.settings_kw_import),
    SettingEntry("import-favorites", R.string.settings_entry_import_favorites, SettingsCategory.Backup, R.string.settings_kw_import_favorites),
    SettingEntry("version", R.string.settings_version, SettingsCategory.About, R.string.settings_kw_version),
)

private val MaterialOnly = setOf("accent", "palette", "pure-black")
private val CapiqloOnly = setOf("liquid-glass")

/** Every query word must appear in the setting's name, page or keywords. */
private fun search(context: Context, query: String, developer: Boolean, material: Boolean): List<SettingEntry> {
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    if (words.isEmpty()) return emptyList()
    return Entries.filter { e ->
        if (e.category == SettingsCategory.Developer && !developer) return@filter false
        // Rows only one style has: not found from the other, where there'd be nothing to show.
        if (e.id in MaterialOnly && !material) return@filter false
        if (e.id in CapiqloOnly && material) return@filter false
        val text = "${context.getString(e.title)} ${context.getString(e.category.titleRes)} ${context.getString(e.keywords)}".lowercase()
        words.all { it in text }
    }
}

/**
 * Settings: the main page lists [SettingsCategory]s (with what each is set to) under a search
 * field; [category] opens one. [highlight] is a setting id to scroll to and flash, arriving
 * from a search result.
 */
@Composable
fun SettingsScreen(
    category: SettingsCategory?,
    highlight: String?,
    onOpenCategory: (SettingsCategory, highlight: String?) -> Unit,
    contentPadding: PaddingValues,
    onOpenLicenses: () -> Unit,
    onOpenExcluded: () -> Unit,
    onOpenHidden: () -> Unit,
    hiddenLockSet: Boolean,
    onChangeLock: () -> Unit,
    biometricsOn: Boolean,
    onToggleBiometrics: () -> Unit,
    excludedCount: Int,
    appLockOn: Boolean,
    onToggleAppLock: (Boolean) -> Unit,
    encryptHidden: Boolean,
    onToggleEncryptHidden: (Boolean) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onImportFavorites: () -> Unit,
    onConfirm: (com.capiqlo.gallery.ui.components.Confirmation) -> Unit,
    onEnterHfToken: () -> Unit,
    /** Bumped when the Hugging Face token is saved, so the row re-reads it. */
    hfTokenVersion: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Permissions change in system settings; re-read them whenever we come back.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val status = remember(refresh) { PermissionStatus.read(context) }
    val prefs = remember { CapiqloPrefs(context) }

    // The list of categories (the main page, or a wide window's left pane).
    val mainList: @Composable ColumnScope.() -> Unit = {
                LargeTitle(stringResource(R.string.common_settings))
                var query by rememberSaveable { mutableStateOf("") }
                SearchBox(query, onQueryChange = { query = it })
                if (query.isNotBlank()) {
                    val results = search(context, query, prefs.developerOptions, Capiqlo.material)
                    if (results.isEmpty()) {
                        Text(
                            stringResource(R.string.settings_no_match, query.trim()),
                            color = groupColors().secondary,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                        )
                    } else {
                        Group(stringResource(R.string.settings_results)) {
                            results.forEachIndexed { i, entry ->
                                if (i > 0) Divider()
                                SettingsRow(
                                    title = stringResource(entry.title),
                                    subtitle = stringResource(entry.category.titleRes),
                                    onClick = { onOpenCategory(entry.category, entry.id) },
                                    icon = entry.category.icon(),
                                    iconColor = entry.category.color(),
                                )
                            }
                        }
                    }
                } else {
                    val appearance = LocalAppearance.current
                    val granted = listOf(status.manageMedia || Build.VERSION.SDK_INT < Build.VERSION_CODES.S, status.allFiles, status.mediaLocation)
                    val open = { c: SettingsCategory -> onOpenCategory(c, null) }
                    // A newer Capiqlo found by Software Update, on top like iOS's.
                    val update = (UpdateSession.state as? UpdateSession.State.Result)?.check
                        .let { (it as? com.capiqlo.gallery.data.Updater.Check.Available)?.release?.version }
                        ?: prefs.availableUpdate
                    if (update != null && com.capiqlo.gallery.data.Updater.isNewer(update, context.versionName())) {
                        Group("") {
                            SettingsRow(
                                title = stringResource(R.string.settings_update_available, update),
                                onClick = { onOpenCategory(SettingsCategory.About, "software-update") },
                                icon = CapiqloIcons.Import,
                                iconColor = Blue,
                            )
                        }
                    }
                    Group("") {
                        CategoryRow(SettingsCategory.Appearance, stringResource(appearance.current.labelRes), open)
                        Divider()
                        CategoryRow(SettingsCategory.Library, null, open)
                        Divider()
                        CategoryRow(SettingsCategory.PhotosVideos, null, open)
                    }
                    Group("") {
                        CategoryRow(SettingsCategory.Privacy, if (appLockOn) stringResource(R.string.settings_app_lock_on) else null, open)
                        Divider()
                        Divider()
                        CategoryRow(SettingsCategory.Storage, null, open)
                    }
                    Group("") {
                        CategoryRow(SettingsCategory.Permissions, stringResource(R.string.settings_permissions_count, granted.count { it }, granted.size), open)
                        Divider()
                        CategoryRow(SettingsCategory.Backup, null, open)
                        Divider()
                        CategoryRow(SettingsCategory.About, stringResource(R.string.settings_version_value), open)
                    }
                    // Unlocked from About (Version, seven taps), like Android's.
                    val developer = remember(refresh) { prefs.developerOptions }
                    if (developer) {
                        Group("") { CategoryRow(SettingsCategory.Developer, null, open) }
                    }
                }
                }
    // A category's page (pushed on a phone, the right pane in a wide window).
    val categoryPage: @Composable ColumnScope.(SettingsCategory) -> Unit = { category ->
                LargeTitle(stringResource(category.titleRes))
                when (category) {
                    SettingsCategory.Appearance -> AppearancePage(highlight)
                    SettingsCategory.Library -> LibraryPage(prefs, highlight, excludedCount, onOpenExcluded)
                    SettingsCategory.PhotosVideos -> PhotosPage(prefs, highlight)
                    SettingsCategory.Privacy -> PrivacyPage(
                        prefs, highlight, appLockOn, onToggleAppLock, onOpenHidden, encryptHidden, onToggleEncryptHidden,
                        hiddenLockSet, onChangeLock, biometricsOn, onToggleBiometrics,
                    )
                    SettingsCategory.Storage -> StoragePage(highlight, onConfirm)
                    SettingsCategory.Permissions -> PermissionsPage(status, highlight)
                    SettingsCategory.Backup -> BackupPage(highlight, onExport, onImport, onImportFavorites, onConfirm)
                    SettingsCategory.About -> AboutPage(prefs, highlight)
                    SettingsCategory.Developer -> DeveloperPage(prefs, highlight, onConfirm)
                }
    }
    if (com.capiqlo.gallery.ui.components.isWideWindow()) {
        // Two panes, like iPad and Android tablet Settings: the list on the left, the page beside
        // it (Appearance until one is chosen). Each scrolls on its own.
        Row(modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalSettingsBadges provides true, LocalSettingsScroll provides null) {
                SettingsPage(contentPadding, Modifier.width(380.dp)) {
                    mainList()
                    Spacer(Modifier.height(24.dp))
                }
            }
            val shown = category ?: SettingsCategory.Appearance
            CompositionLocalProvider(LocalSettingsBadges provides false, LocalSettingsScroll provides null) {
                AnimatedContent(
                    targetState = shown,
                    modifier = Modifier.weight(1f),
                    transitionSpec = { appleForwardTransform() },
                    label = "settingsPane",
                ) { dest ->
                    SettingsPage(contentPadding, Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxWidth()) { categoryPage(dest) }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
        return
    }
    // The main page's rows wear coloured badges; inside a category Material's are plain icons.
    // Category switches slide like iOS Settings: in from the right, back out to the right.
    val outerScroll = LocalSettingsScroll.current
    val latestCategory by rememberUpdatedState(category)
    AnimatedContent(
        targetState = category,
        modifier = modifier,
        transitionSpec = { if (targetState != null) appleForwardTransform() else appleBackwardTransform() },
        label = "settingsCategory",
    ) { dest ->
        val entering = dest == latestCategory
        CompositionLocalProvider(
            LocalSettingsScroll provides if (entering) outerScroll else null,
            LocalSettingsBadges provides (dest == null),
        ) {
            SettingsPage(contentPadding, Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxWidth()) {
                    if (dest == null) mainList() else categoryPage(dest)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun CategoryRow(category: SettingsCategory, value: String?, onOpen: (SettingsCategory) -> Unit) {
    // Material: what's inside goes under the name, as Android's own Settings does, after what it's set to.
    val summary = if (Capiqlo.material) listOfNotNull(value, stringResource(category.summary())).joinToString("  ·  ") else null
    SettingsRow(
        title = stringResource(category.titleRes),
        subtitle = summary,
        value = value.takeIf { summary == null },
        onClick = { onOpen(category) },
        icon = category.icon(),
        iconColor = category.color(),
    )
}

private fun SettingsCategory.summary() = when (this) {
    SettingsCategory.Appearance -> R.string.settings_summary_appearance
    SettingsCategory.Library -> R.string.settings_summary_library
    SettingsCategory.PhotosVideos -> R.string.settings_summary_photos_videos
    SettingsCategory.Privacy -> R.string.settings_summary_privacy
    SettingsCategory.Storage -> R.string.settings_summary_storage
    SettingsCategory.Permissions -> R.string.settings_summary_permissions
    SettingsCategory.Backup -> R.string.settings_summary_backup
    SettingsCategory.About -> R.string.settings_summary_about
    SettingsCategory.Developer -> R.string.settings_summary_developer
}

private fun SettingsCategory.icon() = when (this) {
    SettingsCategory.Appearance -> CapiqloIcons.DarkTheme
    SettingsCategory.Library -> CapiqloIcons.Library
    SettingsCategory.PhotosVideos -> CapiqloIcons.Image
    SettingsCategory.Privacy -> CapiqloIcons.Lock
    SettingsCategory.Storage -> CapiqloIcons.Folder
    SettingsCategory.Permissions -> CapiqloIcons.Shield
    SettingsCategory.Backup -> CapiqloIcons.Export
    SettingsCategory.About -> CapiqloIcons.Info
    SettingsCategory.Developer -> CapiqloIcons.Settings
}

private fun SettingsCategory.color() = when (this) {
    SettingsCategory.Appearance -> Indigo
    SettingsCategory.Library -> Blue
    SettingsCategory.PhotosVideos -> Orange
    SettingsCategory.Privacy -> Blue
    SettingsCategory.Storage -> Gray
    SettingsCategory.Permissions -> Green
    SettingsCategory.Backup -> Teal
    SettingsCategory.About -> Gray
    SettingsCategory.Developer -> Gray
}

/** The search field on Settings' main page. */
@Composable
private fun SearchBox(query: String, onQueryChange: (String) -> Unit) {
    val colors = groupColors()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(if (Capiqlo.material) CircleShape else RoundedCornerShape(12.dp))
            .background(if (Capiqlo.material) Capiqlo.colors.card else colors.card)
            .padding(horizontal = if (Capiqlo.material) 20.dp else 12.dp, vertical = if (Capiqlo.material) 16.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(CapiqloIcons.Search, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(stringResource(R.string.settings_search_hint), color = colors.secondary, fontSize = 17.sp)
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = colors.text, fontSize = 17.sp),
                cursorBrush = SolidColor(Capiqlo.colors.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                CapiqloIcons.Close,
                contentDescription = stringResource(R.string.settings_clear),
                tint = colors.secondary,
                modifier = Modifier.size(18.dp).clickable { onQueryChange("") },
            )
        }
    }
}

/**
 * Wraps one setting so a search result can bring it into view and flash it. [id] is the
 * setting's entry id; [highlight] the one that was searched for, if any.
 */
@Composable
internal fun Anchor(id: String, highlight: String?, content: @Composable () -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    val flash = remember { Animatable(0f) }
    val accent = com.capiqlo.gallery.ui.theme.Capiqlo.colors.accent
    LaunchedEffect(highlight) {
        if (highlight == id) {
            delay(250) // let the page lay out first
            requester.bringIntoView()
            flash.animateTo(1f, tween(180))
            flash.animateTo(0f, tween(900, delayMillis = 500))
        }
    }
    Box(
        Modifier
            .bringIntoViewRequester(requester)
            .drawBehind { drawRect(accent.copy(alpha = 0.28f * flash.value)) },
    ) { content() }
}

@Composable
private fun ColumnScope.AppearancePage(highlight: String?) {
    val appearance = LocalAppearance.current
    val motion = LocalMotion.current
    Group(stringResource(R.string.settings_group_display)) {
        Anchor("theme", highlight) {
            PickerRow(
                title = stringResource(R.string.settings_theme),
                options = Appearance.entries.map { stringResource(it.labelRes) },
                selected = appearance.current.ordinal,
                onSelect = { appearance.onChange(Appearance.entries[it]) },
                icon = CapiqloIcons.DarkTheme,
                iconColor = Indigo,
            )
        }
        Divider()
        Anchor("layout", highlight) {
            val layout = com.capiqlo.gallery.ui.components.LocalLayout.current
            PickerRow(
                title = stringResource(R.string.settings_layout),
                options = com.capiqlo.gallery.ui.components.DeviceLayout.entries.map { stringResource(it.labelRes) },
                selected = layout.current.ordinal,
                onSelect = { layout.onChange(com.capiqlo.gallery.ui.components.DeviceLayout.entries[it]) },
                icon = CapiqloIcons.Collections,
                iconColor = Blue,
            )
        }
        Divider()
        Anchor("reduce-motion", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_reduce_motion),
                subtitle = stringResource(R.string.settings_reduce_motion_subtitle),
                checked = motion.reduce,
                onCheckedChange = motion.onChange,
                icon = CapiqloIcons.Accessibility,
                iconColor = Blue,
            )
        }
    }
    val style = com.capiqlo.gallery.ui.theme.LocalStyle.current
    Group(
        stringResource(R.string.settings_group_style),
        footer = stringResource(R.string.settings_style_footer),
    ) {
        Anchor("style", highlight) {
            PickerRow(
                title = stringResource(R.string.settings_style),
                options = DesignStyle.entries.map { stringResource(it.labelRes) },
                selected = style.current.ordinal,
                onSelect = { style.onChange(DesignStyle.entries[it]) },
                icon = CapiqloIcons.Collections,
                iconColor = Orange,
            )
        }
    }
    Group(stringResource(R.string.settings_app_icon), footer = stringResource(R.string.settings_app_icon_footer)) {
        Anchor("app-icon", highlight) { AppIconPicker() }
    }
    if (style.material) {
        Group(
            stringResource(R.string.settings_group_colour),
            footer = stringResource(R.string.settings_colour_footer),
        ) {
            Anchor("accent", highlight) { AccentRow(style.accent, style.onAccent) }
            Divider()
            Anchor("palette", highlight) {
                PickerRow(
                    title = stringResource(R.string.settings_palette),
                    options = MaterialPalette.entries.map { stringResource(it.labelRes) },
                    selected = style.palette.ordinal,
                    onSelect = { style.onPalette(MaterialPalette.entries[it]) },
                    icon = CapiqloIcons.Palette,
                    iconColor = Pink,
                )
            }
            Divider()
            Anchor("pure-black", highlight) {
                ToggleRow(
                    title = stringResource(R.string.settings_pure_black),
                    subtitle = stringResource(R.string.settings_pure_black_subtitle),
                    checked = style.pureBlack,
                    onCheckedChange = style.onPureBlack,
                    icon = CapiqloIcons.DarkTheme,
                    iconColor = Gray,
                )
            }
        }
        return
    }
    val glass = com.capiqlo.gallery.ui.theme.LocalGlass.current
    Group(
        stringResource(R.string.settings_group_glass),
        footer = stringResource(R.string.settings_glass_footer),
    ) {
        Anchor("liquid-glass", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_liquid_glass),
                checked = glass.liquid,
                onCheckedChange = glass.onLiquid,
                icon = CapiqloIcons.Image,
                iconColor = Teal,
            )
        }
        Divider()
        Anchor("reduce-blur", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_reduce_blur),
                subtitle = if (!glass.liquid) stringResource(R.string.settings_reduce_blur_needs_glass) else null,
                checked = glass.reduceBlur && glass.liquid,
                onCheckedChange = { if (glass.liquid) glass.onReduceBlur(it) },
                icon = CapiqloIcons.Hide,
                iconColor = Purple,
            )
        }
    }
}

@Composable
private fun ColumnScope.LibraryPage(prefs: CapiqloPrefs, highlight: String?, excludedCount: Int, onOpenExcluded: () -> Unit) {
    var sections by remember { mutableStateOf(prefs.sectionMode) }
    var curvedEdge by remember { mutableStateOf(prefs.curvedEdge) }
    Group(stringResource(R.string.settings_group_grid), footer = stringResource(R.string.settings_grid_footer)) {
        Anchor("date-headers", highlight) {
            PickerRow(
                title = stringResource(R.string.settings_date_headers),
                options = SectionMode.entries.map { stringResource(it.labelRes) },
                selected = sections.ordinal,
                onSelect = {
                    sections = SectionMode.entries[it]
                    prefs.sectionMode = sections
                },
                icon = CapiqloIcons.Library,
                iconColor = Blue,
            )
        }
        Divider()
        Anchor("curved-edge", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_curved_edge),
                subtitle = stringResource(R.string.settings_curved_edge_subtitle),
                checked = curvedEdge,
                onCheckedChange = {
                    curvedEdge = it
                    prefs.curvedEdge = it
                },
                icon = CapiqloIcons.Screenshot,
                iconColor = Gray,
            )
        }
    }
    Group(stringResource(R.string.settings_group_folders)) {
        Anchor("excluded", highlight) {
            SettingsRow(
                title = stringResource(R.string.settings_excluded_folders),
                subtitle = stringResource(R.string.settings_excluded_folders_subtitle),
                value = if (excludedCount == 0) stringResource(R.string.settings_none) else excludedCount.toString(),
                onClick = onOpenExcluded,
                icon = CapiqloIcons.FolderProhibited,
                iconColor = Gray,
            )
        }
    }
}

@Composable
private fun ColumnScope.PhotosPage(prefs: CapiqloPrefs, highlight: String?) {
    var hdrMode by remember { mutableStateOf(prefs.hdrMode) }
    var autoplay by remember { mutableStateOf(prefs.videoAutoplay) }
    var loop by remember { mutableStateOf(prefs.videoLoop) }
    var maps by remember { mutableStateOf(prefs.showMaps) }
    var mapStyle by remember { mutableStateOf(prefs.mapStyle) }
    val hdrSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    if (hdrSupported) {
        Group(
            stringResource(R.string.settings_group_photos),
            footer = stringResource(R.string.settings_hdr_footer),
        ) {
            Anchor("ultra-hdr", highlight) {
                PickerRow(
                    title = stringResource(R.string.settings_ultra_hdr),
                    options = HdrMode.entries.map { stringResource(it.label) },
                    selected = hdrMode.ordinal,
                    onSelect = {
                        hdrMode = HdrMode.entries[it]
                        prefs.hdrMode = hdrMode
                    },
                    icon = CapiqloIcons.Hdr,
                    iconColor = Orange,
                )
            }
        }
    }
    var filmStrip by remember { mutableStateOf(prefs.filmStrip) }
    var swipeUpDetails by remember { mutableStateOf(prefs.swipeUpForDetails) }
    Group(
        stringResource(R.string.settings_group_viewer),
        footer = stringResource(R.string.settings_film_strip_footer),
    ) {
        Anchor("film-strip", highlight) {
            PickerRow(
                title = stringResource(R.string.settings_film_strip),
                options = FilmStripSize.entries.map { stringResource(it.label) },
                selected = filmStrip.ordinal,
                onSelect = {
                    filmStrip = FilmStripSize.entries[it]
                    prefs.filmStrip = filmStrip
                },
                icon = CapiqloIcons.Image,
                iconColor = Blue,
            )
        }
        Anchor("swipe-up-details", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_swipe_up_details),
                checked = swipeUpDetails,
                onCheckedChange = {
                    swipeUpDetails = it
                    prefs.swipeUpForDetails = it
                },
                icon = CapiqloIcons.Info,
                iconColor = Gray,
            )
        }
    }
    Group(
        stringResource(R.string.settings_group_location),
        footer = stringResource(R.string.settings_maps_footer),
    ) {
        Anchor("maps", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_maps),
                checked = maps,
                onCheckedChange = {
                    maps = it
                    prefs.showMaps = it
                },
                icon = CapiqloIcons.Location,
                iconColor = Green,
            )
        }
        if (maps) {
            Divider()
            Anchor("map-style", highlight) {
                PickerRow(
                    title = stringResource(R.string.settings_map_style),
                    options = com.capiqlo.gallery.data.MapStyle.entries.map { stringResource(it.label) },
                    selected = com.capiqlo.gallery.data.MapStyle.entries.indexOf(mapStyle),
                    onSelect = {
                        mapStyle = com.capiqlo.gallery.data.MapStyle.entries[it]
                        prefs.mapStyle = mapStyle
                    },
                    icon = CapiqloIcons.DarkTheme,
                    iconColor = Indigo,
                )
            }
        }
    }
    Group(stringResource(R.string.settings_group_videos)) {
        Anchor("autoplay", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_autoplay_videos),
                checked = autoplay,
                onCheckedChange = {
                    autoplay = it
                    prefs.videoAutoplay = it
                },
                icon = CapiqloIcons.Play,
                iconColor = Blue,
            )
        }
        Divider()
        Anchor("loop", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_loop_videos),
                subtitle = stringResource(R.string.settings_start_over),
                checked = loop,
                onCheckedChange = {
                    loop = it
                    prefs.videoLoop = it
                },
                icon = CapiqloIcons.Repeat,
                iconColor = Teal,
            )
        }
    }
    var slideSeconds by remember { mutableStateOf(prefs.slideshowSeconds) }
    var slideFade by remember { mutableStateOf(prefs.slideshowFade) }
    var slideShuffle by remember { mutableStateOf(prefs.slideshowShuffle) }
    var slideRepeat by remember { mutableStateOf(prefs.slideshowRepeat) }
    Group(stringResource(R.string.settings_group_slideshow)) {
        Anchor("slide-time", highlight) {
            PickerRow(
                title = stringResource(R.string.settings_each_photo_for),
                options = SlideSeconds.map { pluralStringResource(R.plurals.settings_slide_seconds, it, it) },
                selected = SlideSeconds.indexOf(slideSeconds).coerceAtLeast(0),
                onSelect = {
                    slideSeconds = SlideSeconds[it]
                    prefs.slideshowSeconds = slideSeconds
                },
                icon = CapiqloIcons.Timer,
                iconColor = Purple,
            )
        }
        Divider()
        Anchor("slide-transition", highlight) {
            PickerRow(
                title = stringResource(R.string.settings_transition),
                options = listOf(stringResource(R.string.settings_transition_slide), stringResource(R.string.settings_transition_fade)),
                selected = if (slideFade) 1 else 0,
                onSelect = {
                    slideFade = it == 1
                    prefs.slideshowFade = slideFade
                },
                icon = CapiqloIcons.SlideTransition,
                iconColor = Pink,
            )
        }
        Divider()
        Anchor("slide-shuffle", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_shuffle),
                checked = slideShuffle,
                onCheckedChange = {
                    slideShuffle = it
                    prefs.slideshowShuffle = it
                },
                icon = CapiqloIcons.Shuffle,
                iconColor = Orange,
            )
        }
        Divider()
        Anchor("slide-repeat", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_repeat),
                subtitle = stringResource(R.string.settings_start_over),
                checked = slideRepeat,
                onCheckedChange = {
                    slideRepeat = it
                    prefs.slideshowRepeat = it
                },
                icon = CapiqloIcons.Repeat,
                iconColor = Teal,
            )
        }
    }
}

@Composable
private fun ColumnScope.PrivacyPage(
    prefs: CapiqloPrefs,
    highlight: String?,
    appLockOn: Boolean,
    onToggleAppLock: (Boolean) -> Unit,
    onOpenHidden: () -> Unit,
    encryptHidden: Boolean,
    onToggleEncryptHidden: (Boolean) -> Unit,
    hiddenLockSet: Boolean,
    onChangeLock: () -> Unit,
    biometricsOn: Boolean,
    onToggleBiometrics: () -> Unit,
) {
    Group(
        stringResource(R.string.settings_capiqlo_lock),
        footer = stringResource(R.string.settings_capiqlo_lock_footer),
    ) {
        Anchor("capiqlo-lock", highlight) {
            SettingsRow(
                title = stringResource(if (hiddenLockSet) R.string.settings_change_capiqlo_lock else R.string.settings_set_up_capiqlo_lock),
                onClick = onChangeLock,
                icon = CapiqloIcons.Lock,
                iconColor = Blue,
            )
        }
        if (hiddenLockSet) {
            Divider()
            Anchor("biometrics", highlight) {
                ToggleRow(
                    title = stringResource(R.string.settings_biometrics),
                    subtitle = stringResource(R.string.settings_biometrics_subtitle),
                    checked = biometricsOn,
                    onCheckedChange = { onToggleBiometrics() },
                    icon = CapiqloIcons.Fingerprint,
                    iconColor = Red,
                )
            }
        }
        Divider()
        Anchor("app-lock", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_app_lock),
                subtitle = stringResource(R.string.settings_app_lock_subtitle),
                checked = appLockOn,
                onCheckedChange = onToggleAppLock,
                icon = CapiqloIcons.Lock,
                iconColor = Indigo,
            )
        }
        if (appLockOn) {
            Divider()
            var minutes by remember { mutableStateOf(prefs.appLockMinutes) }
            Anchor("lock-after", highlight) {
                PickerRow(
                    title = stringResource(R.string.settings_lock_after),
                    options = LockMinutes.map { if (it == 0) stringResource(R.string.settings_lock_immediately) else pluralStringResource(R.plurals.settings_lock_minutes, it, it) },
                    selected = LockMinutes.indexOf(minutes).coerceAtLeast(0),
                    onSelect = {
                        minutes = LockMinutes[it]
                        prefs.appLockMinutes = minutes
                    },
                    icon = CapiqloIcons.Timer,
                    iconColor = Purple,
                )
            }
        }
    }
    // Encrypted under a PIN or pattern: honest about what that guards against (VaultKeyFile).
    val context = LocalContext.current
    val lockType = remember(encryptHidden) { com.capiqlo.gallery.data.HiddenLockStore(context).type }
    val weakLock = encryptHidden && (lockType == com.capiqlo.gallery.data.LockType.Pin || lockType == com.capiqlo.gallery.data.LockType.Pattern)
    Group(stringResource(R.string.settings_hidden), note = if (weakLock) stringResource(R.string.settings_encrypt_weak_lock) else null) {
        Anchor("hidden", highlight) {
            SettingsRow(
                title = stringResource(R.string.settings_hidden),
                subtitle = stringResource(R.string.settings_hidden_subtitle),
                onClick = onOpenHidden,
                icon = CapiqloIcons.Hide,
                iconColor = Indigo,
            )
        }
        Divider()
        Anchor("encrypt", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_encrypt_hidden),
                subtitle = stringResource(R.string.settings_encrypt_hidden_subtitle),
                checked = encryptHidden,
                onCheckedChange = onToggleEncryptHidden,
                icon = CapiqloIcons.Shield,
                iconColor = Green,
            )
        }
        Divider()
        var screenshots by remember { mutableStateOf(prefs.hiddenScreenshots) }
        Anchor("hidden-screenshots", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_hidden_screenshots),
                subtitle = stringResource(R.string.settings_hidden_screenshots_subtitle),
                checked = screenshots,
                onCheckedChange = {
                    screenshots = it
                    prefs.hiddenScreenshots = it
                },
                icon = CapiqloIcons.Image,
                iconColor = Indigo,
            )
        }
    }
}

@Composable
private fun ColumnScope.PermissionsPage(status: PermissionStatus, highlight: String?) {
    val context = LocalContext.current
    Group(stringResource(R.string.settings_group_android_permissions), footer = stringResource(R.string.settings_permissions_footer)) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Anchor("media-management", highlight) {
                SettingsRow(
                    title = stringResource(R.string.settings_media_management),
                    subtitle = stringResource(R.string.settings_media_management_subtitle),
                    value = stringResource(if (status.manageMedia) R.string.common_on else R.string.common_off),
                    onClick = { context.openSettings(Settings.ACTION_REQUEST_MANAGE_MEDIA) },
                    icon = CapiqloIcons.Shield,
                    iconColor = Green,
                )
            }
            Divider()
        }
        Anchor("all-files", highlight) {
            SettingsRow(
                title = stringResource(R.string.settings_all_files),
                subtitle = stringResource(R.string.settings_all_files_subtitle),
                value = stringResource(if (status.allFiles) R.string.common_on else R.string.common_off),
                onClick = { context.openSettings(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION) },
                icon = CapiqloIcons.FolderOpen,
                iconColor = Blue,
            )
        }
        Divider()
        Anchor("location", highlight) {
            SettingsRow(
                title = stringResource(R.string.settings_location_in_photos),
                subtitle = stringResource(R.string.settings_location_in_photos_subtitle),
                value = stringResource(if (status.mediaLocation) R.string.common_on else R.string.common_off),
                onClick = { context.openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) },
                icon = CapiqloIcons.Location,
                iconColor = Green,
            )
        }
    }
}

@Composable
private fun ColumnScope.BackupPage(
    highlight: String?,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onImportFavorites: () -> Unit,
    onConfirm: (com.capiqlo.gallery.ui.components.Confirmation) -> Unit,
) {
    BackupGroup(highlight, onConfirm)
    Group(stringResource(R.string.settings_group_capiqlo_backup), footer = stringResource(R.string.settings_backup_footer)) {
        Anchor("export", highlight) {
            SettingsRow(
                title = stringResource(R.string.settings_export_row),
                subtitle = stringResource(R.string.settings_export_subtitle),
                onClick = onExport,
                icon = CapiqloIcons.Export,
                iconColor = Green,
            )
        }
        Divider()
        Anchor("import", highlight) {
            SettingsRow(
                title = stringResource(R.string.settings_import_row),
                subtitle = stringResource(R.string.settings_import_subtitle),
                onClick = onImport,
                icon = CapiqloIcons.Import,
                iconColor = Blue,
            )
        }
    }
    Group(stringResource(R.string.settings_group_other_apps)) {
        Anchor("import-favorites", highlight) {
            SettingsRow(
                title = stringResource(R.string.settings_import_favorites_row),
                subtitle = stringResource(R.string.settings_import_favorites_subtitle),
                onClick = onImportFavorites,
                icon = CapiqloIcons.HeartFilled,
                iconColor = Pink,
            )
        }
    }
}

@Composable
private fun ColumnScope.AboutPage(
    prefs: CapiqloPrefs,
    highlight: String?,
) {
    val context = LocalContext.current
    var taps by remember { mutableIntStateOf(0) }
    AboutHeader(version = context.versionName())
    Group(stringResource(R.string.settings_category_about)) {
        Anchor("version", highlight) {
            SettingsRow(
                title = stringResource(R.string.settings_version),
                value = stringResource(R.string.settings_version_value),
                // Seven taps show Developer Options, as on Android.
                onClick = {
                    taps++
                    if (taps == 7) {
                        val already = prefs.developerOptions
                        prefs.developerOptions = true
                        android.widget.Toast.makeText(
                            context,
                            context.getString(if (already) R.string.settings_developer_already_on else R.string.settings_developer_now_on),
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                icon = CapiqloIcons.Info,
                iconColor = Gray,
            )
        }
    }
}

/** Capiqlo Gallery's icon, name, version and a short description. */
@Composable
private fun AboutHeader(version: String) {
    val colors = groupColors()
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        com.capiqlo.gallery.ui.components.AppIcon(96.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.app_name),
            fontSize = 28.sp,
            fontWeight = if (Capiqlo.material) FontWeight.Medium else FontWeight.Bold,
            color = colors.text,
        )
        Text(stringResource(R.string.settings_version_value), fontSize = 15.sp, color = colors.secondary)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.settings_about_description), fontSize = 15.sp, color = colors.secondary)
    }
}

@Composable
private fun ColumnScope.DeveloperPage(prefs: CapiqloPrefs, highlight: String?, onConfirm: (Confirmation) -> Unit) {
    var details by remember { mutableStateOf(prefs.searchDetails) }
    var shown by remember { mutableStateOf(prefs.developerOptions) }
    Group(
        stringResource(R.string.common_search),
        footer = stringResource(R.string.settings_developer_search_footer),
    ) {
        Anchor("search-details", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_search_details),
                checked = details,
                onCheckedChange = {
                    details = it
                    prefs.searchDetails = it
                },
                icon = CapiqloIcons.Search,
                iconColor = Purple,
            )
        }
    }
    PhotoRemindersGroup(highlight, onConfirm)
    // Capiqlo Lab (debug and profile builds with the Lab beside the app): no launcher icon of its
    // own, so the app opens unambiguously by its package; it opens from here instead.
    val context = androidx.compose.ui.platform.LocalContext.current
    val lab = remember {
        android.content.ComponentName(context, "com.capiqlo.gallery.lab.LabActivity")
            .takeIf { runCatching { context.packageManager.getActivityInfo(it, 0) }.isSuccess }
    }
    if (lab != null) {
        Group("Capiqlo Lab") {
            SettingsRow(
                title = "Open Capiqlo Lab",
                onClick = { context.startActivity(android.content.Intent().setComponent(lab).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) },
                icon = CapiqloIcons.Bug,
                iconColor = Purple,
            )
        }
    }
    Group(stringResource(R.string.settings_group_onboarding), footer = stringResource(R.string.settings_onboarding_footer)) {
        Anchor("pretend-slow", highlight) {
            var slow by remember { mutableStateOf(prefs.pretendSlowPhone) }
            ToggleRow(
                title = stringResource(R.string.settings_pretend_slow),
                subtitle = stringResource(R.string.settings_pretend_slow_subtitle),
                checked = slow,
                onCheckedChange = {
                    slow = it
                    prefs.pretendSlowPhone = it
                },
                icon = CapiqloIcons.Timer,
                iconColor = Orange,
            )
        }
        Divider()
        Anchor("show-onboarding", highlight) {
            val context = LocalContext.current
            SettingsRow(
                title = stringResource(R.string.settings_show_onboarding),
                onClick = {
                    prefs.onboardingDone = false
                    (context as? android.app.Activity)?.recreate()
                },
                icon = CapiqloIcons.Restore,
                iconColor = Purple,
            )
        }
    }
    Group("", footer = stringResource(R.string.settings_developer_footer)) {
        Anchor("developer-options", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_show_developer_options),
                checked = shown,
                onCheckedChange = {
                    shown = it
                    prefs.developerOptions = it
                },
                icon = CapiqloIcons.Settings,
                iconColor = Gray,
            )
        }
    }
}

/** Developer Options → Photo Reminders, and the reminders waiting to ring (tap one to cancel it). */
@Composable
private fun ColumnScope.PhotoRemindersGroup(highlight: String?, onConfirm: (Confirmation) -> Unit) {
    val context = LocalContext.current
    val on = PhotoReminders.enabled(context)
    var waiting by remember { mutableStateOf(PhotoReminders.all(context)) }
    LifecycleResumeEffect(Unit) {
        waiting = PhotoReminders.all(context)
        onPauseOrDispose { }
    }
    Group("", footer = stringResource(R.string.settings_photo_reminders_footer)) {
        Anchor("photo-reminders", highlight) {
            ToggleRow(
                title = stringResource(R.string.settings_photo_reminders),
                checked = on,
                onCheckedChange = { PhotoReminders.setEnabled(context, it) },
                icon = CapiqloIcons.Timer,
                iconColor = Orange,
            )
        }
    }
    if (waiting.isNotEmpty()) {
        Group(stringResource(R.string.settings_reminders_waiting), footer = stringResource(R.string.settings_reminders_waiting_footer)) {
            val format = remember { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT) }
            waiting.forEach { r ->
                SettingsRow(
                    title = r.note.ifEmpty { stringResource(R.string.settings_reminder_no_note) },
                    subtitle = format.format(java.util.Date(r.at)),
                    value = r.mediaIds.size.takeIf { it > 1 }?.let {
                        context.resources.getQuantityString(R.plurals.reminder_dialog_items, it, it)
                    },
                    onClick = {
                        onConfirm(
                            Confirmation(
                                title = context.getString(R.string.settings_reminder_cancel_title),
                                message = r.note.ifEmpty { format.format(java.util.Date(r.at)) },
                                confirm = context.getString(R.string.settings_reminder_cancel),
                                destructive = true,
                            ) {
                                PhotoReminders.cancel(context, r.id)
                                waiting = PhotoReminders.all(context)
                            },
                        )
                    },
                    icon = CapiqloIcons.Timer,
                    iconColor = Orange,
                )
            }
        }
    }
}

/** App Lock's "Lock After" choices, in minutes in the background. */
private val LockMinutes = listOf(0, 1, 5, 15)

/** Slideshow intervals the row cycles through, in seconds. */
private val SlideSeconds = listOf(2, 3, 5, 10)

private data class PermissionStatus(val manageMedia: Boolean, val allFiles: Boolean, val mediaLocation: Boolean) {
    companion object {
        fun read(context: Context) = PermissionStatus(
            manageMedia = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context),
            allFiles = Environment.isExternalStorageManager(),
            mediaLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
}

/** Opens a per-app system settings page for Capiqlo. */
private fun Context.openSettings(action: String) {
    val intent = Intent(action, "package:$packageName".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(intent) }
        .onFailure { runCatching { startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}

private fun Context.versionName(): String =
    runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()

internal val Indigo = Color(0xFF5E5CE6)
internal val Blue = Color(0xFF0A84FF)
internal val Teal = Color(0xFF30B0C7)
internal val Purple = Color(0xFFBF5AF2)
private val Pink = Color(0xFFFF375F)
internal val Orange = Color(0xFFFF9F0A)
internal val Green = Color(0xFF30D158)
internal val Red = Color(0xFFFF453A)
