package com.capiqlo.gallery.ui

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.capiqlo.gallery.R
import com.capiqlo.gallery.data.AlbumSettings
import com.capiqlo.gallery.data.AlbumSort
import com.capiqlo.gallery.data.CollectionKeys
import com.capiqlo.gallery.data.LibraryFilter
import com.capiqlo.gallery.data.MediaActions
import com.capiqlo.gallery.data.MediaItem
import com.capiqlo.gallery.ui.components.Confirmation
import com.capiqlo.gallery.ui.components.GlassIconButton
import com.capiqlo.gallery.ui.components.GlassMenu
import com.capiqlo.gallery.ui.components.GlassMorphButton
import com.capiqlo.gallery.ui.components.GlassTextButton
import com.capiqlo.gallery.ui.components.CapiqloTab
import com.capiqlo.gallery.ui.components.MenuItem
import com.capiqlo.gallery.ui.icons.CapiqloIcons
import com.capiqlo.gallery.ui.search.SearchField
import com.capiqlo.gallery.ui.selection.SelectionTopControls
import com.capiqlo.gallery.ui.theme.LocalGlassColors
import com.capiqlo.gallery.ui.transition.CoverTransition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The glass controls across the top of [MainScaffold], whichever page is showing: Select All and
 * Cancel, the search field, Empty Trash, the picker's buttons, the view and settings buttons with
 * their menus (Library, Collections, People, a person), and Back.
 */
