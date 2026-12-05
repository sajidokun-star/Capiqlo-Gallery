package com.capiqlo.gallery.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.capiqlo.gallery.ui.theme.Capiqlo
import org.junit.Assert.assertEquals
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.capiqlo.gallery.data.CollectionKeys
import com.capiqlo.gallery.data.MediaCollection
import com.capiqlo.gallery.R
import com.capiqlo.gallery.ui.collections.CollectionsScreen
import com.capiqlo.gallery.ui.collections.DocumentKind
import com.capiqlo.gallery.ui.collections.MaterialCollectionsScreen
import androidx.compose.ui.platform.LocalContext
import com.capiqlo.gallery.data.HiddenLockStore
import com.capiqlo.gallery.ui.albums.AlbumPicker
import com.capiqlo.gallery.ui.components.ConfirmDialog
import com.capiqlo.gallery.ui.settings.AccentRow
import com.capiqlo.gallery.ui.theme.AccentPresets
import com.capiqlo.gallery.ui.components.DateTimeDialog
import com.capiqlo.gallery.ui.components.ProgressRing
import com.capiqlo.gallery.ui.components.Spinner
import com.capiqlo.gallery.ui.hidden.HiddenLockScreen
import com.capiqlo.gallery.ui.hidden.LockFlow
import com.capiqlo.gallery.ui.library.LibraryHeader
import com.capiqlo.gallery.ui.library.SelectionMark
import com.capiqlo.gallery.ui.onboarding.Onboarding
import com.capiqlo.gallery.ui.settings.LicensesScreen
import com.capiqlo.gallery.ui.settings.ResizeDialog
import com.capiqlo.gallery.ui.components.Confirmation
import com.capiqlo.gallery.ui.components.GlassIconButton
import com.capiqlo.gallery.ui.components.GlassMenu
import com.capiqlo.gallery.ui.components.GlassTabBar
import com.capiqlo.gallery.ui.components.GlassTextButton
import com.capiqlo.gallery.ui.components.CapiqloTab
import com.capiqlo.gallery.ui.components.MenuItem
import com.capiqlo.gallery.ui.components.RenameDialog
import com.capiqlo.gallery.ui.editor.EditorChip
import com.capiqlo.gallery.ui.editor.EditorIconButton
import com.capiqlo.gallery.ui.editor.EditorSlider
import com.capiqlo.gallery.ui.editor.EditorTabs
import com.capiqlo.gallery.ui.icons.CapiqloIcons
import com.capiqlo.gallery.ui.library.ZoomLevel
import com.capiqlo.gallery.ui.search.SearchField
import com.capiqlo.gallery.ui.selection.SelectionActionBar
import com.capiqlo.gallery.ui.viewer.DetailsSheet
import com.capiqlo.gallery.ui.selection.SelectionTopControls
import com.capiqlo.gallery.ui.settings.Blue
import com.capiqlo.gallery.ui.settings.Divider
import com.capiqlo.gallery.ui.settings.Green
import com.capiqlo.gallery.ui.settings.Group
import com.capiqlo.gallery.ui.settings.Indigo
import com.capiqlo.gallery.ui.settings.LargeTitle
import com.capiqlo.gallery.ui.settings.NumberRow
import com.capiqlo.gallery.ui.settings.Orange
import com.capiqlo.gallery.ui.settings.PickerRow
import com.capiqlo.gallery.ui.settings.SettingsPage
import com.capiqlo.gallery.ui.settings.SettingsRow
import com.capiqlo.gallery.ui.settings.ToggleRow
import com.capiqlo.gallery.ui.theme.AlwaysDark
import com.capiqlo.gallery.ui.theme.DesignStyle
import com.capiqlo.gallery.ui.theme.LocalStyle
import com.capiqlo.gallery.ui.theme.MaterialPalette
import com.capiqlo.gallery.ui.theme.CapiqloTheme
import com.capiqlo.gallery.ui.theme.StyleSetting
import com.capiqlo.gallery.ui.transition.CoverTransition
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws Capiqlo's shared components in each style (Settings → Appearance → Style), light and dark,
 * off the phone. It fails if anything throws while composing or drawing, or draws nothing; the
 * pictures land in app/build/style-shots for a look.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class StyleRenderTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private class Look(
        val name: String,
        val style: DesignStyle,
        val dark: Boolean,
        val accent: Color? = null,
        val palette: MaterialPalette = MaterialPalette.Tonal,
        val pureBlack: Boolean = false,
    )

    private val looks = listOf(
        Look("capiqlo-dark", DesignStyle.Capiqlo, dark = true),
        Look("capiqlo-light", DesignStyle.Capiqlo, dark = false),
        Look("material-dark", DesignStyle.Material, dark = true),
        Look("material-light", DesignStyle.Material, dark = false),
        Look("material-pink-black", DesignStyle.Material, dark = true, accent = Color(0xFFFF4F9A), palette = MaterialPalette.Expressive, pureBlack = true),
        Look("material-wallpaper-black", DesignStyle.Material, dark = true, pureBlack = true),
        Look("material-fruit-light", DesignStyle.Material, dark = false, accent = Color(0xFF2FB344), palette = MaterialPalette.FruitSalad),
    )

    /** Draws [content] in every look, saving "<screen>-<look>.png". */
    private fun render(screen: String, content: @Composable () -> Unit) {
        for (look in looks) {
            val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            controller.get().setContent {
                CompositionLocalProvider(LocalStyle provides StyleSetting(look.style, accent = look.accent, palette = look.palette, pureBlack = look.pureBlack)) {
                    CapiqloTheme(darkTheme = look.dark) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
                    }
                }
            }
            compose.waitForIdle()
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            assertTrue("$screen in ${look.name} drew a single flat colour", pixels.distinct().size > 3)
            val out = File("build/style-shots").apply { mkdirs() }
            File(out, "$screen-${look.name}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            controller.pause().stop().destroy()
        }
    }

    /** Changing the style re-themes the screens in place: nothing they remember is lost. */
    @Test
    fun switchingStyleKeepsWhatScreensRemember() {
        var style by mutableStateOf(DesignStyle.Capiqlo)
        val remembered = mutableListOf<Any>()
        val material = mutableListOf<Boolean>()
        Robolectric.buildActivity(ComponentActivity::class.java).setup().get().setContent {
            CompositionLocalProvider(LocalStyle provides StyleSetting(style)) {
                CapiqloTheme(darkTheme = true) {
                    val token = remember { Any() }
                    val isMaterial = Capiqlo.material
                    SideEffect {
                        remembered += token
                        material += isMaterial
                    }
                }
            }
        }
        compose.waitForIdle()
        style = DesignStyle.Material
        compose.waitForIdle()
        style = DesignStyle.Capiqlo
        compose.waitForIdle()
        assertEquals(listOf(false, true, false), material)
        assertEquals("the content was rebuilt on a style change", 1, remembered.distinct().size)
    }

    @Test
    fun wallpaper() = render("wallpaper") {
        // A made-up picture: bands of colour, so the framing and the card's corners show.
        val picture = remember {
            Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888).also { b ->
                val canvas = android.graphics.Canvas(b)
                val paint = android.graphics.Paint()
                listOf(0xFF2E5E8C, 0xFF4F8F6B, 0xFFE0B04A, 0xFFC0563F, 0xFF6B4F8F, 0xFF2E5E8C).forEachIndexed { i, c ->
                    paint.color = c.toInt()
                    canvas.drawRect(0f, i * 150f, 600f, (i + 1) * 150f, paint)
                }
            }
        }
        com.capiqlo.gallery.ui.theme.AlwaysDark {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                com.capiqlo.gallery.ui.viewer.MaterialWallpaper(picture, remember { com.capiqlo.gallery.ui.viewer.Framing() }, 9f / 19.5f, onCancel = {}, onSet = {})
            }
        }
    }

    @Test
    fun settings() = render("settings") {
        SettingsPage(PaddingValues(top = 24.dp, bottom = 24.dp)) {
            LargeTitle("Appearance")
            Group("Display") {
                PickerRow("Theme", listOf("Match Phone", "Light", "Dark"), selected = 0, onSelect = {}, icon = CapiqloIcons.DarkTheme, iconColor = Indigo)
                Divider()
                ToggleRow("Reduce Motion", checked = true, onCheckedChange = {}, subtitle = "No flying photos, springs or bounces", icon = CapiqloIcons.Accessibility, iconColor = Blue)
                Divider()
                ToggleRow("Film Strip", checked = false, onCheckedChange = {}, icon = CapiqloIcons.Image, iconColor = Green)
            }
            Group("Style", footer = "Capiqlo is the app's own look.") {
                SettingsRow("Software Update", value = "0.4.0", onClick = {}, icon = CapiqloIcons.Import, iconColor = Orange)
                Divider()
                NumberRow("Frames a Second", value = 2, onValueChange = {}, min = 1, max = 60, unit = "fps")
            }
            Group("") {
                SettingsRow("Licences", onClick = {})
            }
        }
    }

    @Test
    fun bars() = render("bars") {
        val backdrop = rememberLayerBackdrop()
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(Color(0xFF7A8F6B)))
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(backdrop, CapiqloIcons.Back, "Back", {})
                    GlassIconButton(backdrop, CapiqloIcons.Settings, "Settings", {}, badge = true)
                    GlassTextButton(backdrop, "Select All", {})
                }
                SearchField(backdrop, query = "", onQueryChange = {}, autoFocus = false, onAutoFocused = {}, onSubmit = {})
                GlassTabBar(backdrop, selected = CapiqloTab.Library, onSelect = {}, searchSelected = false, onSearch = {})
                GlassTabBar(backdrop, selected = CapiqloTab.Collections, onSelect = {}, searchSelected = true, onSearch = {})
                GlassTabBar(
                    backdrop, selected = CapiqloTab.Library, onSelect = {}, searchSelected = false, onSearch = {},
                    zoomLevel = ZoomLevel.Months, showZoom = true,
                )
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    SelectionActionBar(
                        backdrop, hasSelection = true, inTrash = false, inHidden = false, allFavorite = true, showFavorite = true,
                        onShare = {}, onFavorite = {}, onDelete = {}, onRestore = {}, onDeleteForever = {}, onUnhide = {}, onMore = {},
                    )
                }
            }
        }
    }

    /** Material's Collections page: rows, the utility tiles, a Places placeholder, Documents and album cards. */
    @Test
    fun materialCollections() = render("material-collections") {
        val utilities = listOf(
            MediaCollection(CollectionKeys.Favorites, "Favourites", null, 128),
            MediaCollection(CollectionKeys.Videos, "Videos", null, 41),
            MediaCollection(CollectionKeys.Screenshots, "Screenshots", null, 902),
            MediaCollection(CollectionKeys.RecentlyDeleted, "Recently Deleted", null, 4),
            MediaCollection(CollectionKeys.Hidden, "Hidden", null, -1),
        )
        val folders = listOf("Camera", "WhatsApp Images", "Downloads", "Pictures").mapIndexed { i, name ->
            MediaCollection(CollectionKeys.folder(i.toLong()), name, null, 10 * (i + 1), relativePath = "DCIM/$name/", )
        }
        MaterialCollectionsScreen(
            utilities = utilities, hiddenLockSet = true, folders = folders, people = emptyList(),
            documents = listOf(DocumentKind(R.string.collections_doc_receipts, "receipt", null), DocumentKind(R.string.collections_doc_tickets, "ticket", null)),
            gridState = rememberLazyGridState(), contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp), onOpen = {},
            columns = 2, onColumnsChange = {}, selection = null, onSelectionChange = {},
            coverTransition = remember { CoverTransition() },
        )
    }

    @Test
    fun selection() = render("selection") {
        val backdrop = rememberLayerBackdrop()
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(Color(0xFF7A8F6B)))
            SelectionTopControls(backdrop, allSelected = false, onToggleAll = {}, onCancel = {}, title = "2 Selected", modifier = Modifier.align(Alignment.TopEnd))
            SelectionActionBar(
                backdrop, hasSelection = true, inTrash = false, inHidden = false, allFavorite = false, showFavorite = true,
                onShare = {}, onFavorite = {}, onDelete = {}, onRestore = {}, onDeleteForever = {}, onUnhide = {}, onMore = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    /** The viewer's details sheet, as far as it goes without a real file behind it. */
    @Test
    fun details() = render("details") {
        val backdrop = rememberLayerBackdrop()
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(Color(0xFF7A8F6B)))
            DetailsSheet(
                item = com.capiqlo.gallery.data.media(7, takenAt = 1_760_000_000_000L, name = "IMG_2041.jpg", size = 2_400_000),
                backdrop = backdrop, locationRefresh = 0, people = emptyList(), onOpenPerson = {}, onNameFace = { _, _ -> },
                showMaps = false, onOpenMap = {}, onAllowLocation = {}, onRename = {}, onAdjustDate = {},
                onEditCaption = { _, _ -> }, captionVersion = 0, onSearch = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    @Test
    fun accent() = render("accent") {
        Column(Modifier.padding(top = 24.dp)) { AccentRow(accent = AccentPresets[2], onAccent = {}) }
    }

    @Test
    fun menu() = render("menu") {
        val backdrop = rememberLayerBackdrop()
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(Color(0xFF7A8F6B)))
            GlassMenu(
                backdrop, open = true, onDismiss = {},
                sections = listOf(
                    listOf(MenuItem("All Items", checked = true), MenuItem("Favourites"), MenuItem("Videos")),
                    listOf(MenuItem("Sort", value = "Date", submenu = emptyList()), MenuItem("Delete", destructive = true)),
                ),
                origin = TransformOrigin(1f, 0f),
                modifier = Modifier.align(Alignment.TopEnd).padding(24.dp),
            )
        }
    }

    @Test
    fun confirm() = render("confirm") {
        ConfirmDialog(
            Confirmation("Delete 3 Photos?", "They go to Recently Deleted for 30 days.", confirm = "Delete", destructive = true) {},
            onDismiss = {},
        )
    }

    @Test
    fun rename() = render("rename") {
        RenameDialog(currentName = "IMG_2041.jpg", onRename = {}, onDismiss = {})
    }

    @Test
    fun collections() = render("collections") {
        val utilities = listOf(
            MediaCollection(CollectionKeys.Favorites, "Favourites", null, 128),
            MediaCollection(CollectionKeys.Videos, "Videos", null, 41),
            MediaCollection(CollectionKeys.Screenshots, "Screenshots", null, 902),
            MediaCollection(CollectionKeys.RecentlyDeleted, "Recently Deleted", null, 4),
        )
        val folders = listOf("Camera", "WhatsApp Images", "Downloads", "Pictures").mapIndexed { i, name ->
            MediaCollection(CollectionKeys.folder(i.toLong()), name, null, 10 * (i + 1), relativePath = "DCIM/$name/")
        }
        CollectionsScreen(
            title = "Collections", utilities = utilities, hiddenLockSet = false, folders = folders, people = emptyList(),
            gridState = rememberLazyGridState(), contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp), onOpen = {},
            columns = 2, onColumnsChange = {}, selection = null, onSelectionChange = {},
            coverTransition = remember { CoverTransition() },
        )
    }

    @Test
    fun dateTime() = render("datetime") {
        // A fixed moment, so the picture is the same on every run.
        DateTimeDialog(original = 1_760_000_000_000L, count = 3, onAdjust = {}, onDismiss = {})
    }

    @Test
    fun resize() = render("resize") {
        ResizeDialog(count = 2, onSave = { _, _, _ -> }, onDismiss = {})
    }

    @Test
    fun albumPicker() = render("albumpicker") {
        val albums = listOf("Camera", "Screenshots", "Downloads").mapIndexed { i, name ->
            MediaCollection(CollectionKeys.folder(i.toLong()), name, null, 10 * (i + 1), relativePath = "DCIM/$name/")
        }
        AlbumPicker(open = true, title = "Move to Album", albums = albums, onPick = {}, onDismiss = {}, newAlbumPath = { it })
    }

    @Test
    fun lock() = render("lock") {
        val context = LocalContext.current
        HiddenLockScreen(LockFlow.Setup, remember { HiddenLockStore(context) }, onDone = {}, onCancel = {}, onForgot = {})
    }

    @Test
    fun onboarding() = render("onboarding") {
        Onboarding(hasAccess = true, onRequestAccess = {}, photos = emptyList(), onFinish = {})
    }

    @Test
    fun licenses() = render("licenses") {
        LicensesScreen(PaddingValues(top = 24.dp, bottom = 24.dp))
    }

    @Test
    fun marks() = render("marks") {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LibraryHeader("Library", "October 2026", topPadding = 8.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                SelectionMark(selected = true)
                SelectionMark(selected = false)
                Spinner()
                ProgressRing({ 0.6f })
            }
        }
    }

    @Test
    fun editor() = render("editor") {
        AlwaysDark {
            Column(
                Modifier.fillMaxSize().background(Color.Black).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EditorIconButton(CapiqloIcons.RotateLeft, "Rotate", {})
                    EditorIconButton(CapiqloIcons.Flip, "Flip", {}, active = true)
                    EditorChip("Original", selected = true, onClick = {})
                    EditorChip("Square", selected = false, onClick = {})
                    EditorChip("Exposure", selected = false, onClick = {}, detail = "+12")
                }
                EditorSlider(0.4f, {})
                EditorSlider(-0.6f, {})
                EditorSlider(0.3f, {}, min = 0f, max = 1f)
                EditorTabs(listOf("Crop", "Adjust", "Filters"), "Adjust", icon = { CapiqloIcons.Adjust }, label = { it }, onSelect = {})
            }
        }
    }
}
