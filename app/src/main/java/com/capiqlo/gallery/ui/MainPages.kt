package com.capiqlo.gallery.ui

import android.app.Activity
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import com.capiqlo.gallery.ui.components.appleBackwardTransform
import com.capiqlo.gallery.ui.components.appleForwardTransform
import com.capiqlo.gallery.ui.components.appleNoneTransform
import com.capiqlo.gallery.ui.components.appleTabTransform
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.capiqlo.gallery.R
import com.capiqlo.gallery.data.CollectionKeys
import com.capiqlo.gallery.data.ExcludedFolders
import com.capiqlo.gallery.data.LibrarySort
import com.capiqlo.gallery.data.MediaCollection
import com.capiqlo.gallery.data.MediaItem
import com.capiqlo.gallery.data.vault.Vault
import com.capiqlo.gallery.ui.collections.coverUnderlay
import com.capiqlo.gallery.ui.components.Confirmation
import com.capiqlo.gallery.ui.components.CapiqloTab
import com.capiqlo.gallery.ui.hidden.HiddenFolder
import com.capiqlo.gallery.ui.hidden.HiddenLock
import com.capiqlo.gallery.ui.hidden.HiddenScreen
import com.capiqlo.gallery.ui.hidden.LockFlow
import com.capiqlo.gallery.ui.library.GridSections
import com.capiqlo.gallery.ui.library.LibraryScreen
import com.capiqlo.gallery.ui.library.IndexShelf
import com.capiqlo.gallery.ui.library.TimelineScreen
import com.capiqlo.gallery.ui.library.ZoomLevel
import com.capiqlo.gallery.ui.library.periods
import com.capiqlo.gallery.ui.search.SearchScreen
import com.capiqlo.gallery.ui.search.SearchSection
import com.capiqlo.gallery.ui.settings.ExcludedFoldersScreen
import com.capiqlo.gallery.ui.settings.LicensesScreen
import com.capiqlo.gallery.ui.settings.SettingsCategory
import com.capiqlo.gallery.ui.settings.SettingsScreen
import com.capiqlo.gallery.ui.transition.CoverHeader
import com.capiqlo.gallery.ui.transition.CoverTransition
import com.capiqlo.gallery.ui.transition.HeroCover
import com.capiqlo.gallery.ui.transition.PhotoTransition
import com.capiqlo.gallery.ui.transition.coverPage
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.launch

/**
 * Where a page is: enough to draw it. The page on screen is the one for the app's current state;
 * in the Material style the one Back leads to is drawn from its own [PageNav] underneath.
 */
@androidx.compose.runtime.Immutable
internal data class PageNav(val searching: Boolean, val settingsPage: String?, val tab: CapiqloTab, val openCollection: String?) {
    /** A name for what this page remembers while it's under another. */
    val id: String get() = "$searching|$settingsPage|$tab|$openCollection"
}

/** Pages opened on a cover fly (albums/people): their motion belongs to [CoverTransition]. */
private fun PageNav.isCoverCollection(): Boolean {
    val key = openCollection ?: return false
    return CollectionKeys.isFolder(key) || CollectionKeys.personId(key) != null
}

/**
 * Where an iOS-style page transition starts from. Equality is by [kind] only, so changes that
 * keep the same kind (an album opening on its cover, a Settings category switch) update the
 * page in place instead of restarting the whole screen; Settings switches animate inside
 * `SettingsScreen`, album/person opens animate through the cover transition.
 */
private class PageAnimDest(val kind: String, val nav: PageNav, val depth: Int) {
    override fun equals(other: Any?): Boolean = other is PageAnimDest && kind == other.kind
    override fun hashCode(): Int = kind.hashCode()
}

private fun PageNav.animDest(): PageAnimDest {
    val cover = isCoverCollection()
    val kind = when {
        searching -> "search"
        settingsPage == SettingsLicenses -> SettingsLicenses
        settingsPage == SettingsExcluded -> SettingsExcluded
        settingsPage != null -> "settings"
        cover -> "tab:" + tab.name
        openCollection != null -> "collection:" + openCollection
        else -> "tab:" + tab.name
    }
    val depth = when {
        searching -> 2
        settingsPage == SettingsLicenses || settingsPage == SettingsExcluded -> 3
        settingsPage != null -> 1
        openCollection != null && !cover -> 2
        else -> 1
    }
    return PageAnimDest(kind, this, depth)
}