@NonRestartableComposable
@Composable
internal fun BoxScope.MainTopControls(
    s: MainState,
    pick: PickRequest?,
    onPicked: (List<MediaItem>) -> Unit,
    onCancelPick: () -> Unit,
    backdrop: LayerBackdrop,
    navBottom: Dp,
    trash: List<MediaItem>,
    allPeople: List<Pair<com.capiqlo.gallery.ai.Person, MediaItem>>,
    people: List<Pair<com.capiqlo.gallery.ai.Person, MediaItem>>,
    albumKeys: List<String>,
    selectableItems: List<MediaItem>,
    selectedItems: List<MediaItem>,
    selecting: Boolean,
    viewerOpen: Boolean,
    inCollection: Boolean,
    inSettings: Boolean,
    updateWaiting: Boolean,
    coverTransition: CoverTransition,
    selectionLauncher: androidx.activity.compose.ManagedActivityResultLauncher<IntentSenderRequest, androidx.activity.result.ActivityResult>,
    personOf: (String?) -> com.capiqlo.gallery.ai.Person?,
    rememberSearch: (String) -> Unit,
    endSelection: () -> Unit,
    updateAlbums: ((AlbumSettings) -> AlbumSettings) -> Unit,
    popSettings: () -> Unit,
    closeCollection: (String?) -> Unit,
) {
    val material = com.capiqlo.gallery.ui.theme.Capiqlo.material
    with(s) {
        if (selecting && !viewerOpen) {
            val albums = albumSelection
            val chosenPeople = peopleSelection
            val peopleKeys = (if (showHiddenPeople) allPeople else people).map { CollectionKeys.person(it.first.id) }
            SelectionTopControls(
                backdrop = backdrop,
                allSelected = when {
                    chosenPeople != null -> chosenPeople.size == peopleKeys.size && peopleKeys.isNotEmpty()
                    albums != null -> albums.size == albumKeys.size && albumKeys.isNotEmpty()
                    else -> selectedItems.size == selectableItems.size && selectableItems.isNotEmpty()
                },
                onToggleAll = {
                    if (chosenPeople != null) {
                        peopleSelection = if (chosenPeople.size == peopleKeys.size) emptySet() else peopleKeys.toHashSet()
                    } else if (albums != null) {
                        albumSelection = if (albums.size == albumKeys.size) emptySet() else albumKeys.toHashSet()
                    } else {
                        selection = if (selectedItems.size == selectableItems.size) emptySet()
                        else selectableItems.mapTo(HashSet()) { it.id }
                    }
                },
                onCancel = { endSelection() },
                title = (chosenPeople?.size ?: albums?.size ?: selectedItems.size).let { n ->
                    androidx.compose.ui.res.pluralStringResource(R.plurals.main_n_selected, n, n)
                },
                // Material's is a bar across the top, under the status bar by its own padding.
                modifier = if (material) Modifier.align(Alignment.TopCenter) else Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        if (searching && !viewerOpen && !selecting) {
            SearchField(
                backdrop = backdrop,
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                autoFocus = focusSearch,
                onAutoFocused = { focusSearch = false },
                onSubmit = { rememberSearch(searchQuery) },
                // Material: at the bottom, under the thumb, riding up with the keyboard. A wide
                // window: centred across the top of the page, at a readable width, in both styles.
                modifier = if (com.capiqlo.gallery.ui.components.isWideWindow()) {
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(end = com.capiqlo.gallery.ui.components.SideRail)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .widthIn(max = com.capiqlo.gallery.ui.components.ReadableWidth)
                } else if (material) {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                } else {
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                },
            )
        }

        if (openCollection == CollectionKeys.RecentlyDeleted && tab == CapiqloTab.Collections && trash.isNotEmpty() &&
            !selecting && !viewerOpen && !searching && settingsPage == null && pick == null
        ) {
            GlassTextButton(
                backdrop = backdrop,
                text = stringResource(R.string.main_empty_trash),
                onClick = {
                    val n = trash.size
                    // With Media management on, Android deletes without asking; so Capiqlo always asks.
                    confirmation = Confirmation(
                        title = context.getString(R.string.main_empty_trash_title),
                        message = if (n == 1) context.getString(R.string.main_empty_trash_message_one)
                        else context.resources.getQuantityString(R.plurals.main_empty_trash_message, n, n),
                        confirm = context.getString(R.string.main_delete_forever_title_case),
                        destructive = true,
                    ) {
                        selectionLauncher.launch(
                            IntentSenderRequest.Builder(MediaActions.deleteForeverRequest(context, trash)).build(),
                        )
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        if (pick != null && !searching && !viewerOpen) {
            GlassTextButton(
                backdrop = backdrop,
                text = stringResource(R.string.common_cancel),
                onClick = onCancelPick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        if (pick?.multiple == true && picked.isNotEmpty()) {
            GlassTextButton(
                backdrop = backdrop,
                text = stringResource(R.string.main_pick_add_count, picked.size),
                onClick = { onPicked(picked.values.toList()) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = navBottom + 12.dp + 66.dp + 12.dp),
            )
        }

        // Material: how indexing is going, at the top left of Photos; opens the status in the page.
        if (material && tab == CapiqloTab.Library && !searching && selection == null && !viewerOpen && settingsPage == null && pick == null) {
            com.capiqlo.gallery.ui.library.IndexStatus(open = indexOpen, onToggle = { indexOpen = !indexOpen })
        }
        if (tab == CapiqloTab.Library && !searching && selection == null && !viewerOpen && settingsPage == null && pick == null) {
            TopEndButtons(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                GlassIconButton(
                    backdrop = backdrop,
                    icon = CapiqloIcons.Filter,
                    contentDescription = stringResource(R.string.main_view_options),
                    onClick = { menuOpen = !menuOpen },
                    // Blue while a filter is on, like iOS, so a filtered library is never a surprise.
                    tint = if (filter != LibraryFilter.All) MaterialTheme.colorScheme.primary else LocalGlassColors.current.content,
                )
                GlassIconButton(
                    backdrop = backdrop,
                    icon = CapiqloIcons.Settings,
                    contentDescription = stringResource(R.string.common_settings),
                    onClick = { settingsPage = SettingsMain },
                    badge = updateWaiting,
                )
            }
        }

        // While an album's or person's cover flies, Collections' buttons go with the page under it.
        val coverFromPeople = CollectionKeys.personId(openCollection) != null && personFromPeople
        val coverOverCollections = coverTransition.flying && !coverFromPeople && !coverTransition.overViewer
        if (tab == CapiqloTab.Collections && (openCollection == null || coverOverCollections) && settingsPage == null && !searching && !viewerOpen && !selecting && pick == null) {
            val leaving = Modifier.graphicsLayer {
                val c = if (openCollection == null) 0f else coverTransition.chrome()
                alpha = 1f - c
                scaleX = 1f - 0.3f * c
                scaleY = 1f - 0.3f * c
            }
            TopEndButtons(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                GlassIconButton(
                    backdrop = backdrop,
                    icon = CapiqloIcons.Filter,
                    contentDescription = stringResource(R.string.main_album_options),
                    onClick = { collectionsMenuOpen = !collectionsMenuOpen },
                    modifier = leaving,
                )
                GlassIconButton(
                    backdrop = backdrop,
                    icon = CapiqloIcons.Settings,
                    contentDescription = stringResource(R.string.common_settings),
                    onClick = { settingsPage = SettingsMain },
                    badge = updateWaiting,
                    // A person's ⋯ grows out of this one instead (below), in its place.
                    modifier = if (openCollection != null && CollectionKeys.personId(openCollection) != null) Modifier.graphicsLayer { alpha = 0f } else leaving,
                )
            }
        }
        BackHandler(enabled = collectionsMenuOpen) { collectionsMenuOpen = false }
        GlassMenu(
            backdrop = backdrop,
            open = collectionsMenuOpen && tab == CapiqloTab.Collections && openCollection == null && !viewerOpen && settingsPage == null,
            onDismiss = { collectionsMenuOpen = false },
            sections = listOf(
                // Tapping the current sort reverses it; another one starts in its usual order. The
                // menu stays open, so the order can be flipped right away.
                AlbumSort.entries.map { sort ->
                    val current = sort == albumSettings.sort
                    MenuItem(
                        context.getString(sort.label),
                        direction = if (current) !albumSettings.reversed else null,
                        keepOpen = true,
                    ) {
                        updateAlbums { it.copy(sort = sort, reversed = current && !it.reversed) }
                    }
                },
                listOf(MenuItem(stringResource(R.string.main_new_album_ellipsis)) { albumNameRequest = AlbumNameRequest(album = null) }),
            ),
            origin = TransformOrigin(1f, 0f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 64.dp, end = 16.dp),
        )

        // The People page: circles or rounded squares.
        if (inCollection && openCollection == CollectionKeys.People && !viewerOpen && !selecting) {
            GlassIconButton(
                backdrop = backdrop,
                icon = CapiqloIcons.Filter,
                contentDescription = stringResource(R.string.main_people_options),
                onClick = { peopleMenuOpen = !peopleMenuOpen },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        BackHandler(enabled = peopleMenuOpen) { peopleMenuOpen = false }
        GlassMenu(
            backdrop = backdrop,
            open = peopleMenuOpen && openCollection == CollectionKeys.People && inCollection,
            onDismiss = { peopleMenuOpen = false },
            sections = listOf(
                listOf(false to R.string.main_people_circles, true to R.string.main_people_squares).map { (square, label) ->
                    MenuItem(context.getString(label), checked = peopleSquare == square) {
                        peopleSquare = square
                        prefs.peopleSquare = square
                    }
                },
                listOf(MenuItem(stringResource(R.string.main_show_hidden_people), checked = showHiddenPeople) { showHiddenPeople = !showHiddenPeople }),
            ),
            origin = TransformOrigin(1f, 0f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 64.dp, end = 16.dp),
        )

        // A person's album: ⋯ for naming, merging and hiding them.
        val openPerson = if (inCollection && !viewerOpen && !selecting && pick == null) personOf(openCollection) else null
        if (openPerson != null && coverTransition.flying && !coverTransition.overViewer) {
            // The page underneath's rightmost button (Settings, or People's options) turns into ⋯.
            GlassMorphButton(
                backdrop = backdrop,
                from = if (coverFromPeople) CapiqloIcons.Filter else CapiqloIcons.Settings,
                to = CapiqloIcons.More,
                fraction = { coverTransition.chrome() },
                contentDescription = stringResource(R.string.main_person_options),
                onClick = {},
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        } else if (openPerson != null) {
            // Show and Sort, as in the Library (blue while a filter is on), then ⋯ for the person.
            TopEndButtons(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                GlassIconButton(
                    backdrop = backdrop,
                    icon = CapiqloIcons.Filter,
                    contentDescription = stringResource(R.string.main_view_options),
                    onClick = {
                        personMenuOpen = false
                        personViewMenuOpen = !personViewMenuOpen
                    },
                    tint = if (personFilter != LibraryFilter.All) MaterialTheme.colorScheme.primary else LocalGlassColors.current.content,
                )
                GlassIconButton(
                    backdrop = backdrop,
                    icon = CapiqloIcons.More,
                    contentDescription = stringResource(R.string.main_person_options),
                    onClick = {
                        personViewMenuOpen = false
                        personMenuOpen = !personMenuOpen
                    },
                )
            }
        }
        BackHandler(enabled = personViewMenuOpen) { personViewMenuOpen = false }
        GlassMenu(
            backdrop = backdrop,
            open = personViewMenuOpen && openPerson != null,
            onDismiss = { personViewMenuOpen = false },
            sections = listOf(
                com.capiqlo.gallery.ui.library.viewMenuItems(
                    filter = personFilter,
                    onFilter = { personFilter = it },
                    sort = personSort,
                    descending = personSortDescending,
                    onSort = { newSort, descending ->
                        personSort = newSort
                        personSortDescending = descending
                        prefs.personSort = newSort
                        prefs.personSortDescending = descending
                    },
                ),
            ),
            origin = TransformOrigin(1f, 0f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 64.dp, end = 16.dp + 48.dp + 10.dp),
        )
        BackHandler(enabled = personMenuOpen) { personMenuOpen = false }
        GlassMenu(
            backdrop = backdrop,
            open = personMenuOpen && openPerson != null,
            onDismiss = { personMenuOpen = false },
            sections = listOf(
                listOf(
                    MenuItem(stringResource(if (openPerson?.name == null) R.string.main_add_name_ellipsis else R.string.main_rename_ellipsis)) { personNameRequest = openPerson },
                    MenuItem(stringResource(R.string.main_merge_with_ellipsis)) {
                        mergeFrom = openPerson?.id
                        openCollection = CollectionKeys.People
                    },
                ),
                listOf(
                    if (openPerson?.hidden == true) MenuItem(stringResource(R.string.main_unhide_person)) {
                        val id = openPerson.id
                        scope.launch(Dispatchers.IO) { com.capiqlo.gallery.ai.FaceStore.of(context).setHidden(id, false) }
                    } else MenuItem(stringResource(R.string.main_hide_person)) {
                        val id = openPerson?.id ?: return@MenuItem
                        openCollection = if (personFromPeople) CollectionKeys.People else null
                        scope.launch(Dispatchers.IO) { com.capiqlo.gallery.ai.FaceStore.of(context).setHidden(id, true) }
                    },
                ),
            ),
            origin = TransformOrigin(1f, 0f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 64.dp, end = 16.dp),
        )

        // Material: an arrow at the top left of every page below the tabs. It goes back as the
        // back gesture does (through Android's back dispatcher), so the same page preview or cover
        // flight plays.
        if (material && (inCollection || inSettings || searching) && !viewerOpen && !selecting && pick == null) {
            val dispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            MaterialBackButton(
                onClick = { dispatcher?.onBackPressed() },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .graphicsLayer {
                        val c = if (coverOverCollections || coverTransition.overViewer) coverTransition.chrome() else 1f
                        alpha = c
                    },
            )
        }

        // Capiqlo's Back button (Material's is above).
        if ((inCollection || inSettings) && !viewerOpen && !material) {
            GlassIconButton(
                backdrop = backdrop,
                icon = CapiqloIcons.Back,
                contentDescription = stringResource(R.string.common_back),
                onClick = {
                    when {
                        inSettings -> popSettings()
                        openCollection == CollectionKeys.People && mergeFrom != null -> {
                            openCollection = CollectionKeys.person(mergeFrom!!)
                            mergeFrom = null
                        }
                        CollectionKeys.hiddenFolderId(openCollection.orEmpty()) != null -> openCollection = CollectionKeys.Hidden
                        CollectionKeys.personId(openCollection) != null && personFromPeople -> closeCollection(CollectionKeys.People)
                        else -> closeCollection(null)
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    // Collections has no Back: it comes and goes with an album's or person's flight.
                    .graphicsLayer {
                        val c = if (coverOverCollections || coverTransition.overViewer) coverTransition.chrome() else 1f
                        alpha = c
                        scaleX = 0.7f + 0.3f * c
                        scaleY = 0.7f + 0.3f * c
                    },
            )
        }
    }
}

/** Material's ← Back: a round tonal button, readable over a cover photo too; it turns round for right-to-left. */
@Composable
private fun MaterialBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.common_back)
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    Box(modifier) { com.capiqlo.gallery.ui.components.HoverTooltip(label) {
        androidx.compose.material3.FilledTonalIconButton(
            onClick = onClick,
            modifier = Modifier.size(48.dp),
            colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            androidx.compose.material3.Icon(
                CapiqloIcons.Back,
                contentDescription = label,
                modifier = Modifier.size(24.dp).graphicsLayer { if (rtl) scaleX = -1f },
            )
        }
    }
}
}

/**
 * A page's buttons at the top right: side by side on a phone; in a wide window stacked down the
 * right edge, above the side bar, so the edge holds every control and the page keeps its width.
 */
@Composable
private fun TopEndButtons(modifier: Modifier, content: @Composable () -> Unit) {
    if (com.capiqlo.gallery.ui.components.isWideWindow()) {
        androidx.compose.foundation.layout.Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}
