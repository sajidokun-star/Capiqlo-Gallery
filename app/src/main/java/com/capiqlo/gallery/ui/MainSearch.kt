package com.capiqlo.gallery.ui

import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.capiqlo.gallery.R
import com.capiqlo.gallery.data.MediaCollection
import com.capiqlo.gallery.data.MediaItem
import com.capiqlo.gallery.data.SearchIndex
import com.capiqlo.gallery.ui.search.SearchSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What [MainState.searchResults] hands back to [MainScaffold]. */
internal class SearchResults(
    val searchSections: List<SearchSection>?,
    val smartPending: Boolean,
    val personMatches: List<Pair<com.capiqlo.gallery.ai.Person, MediaItem>>,
    val unnamedSubject: Pair<com.capiqlo.gallery.ai.Person, MediaItem>?,
    val searchAlbums: List<MediaCollection>,
    val searchSuggestions: List<String>,
    val rememberSearch: (String) -> Unit,
    val smartSuggestions: List<Pair<String, MediaItem>>,
)

/** Search over names, folders, dates and the captions the user wrote. No models, no network. */
@Composable
internal fun MainState.searchResults(
    library: List<MediaItem>?,
    folders: List<MediaCollection>,
    people: List<Pair<com.capiqlo.gallery.ai.Person, MediaItem>>,
    allPeople: List<Pair<com.capiqlo.gallery.ai.Person, MediaItem>>,
): SearchResults {
    val searchIndex by produceState<SearchIndex?>(null, library) {
        value = library?.let { withContext(Dispatchers.Default) { SearchIndex.build(it) } }
    }
    val keywordResults by produceState<List<MediaItem>?>(null, searchIndex, searchQuery) {
        val index = searchIndex ?: return@produceState
        value = withContext(Dispatchers.Default) { index.search(searchQuery) }
    }
    val captionMatches by produceState<List<Long>?>(null, searchQuery) {
        val query = searchQuery.trim()
        value = if (query.length < 2) null else withContext(Dispatchers.IO) {
            com.capiqlo.gallery.data.CaptionStore.of(context).search(query)
        }
    }
    val searchDetails = remember(searching) { prefs.searchDetails }
    val searchSections = remember(keywordResults, captionMatches, library, searchDetails) {
        val keyword = keywordResults ?: return@remember null
        val byId = library.orEmpty().associateBy { it.id }
        val captions = captionMatches.orEmpty().mapNotNull { byId[it] }.sortedByDescending { it.takenAt }
        if (!searchDetails) {
            val seen = keyword.mapTo(HashSet()) { it.id }
            listOf(SearchSection(SearchSection.All, 0, keyword + captions.filter { seen.add(it.id) }))
        } else listOf(
            SearchSection(SearchSection.Names, R.string.main_search_section_names, keyword),
            SearchSection("captions", R.string.main_search_section_captions, captions),
        )
    }
    LaunchedEffect(searchQuery) { searchExpanded = emptySet() }
    val searchAlbums = remember(folders, searchQuery) {
        val terms = SearchIndex.terms(searchQuery)
        if (terms.isEmpty()) emptyList()
        else folders.filter { album ->
            val words = SearchIndex.terms(album.title)
            terms.all { term -> words.any { SearchIndex.matchScore(term, it) > 0 } }
        }
    }
    val searchSuggestions = remember(library, folders) {
        val years = library.orEmpty().asReversed().asSequence()
            .map { java.util.Calendar.getInstance().apply { timeInMillis = it.takenAt }.get(java.util.Calendar.YEAR).toString() }
            .distinct().take(2).toList()
        listOf("Videos", "Screenshots", "Favorites") + years + folders.take(3).map { it.title }
    }
    val rememberSearch = { query: String ->
        prefs.addRecentSearch(query)
        recentSearches = prefs.recentSearches
    }
    return SearchResults(
        searchSections, false, emptyList(), null, searchAlbums, searchSuggestions, rememberSearch, emptyList(),
    )
}