private fun applePageTransform(initial: PageAnimDest, target: PageAnimDest): ContentTransform {
    if (initial.kind == target.kind) return appleNoneTransform
    if (initial.nav.isCoverCollection() || target.nav.isCoverCollection()) return appleNoneTransform
    if (initial.kind.startsWith("tab:") && target.kind.startsWith("tab:")) return appleTabTransform
    return when {
        target.depth > initial.depth -> appleForwardTransform()
        target.depth < initial.depth -> appleBackwardTransform()
        else -> appleTabTransform
    }
}

/**
 * The page [MainScaffold] shows under its glass controls: Search, Settings and its sub-pages, the
 * Library with Years and Months, Hidden, or Collections, People and an open album or person.
 */
@NonRestartableComposable
@Composable
internal fun BoxScope.MainPages(
    s: MainState,
    pick: PickRequest?,
    library: List<MediaItem>?,
    allItems: List<MediaItem>?,
    excluded: com.capiqlo.gallery.data.Exclusions,
    hidden: List<MediaItem>?,
    hiddenAll: List<MediaItem>?,
    hiddenFolderList: List<HiddenFolder>?,
    utilities: List<MediaCollection>,
    folders: List<MediaCollection>,
    libraryItems: List<MediaItem>,
    librarySections: GridSections,
    openItems: List<MediaItem>?,
    collectionSections: GridSections?,
    months: List<com.capiqlo.gallery.ui.library.Period>,
    years: List<com.capiqlo.gallery.ui.library.Period>,
    selectedItems: List<MediaItem>,
    searchSections: List<SearchSection>?,
    searchAlbums: List<MediaCollection>,
    personMatches: List<Pair<com.capiqlo.gallery.ai.Person, MediaItem>>,
    unnamedSubject: Pair<com.capiqlo.gallery.ai.Person, MediaItem>?,
    smartPending: Boolean,
    smartSuggestions: List<Pair<String, MediaItem>>,
    searchSuggestions: List<String>,
    chronological: Boolean,
    scrollLabel: (MediaItem) -> String,
    statusTop: Dp,
    navBottom: Dp,
    gridPadding: PaddingValues,
    heroHeight: Dp,
    libraryGrid: LazyGridState,
    collectionGrid: LazyGridState,
    hiddenGrid: LazyGridState,
    searchGrid: LazyGridState,
    monthsList: LazyListState,
    yearsList: LazyListState,
    zoomBarScroll: NestedScrollConnection,
    transition: PhotoTransition,
    coverTransition: CoverTransition,
    activity: Activity?,
    exportLauncher: androidx.activity.compose.ManagedActivityResultLauncher<String, android.net.Uri?>,
    favoritesLauncher: androidx.activity.compose.ManagedActivityResultLauncher<Array<String>, android.net.Uri?>,
    importLauncher: androidx.activity.compose.ManagedActivityResultLauncher<Array<String>, android.net.Uri?>,
    itemsOf: (String) -> List<MediaItem>,
    personOf: (String?) -> com.capiqlo.gallery.ai.Person?,
    heroWithLabel: (String?) -> HeroCover?,
    setPicked: (Set<Long>?, List<MediaItem>) -> Unit,
    onGridColumns: (Int) -> Unit,
    onAlbumColumns: (Int) -> Unit,
    rememberSearch: (String) -> Unit,
    toast: (String) -> Unit,
    needsAllFiles: () -> Boolean,
    openHidden: () -> Unit,
    openViewer: (String, Int) -> Unit,
    collectionsPage: @Composable (Modifier) -> Unit,
    peoplePage: @Composable (Modifier) -> Unit,
    people: List<Pair<com.capiqlo.gallery.ai.Person, MediaItem>>,
    /** Material: the page Back leads to, and the pages behind that; and the gesture taking us there. */
    previous: PageNav?,
    trail: List<PageNav>,
    keepBeneath: Boolean,
    back: com.capiqlo.gallery.ui.components.BackGesture,
    documentsPage: @Composable (Modifier) -> Unit,
) {
    with(s) {
        // Its own lambda, as it was inside MainScaffold: a page's own changes rebuild only the page.
        // A page is drawn for a [PageNav], not for "where the app is now": in the Material style
        // the page to go back to is drawn too, under the one on top.
        val material = com.capiqlo.gallery.ui.theme.Capiqlo.material
        val wideWindow = com.capiqlo.gallery.ui.components.isWideWindow()
        val page: @Composable (PageNav) -> Unit = { nav ->
            // A keyboard's arrows and Enter move through this page's grid: only the page on top, viewer closed.
            val keysHere = viewerSource == null && pick == null && !nav.searching && nav.settingsPage == null &&
                nav == PageNav(searching, settingsPage, tab, openCollection)
            when {
                nav.searching -> SearchScreen(
                    query = searchQuery,
                    sections = searchSections,
                    lookingInside = smartPending,
                    expanded = searchExpanded,
                    onToggleSection = { id -> searchExpanded = if (id in searchExpanded) searchExpanded - id else searchExpanded + id },
                    activeSection = searchSection,
                    albums = searchAlbums,
                    people = personMatches,
                    unnamed = unnamedSubject,
                    onOpenPerson = { key ->
                        rememberSearch(searchQuery)
                        searching = false
                        settingsPage = null
                        tab = CapiqloTab.Collections
                        openCollection = key
                    },
                    onNamePerson = { person ->
                        personNameSuggestion = searchQuery.trim().split(Regex("\\s+")).joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
                        personNameRequest = person
                    },
                    recent = recentSearches,
                    suggested = smartSuggestions,
                    suggestions = if (smartSuggestions.isEmpty()) searchSuggestions else emptyList(),
                    onClearRecent = {
                        prefs.recentSearches = emptyList()
                        recentSearches = emptyList()
                    },
                    gridState = searchGrid,
                    // Material's field is at the bottom: the page starts right under the status bar.
                    contentPadding = PaddingValues(top = statusTop + (if (material && !com.capiqlo.gallery.ui.components.isWideWindow()) 8.dp else 72.dp), bottom = navBottom + 96.dp),
                    topPeople = people,
                    selection = selection.takeIf { pick == null },
                    onSelectionChange = { section, chosen ->
                        if (pick == null) {
                            // The selection bar acts on this section's list.
                            searchSection = section
                            selection = chosen
                        }
                    },
                    transition = transition,
                    onOpen = { section, index ->
                        rememberSearch(searchQuery)
                        searchSection = section
                        openViewer(CollectionKeys.Search, index)
                    },
                    onOpenAlbum = { key ->
                        searching = false
                        settingsPage = null
                        tab = CapiqloTab.Collections
                        openCollection = key
                    },
                    onSuggestion = { searchQuery = it },
                    picked = if (pick?.multiple == true) picked.keys else null,
                    columns = searchColumns,
                    onColumnsChange = {
                        searchColumns = it
                        if (wideWindow) prefs.searchColumnsWide = it else prefs.searchColumns = it
                    },
                )
                library == null -> Unit
                nav.settingsPage == SettingsLicenses -> LicensesScreen(
                    contentPadding = PaddingValues(top = statusTop + 72.dp, bottom = navBottom + 96.dp),
                )
                nav.settingsPage == SettingsMain || nav.settingsPage?.startsWith(SettingsCategoryPrefix) == true -> SettingsScreen(
                    category = SettingsCategory.of(nav.settingsPage?.removePrefix(SettingsCategoryPrefix)),
                    highlight = settingsHighlight,
                    onOpenCategory = { category, highlight ->
                        settingsHighlight = highlight
                        settingsPage = settingsCategoryPage(category)
                    },
                    contentPadding = PaddingValues(top = statusTop + 72.dp, bottom = navBottom + 96.dp),
                    onOpenLicenses = { settingsPage = SettingsLicenses },
                    onConfirm = { confirmation = it },
                    onEnterHfToken = { enteringHfToken = true },
                    hfTokenVersion = hfTokenVersion,
                    onOpenExcluded = { settingsPage = SettingsExcluded },
                    onOpenHidden = {
                        // Hidden lives in Collections; go there, then unlock.
                        settingsPage = null
                        tab = CapiqloTab.Collections
                        openHidden()
                    },
                    hiddenLockSet = lockSet,
                    onChangeLock = { lockFlow = if (lockSet) LockFlow.Change else LockFlow.Setup },
                    biometricsOn = lockSet && biometrics,
                    onToggleBiometrics = toggle@{
                        val host = activity ?: return@toggle
                        if (biometrics) {
                            lockStore.biometrics = false
                            biometrics = false
                        } else if (HiddenLock.biometricsAvailable(host)) {
                            // Turning it on proves the fingerprint or face works first.
                            HiddenLock.biometric(host, context.getString(R.string.common_cancel), onSuccess = {
                                lockStore.biometrics = true
                                biometrics = true
                            }, onFallback = {})
                        } else {
                            toast(context.getString(R.string.main_biometrics_missing))
                        }
                    },
                    excludedCount = excluded.excluded.size,
                    encryptHidden = encryptHidden,
                    onToggleEncryptHidden = toggle@{ on ->
                        if (!lockStore.isSet) {
                            toast(context.getString(R.string.main_lock_needed_for_encrypt))
                            return@toggle
                        }
                        if (needsAllFiles()) return@toggle
                        confirmation = if (on) {
                            Confirmation(
                                title = context.getString(R.string.main_encrypt_hidden_title),
                                message = hidden?.filterNot(Vault::isVault)?.size?.let { context.resources.getQuantityString(R.plurals.main_encrypt_hidden_message_count, it, it) }
                                    ?: context.getString(R.string.main_encrypt_hidden_message_all),
                                confirm = context.getString(R.string.main_encrypt),
                            ) {
                                pendingEncryption = true
                                lockFlow = LockFlow.Confirm
                            }
                        } else {
                            Confirmation(
                                title = context.getString(R.string.main_decrypt_hidden_title),
                                message = context.getString(R.string.main_decrypt_hidden_message),
                                confirm = context.getString(R.string.main_decrypt),
                            ) {
                                pendingEncryption = false
                                lockFlow = LockFlow.Confirm
                            }
                        }
                    },
                    appLockOn = appLockOn,
                    onToggleAppLock = { on ->
                        if (on && !lockStore.isSet) {
                            // App Lock uses the same lock as Hidden: set one up first.
                            setupForAppLock = true
                            lockFlow = LockFlow.Setup
                        } else {
                            prefs.appLock = on
                            appLockOn = on
                            activity?.let(AppLock::settingsChanged)
                        }
                    },
                    onExport = {
                        exportLauncher.launch("Capiqlo settings ${java.time.LocalDate.now()}.json")
                    },
                    onImportFavorites = {
                        favoritesLauncher.launch(arrayOf("text/plain", "application/json", "application/octet-stream"))
                    },
                    onImport = {
                        confirmation = Confirmation(
                            title = context.getString(R.string.main_import_settings_title),
                            message = context.getString(R.string.main_import_settings_message),
                            confirm = context.getString(R.string.main_import),
                        ) { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
                    },
                )
                nav.settingsPage == SettingsExcluded -> {
                    val all = allItems.orEmpty()
                    // Hidden folders count too, once Hidden has been scanned.
                    val hiddenFiles = hiddenAll.orEmpty()
                    ExcludedFoldersScreen(
                        exclusions = excluded,
                        tree = remember(all, hiddenFiles) { com.capiqlo.gallery.data.FolderTree.of(all + hiddenFiles) },
                        suggestions = remember(excluded, all) { ExcludedFolders.suggestions(all, excluded) },
                        contentPadding = PaddingValues(top = statusTop + 72.dp, bottom = navBottom + 96.dp),
                        onExclude = { viewModel.exclude(listOf(it)) },
                        onInclude = viewModel::include,
                        onShowAnyway = viewModel::showAnyway,
                        onStopShowing = viewModel::stopShowing,
                    )
                }
                nav.tab == CapiqloTab.Library -> IndexShelf(
                    open = indexOpen && material && pick == null && selection == null,
                    top = gridPadding.calculateTopPadding(),
                    onClose = { indexOpen = false },
                    onOpenSettings = { settingsPage = settingsCategoryPage(SettingsCategory.Library) },
                ) { Box(Modifier.nestedScroll(zoomBarScroll)) {
                    LibraryScreen(
                        keyboard = keysHere,
                        title = pickTitle(pick, picked.size) ?: selection?.let { selectionTitle(selectedItems) } ?: stringResource(R.string.main_library),
                        selection = if (pick?.multiple == true) picked.keys else selection,
                        onSelectionChange = {
                            when {
                                pick?.multiple == true -> setPicked(it, libraryItems)
                                pick == null -> selection = it
                            }
                        },
                        gridStyle = gridStyle,
                        columns = gridColumns,
                        onColumnsChange = onGridColumns,
                        emptyText = stringResource(filter.emptyText),
                        startAtEnd = chronological,
                        // Material's Photos page has no title (its selection bar says how many); picking still names what's wanted.
                        showHeader = !material || pick != null,
                        showMonth = sort == LibrarySort.Date,
                        scrollLabel = scrollLabel,
                        sections = librarySections,
                        curvedEdge = curvedEdge,
                        items = libraryItems,
                        gridState = libraryGrid,
                        contentPadding = gridPadding,
                        transition = transition,
                        onOpen = { index -> openViewer(CollectionKeys.Library, index) },
                        // Stays composed under Years/Months (hidden, so not drawn): coming back to
                        // All is instant and keeps its scroll position.
                        modifier = Modifier.graphicsLayer { alpha = if (zoomLevel == ZoomLevel.All) 1f else 0f },
                    )
                    AnimatedContent(
                        targetState = zoomLevel,
                        transitionSpec = { appleTabTransform },
                        label = "zoomLevel",
                    ) { level ->
                        if (level != ZoomLevel.All) {
                            TimelineScreen(
                                periods = if (level == ZoomLevel.Years) years else months,
                                level = level,
                                listState = if (level == ZoomLevel.Years) yearsList else monthsList,
                                contentPadding = gridPadding,
                                emptyText = stringResource(filter.emptyText),
                                showHeader = !com.capiqlo.gallery.ui.theme.Capiqlo.material,
                                onOpen = { period ->
                                    if (level == ZoomLevel.Years) {
                                        zoomLevel = ZoomLevel.Months
                                        val first = months.indexOfFirst { it.year == period.year }
                                        if (first >= 0) scope.launch { monthsList.scrollToItem(first) }
                                    } else {
                                        zoomLevel = ZoomLevel.All
                                        scope.launch { libraryGrid.scrollToItem(librarySections.gridIndexOf(period.firstIndex)) }
                                    }
                                },
                            )
                        } else {
                            Box(Modifier.fillMaxSize())
                        }
                    }
                } }
                nav.openCollection == CollectionKeys.Hidden -> HiddenScreen(
                    encrypted = encryptHidden,
                    folders = hiddenFolderList,
                    gridState = hiddenGrid,
                    // Material's selection bar says how many; the page keeps its name.
                    title = albumSelection?.takeIf { !material }?.let { albumSelectionTitle(it.size, folders = true) } ?: stringResource(R.string.main_hidden),
                    columns = albumColumns,
                    onColumnsChange = onAlbumColumns,
                    selection = albumSelection,
                    onSelectionChange = { if (pick == null) albumSelection = it },
                    contentPadding = PaddingValues(top = statusTop + 72.dp, bottom = navBottom + 96.dp),
                    onOpen = { openCollection = it },
                )
                else -> {
                    // Collections and People keep one place here, under an album or person
                    // opened from them (see coverUnderlay): never rebuilt as its cover flies.
                    // Material stacks pages: Collections or People under an album is the page
                    // beneath (a layer of its own, below), not drawn again here.
                    val key = nav.openCollection
                    val fromPeople = CollectionKeys.personId(key) != null && personFromPeople
                    val coverPage = !material && key != null && (CollectionKeys.isFolder(key) || CollectionKeys.personId(key) != null)
                    if (key == null || (coverPage && !fromPeople)) {
                        collectionsPage(if (key == null) Modifier else Modifier.coverUnderlay(coverTransition))
                    }
                    if (key == CollectionKeys.People || (coverPage && fromPeople)) {
                        peoplePage(if (key == CollectionKeys.People) Modifier else Modifier.coverUnderlay(coverTransition))
                    }
                    if (key == CollectionKeys.Documents) documentsPage(Modifier)
                    if (key != null && key != CollectionKeys.People && key != CollectionKeys.Documents) {
                        val cover = heroWithLabel(key)
                        // Material: a kind of document has a page of its own design (a plain
                        // title, how many, and the other kinds a tap away), not an album's.
                        val docQuery = if (material && pick == null) CollectionKeys.documentQuery(key) else null
                        val docTop = statusTop + 152.dp
                        // What's worked out for the open collection is this page's when it's the one open.
                        val isOpen = key == openCollection
                        val items = if (isOpen) openItems ?: itemsOf(key) else itemsOf(key)
                        // A wide window: the cover and its details stand in a column beside the grid.
                        val split = cover != null && com.capiqlo.gallery.ui.components.splitPages()
                        LibraryScreen(
                            keyboard = keysHere && isOpen,
                            title = pickTitle(pick, picked.size) ?: selection?.takeIf { !material }?.let { selectionTitle(selectedItems) }
                                ?: personOf(key)?.let { it.name ?: stringResource(R.string.main_add_name) }
                                ?: CollectionKeys.documentQuery(key)?.let { query ->
                                    com.capiqlo.gallery.ui.collections.DocumentKinds.firstOrNull { it.second == query }?.let { stringResource(it.first) }
                                }
                                ?: (utilities + folders).firstOrNull { it.key == key }?.title
                                ?: hiddenFolderList?.firstOrNull { it.collection.key == key }?.collection?.title.orEmpty(),
                            selection = if (pick?.multiple == true) picked.keys else selection,
                            onSelectionChange = {
                                when {
                                    pick?.multiple == true -> setPicked(it, itemsOf(key))
                                    pick == null -> selection = it
                                }
                            },
                            gridStyle = gridStyle,
                            columns = gridColumns,
                            onColumnsChange = onGridColumns,
                            items = items,
                            sections = collectionSections.takeIf { isOpen },
                            curvedEdge = curvedEdge,
                            startAtEnd = (chronological && cover == null) || key == CollectionKeys.RecentlyDeleted,
                            showMonth = sort == LibrarySort.Date || key == CollectionKeys.RecentlyDeleted,
                            scrollLabel = if (key == CollectionKeys.RecentlyDeleted) { item -> ScrollMonth.format(java.util.Date(item.takenAt)) } else scrollLabel,
                            gridState = collectionGrid,
                            contentPadding = PaddingValues(top = if (split) statusTop + 72.dp else if (cover != null) heroHeight + 2.dp else statusTop + 152.dp, bottom = navBottom + 96.dp),
                            titleTopPadding = if (split) 8.dp else 64.dp,
                            // Beside the cover's column, the title is there already: over the grid only for a selection's count.
                            showHeader = docQuery == null && (!split || selection != null),
                            topContent = if (docQuery == null) null else { headerModifier ->
                                com.capiqlo.gallery.ui.collections.DocumentsHeader(
                                    kinds = com.capiqlo.gallery.ui.collections.DocumentKinds.filter { it.second == docQuery || !documentItems[it.second].isNullOrEmpty() },
                                    selected = docQuery,
                                    count = items.size,
                                    onKind = { openCollection = CollectionKeys.documents(it) },
                                    modifier = headerModifier,
                                    selecting = selection != null,
                                )
                            },
                            hero = cover?.takeIf { !split }?.let { c -> { heroModifier -> CoverHeader(c, coverTransition, heroModifier) } },
                            side = cover?.takeIf { split }?.let { c ->
                                { sideModifier ->
                                    val person = personOf(key)
                                    // Who else is in these photos: named people, the most shared first.
                                    val together = remember(items, people, person) { com.capiqlo.gallery.ui.library.together(items, people, person) }
                                    com.capiqlo.gallery.ui.library.CoverSide(
                                        cover = c,
                                        items = items,
                                        person = person,
                                        folder = folders.firstOrNull { it.key == key }?.relativePath.orEmpty(),
                                        together = together,
                                        onRename = { personNameRequest = person },
                                        onMerge = {
                                            mergeFrom = person?.id
                                            openCollection = CollectionKeys.People
                                        },
                                        onOpenPerson = { openCollection = CollectionKeys.person(it.id) },
                                        transition = coverTransition,
                                        statusTop = statusTop,
                                        modifier = sideModifier,
                                    )
                                }
                            },
                            sideWidth = com.capiqlo.gallery.ui.transition.SplitWidth,
                            heroHeight = heroHeight,
                            modifier = Modifier.coverPage(coverTransition),
                            emptyText = stringResource(
                                if (key.startsWith("empty:")) R.string.main_album_empty_hint else R.string.main_no_photos_or_videos,
                            ),
                            transition = transition,
                            onOpen = { index -> openViewer(key, index) },
                        )
                    }
                }
            }
        }
        val current = PageNav(searching, settingsPage, tab, openCollection)
        if (!material) {
            // Capiqlo's own style: one page at a time, with iOS-style spring transitions between
            // destinations. Album/person opens keep their cover fly (same anim kind, in place).
            // AnimatedContent compares destinations by kind only (so a Settings category switch
            // or an album open stays in place), which means its stored destination can lag the
            // latest nav: the current/entering page always reads the latest nav, while a page
            // on its way out keeps its own.
            val latestNav by androidx.compose.runtime.rememberUpdatedState(current)
            AnimatedContent(
                targetState = current.animDest(),
                transitionSpec = { applePageTransform(initialState, targetState) },
                label = "applePage",
                modifier = Modifier.fillMaxSize(),
            ) { dest ->
                val nav = if (dest.kind == latestNav.animDest().kind) latestNav else dest.nav
                androidx.compose.runtime.CompositionLocalProvider(
                    com.capiqlo.gallery.ui.settings.LocalSettingsScroll provides nav.settingsPage?.let { settingsScroll(it) },
                ) { page(nav) }
            }
        } else {
            // Material: the page on top and, while it's on its way out (or its cover is flying),
            // the page beneath it. Keyed by where each is, so the one beneath simply stays when
            // the top one goes; each keeps what it remembers (scroll, a search typed) while under.
            val holder = rememberSaveableStateHolder()
            val beneath = previous?.takeIf { back.active || coverTransition.flying || keepBeneath }
            val known = remember { HashSet<String>() }
            LaunchedEffect(current, previous) {
                // Pages no longer on the way back are forgotten: next time they open fresh.
                val live = setOfNotNull(current.id, previous?.id) + trail.map { it.id }
                known.filter { it !in live }.forEach { holder.removeState(it); known.remove(it) }
                known += live
            }
            // Whichever edge the thumb came from, the page leaves the way Android's own back
            // animation does: out to the right, the page beneath coming from the left (mirrored
            // in right-to-left languages).
            val side = if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) -1f else 1f
            val scrim = MaterialTheme.colorScheme.scrim
            val backdropColor = MaterialTheme.colorScheme.background
            for (nav in listOfNotNull(beneath, current)) {
                key(nav) {
                    val top = nav == current
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val pull = back.eased
                                val out = back.commit
                                if (top) {
                                    // Pulls away: smaller, rounder and aside; then off that way.
                                    if (pull > 0f || out > 0f) {
                                        val scale = 1f - 0.1f * pull
                                        scaleX = scale
                                        scaleY = scale
                                        // Far enough aside that the page beneath is plainly there to see.
                                        translationX = side * size.width * (0.16f * pull + 0.84f * out)
                                        alpha = 1f - out * out
                                        shape = RoundedCornerShape(32.dp.toPx() * pull)
                                        clip = true
                                    }
                                } else if (back.active) {
                                    // Comes forward from a little way back.
                                    val near = 0.94f + 0.06f * maxOf(out, pull * 0.35f)
                                    scaleX = near
                                    scaleY = near
                                    // And drifts in from the other side.
                                    translationX = -side * size.width * 0.05f * (1f - maxOf(out, pull * 0.5f))
                                } else {
                                    // Under an album or person: seen only while its cover flies.
                                    alpha = coverTransition.parentAlpha()
                                    val s = coverTransition.parentScale()
                                    scaleX = s
                                    scaleY = s
                                }
                            }
                            // Opaque, so the page beneath shows only where this one has pulled away;
                            // an album or person arriving on its cover fades in over what's beneath.
                            .drawBehind {
                                val cover = top && (CollectionKeys.isFolder(nav.openCollection) || CollectionKeys.personId(nav.openCollection) != null)
                                drawRect(backdropColor, alpha = if (cover && !nav.searching && nav.settingsPage == null) coverTransition.pageAlpha() else 1f)
                            }
                            .drawWithContent {
                                drawContent()
                                // Dimmed while it's the page beneath, lifting as it comes forward.
                                if (!top && back.active) drawRect(scrim, alpha = 0.36f * (1f - back.commit) * (1f - back.eased * 0.4f))
                            }
                            // Touches belong to the page on top.
                            .pointerInput(Unit) {},
                    ) {
                        holder.SaveableStateProvider(nav.id) {
                            androidx.compose.runtime.CompositionLocalProvider(
                                com.capiqlo.gallery.ui.settings.LocalSettingsScroll provides nav.settingsPage?.let { settingsScroll(it) },
                            ) { page(nav) }
                        }
                    }
                }
            }
        }

    }
}
