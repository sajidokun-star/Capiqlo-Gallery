package com.capiqlo.gallery.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.capiqlo.gallery.R
import com.capiqlo.gallery.data.LibraryFilter
import com.capiqlo.gallery.data.LibrarySort
import com.capiqlo.gallery.ui.components.MenuItem

/**
 * Show, Sort and (for the Library) Grid, each one row with its current choice that opens its own
 * list, like iOS's nested menus: three rows instead of twelve. The Library's ≡ menu and a person's
 * ⋯ menu use them.
 */
@Composable
fun viewMenuItems(
    filter: LibraryFilter,
    onFilter: (LibraryFilter) -> Unit,
    sort: LibrarySort,
    descending: Boolean,
    onSort: (LibrarySort, descending: Boolean) -> Unit,
    gridStyle: GridStyle? = null,
    onGridStyle: (GridStyle) -> Unit = {},
): List<MenuItem> = buildList {
    add(
        MenuItem(
            stringResource(R.string.main_view_filter),
            value = stringResource(filter.label),
            submenu = LibraryFilter.entries.map { option ->
                MenuItem(stringResource(option.label), checked = option == filter) { onFilter(option) }
            },
        ),
    )
    val sortLabels = LibrarySort.entries.associateWith { stringResource(it.label) }
    add(
        MenuItem(
            stringResource(R.string.main_view_sort),
            value = sortLabels.getValue(sort),
            submenu = LibrarySort.entries.map { option ->
                // A new sort starts in its natural direction; the current one keeps its own.
                MenuItem(sortLabels.getValue(option), checked = option == sort) {
                    onSort(option, if (option == sort) descending else option.defaultDescending)
                }
            } + listOf(
                MenuItem(stringResource(sort.ascendingLabel), checked = !descending, startsGroup = true) { onSort(sort, false) },
                MenuItem(stringResource(sort.descendingLabel), checked = descending) { onSort(sort, true) },
            ),
        ),
    )
    if (gridStyle != null) {
        add(
            MenuItem(
                stringResource(R.string.main_view_grid),
                value = stringResource(gridStyle.label),
                submenu = GridStyle.entries.map { option ->
                    MenuItem(stringResource(option.label), checked = option == gridStyle) { onGridStyle(option) }
                },
            ),
        )
    }
}
