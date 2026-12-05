package com.capiqlo.gallery.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/** Indexing was removed; the library no longer shows an indexing shelf. */
@Composable
fun IndexStatus(open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) = Unit

/** The library grid, without the indexing sheet around it. */
@Composable
fun IndexShelf(
    open: Boolean,
    top: Dp,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    content()
}
