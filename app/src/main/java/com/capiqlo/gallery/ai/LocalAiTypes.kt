package com.capiqlo.gallery.ai

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import java.io.File

/**
 * Pure-Kotlin compatibility types for the few shared data shapes the gallery still carries.
 *
 * The heavyweight on-device ML stack (embeddings, face recognition, OCR and speech models) is
 * not included in this build. These types keep caption/filename search, cutout and ordinary
 * data plumbing compiling without any external AI/ONNX native libraries, while the removed
 * features simply report that nothing is available.
 */

/** A media item reference used by local search/cutout plumbing. */
data class MediaRef(
    val id: Long,
    val uri: Uri,
    val mimeType: String,
    val isVideo: Boolean,
    val takenAt: Long = 0L,
    val durationMs: Long = 0L,
    val modified: Long = 0L,
    val name: String = "",
)

/** A person record kept for compatibility with existing navigation/state plumbing. */
data class Person(
    val id: Long,
    val name: String? = null,
    val hidden: Boolean = false,
    val mediaIds: Set<Long> = emptySet(),
    val faceCount: Int = mediaIds.size,
    val coverMediaId: Long = 0L,
    val coverBox: List<Float> = emptyList(),
    val coverFaceId: Long = 0L,
    val coverInVideo: Boolean = false,
)

/** One detected face position, kept for compatibility with viewer plumbing. */
data class FaceIn(
    val id: Long,
    val person: Long? = null,
    val box: List<Float> = emptyList(),
    val atMs: Long? = null,
)

/** No face-recognition model ships in this build. */
class FaceRecognizer

/** No face-recognition model ships in this build. */
object FaceModel {
    fun recognizer(context: Context): FaceRecognizer = FaceRecognizer()
    fun installed(context: Context): Boolean = false
}

/** Face grouping is not performed in this build. */
object FaceGrouping {
    fun run(store: FaceStore, recognizer: FaceRecognizer) = Unit
}

/**
 * An empty face store. Existing People UI plumbing remains callable, but this build never
 * detects or groups faces, so every query returns no people/faces.
 */
class FaceStore private constructor() {
    fun indexed(): Map<Long, Long> = emptyMap()
    fun facesIn(itemId: Long): List<FaceIn> = emptyList()
    fun people(filter: (Long) -> Boolean = { true }): List<Person> = emptyList()
    fun startPerson(face: FaceIn, itemId: Long): Person = Person(
        id = face.person ?: 0L,
        mediaIds = setOf(itemId),
        coverMediaId = itemId,
        coverBox = face.box,
        coverFaceId = face.id,
        coverInVideo = face.atMs != null,
    )
    fun unstartPerson(id: Long) = Unit
    fun rename(id: Long, name: String?) = Unit
    fun merge(keep: Long, gone: Long) = Unit
    fun setCover(id: Long, mediaId: Long) = Unit
    fun setHidden(id: Long, hidden: Boolean) = Unit
    fun notThisPerson(id: Long, ids: Collection<Long>) = Unit

    companion object {
        private val instance = FaceStore()
        val changes: MutableStateFlow<Long> = MutableStateFlow(0L)

        fun of(context: Context): FaceStore = instance
        fun cropFile(context: Context, faceId: Long): File? = null
    }
}

/** Query parsing shared by local caption search. */
object QueryParts {
    /** Quoted phrases extracted from a query, plus whether a quote was left open. */
    data class Phrases(val phrases: List<List<String>>, val open: Boolean = false)

    fun words(query: String): List<String> =
        Regex("[\\p{L}\\p{N}]+").findAll(query.lowercase()).map { it.value }.toList()

    fun phrases(query: String): Phrases? {
        if ('"' !in query) return null
        val phrases = mutableListOf<List<String>>()
        var open = false
        var index = 0
        while (index < query.length) {
            val start = query.indexOf('"', index)
            if (start < 0) break
            val end = query.indexOf('"', start + 1)
            if (end < 0) {
                phrases += words(query.substring(start + 1))
                open = true
                break
            }
            phrases += words(query.substring(start + 1, end))
            index = end + 1
        }
        return Phrases(phrases.filter { it.isNotEmpty() }, open)
    }

    fun contains(text: String, phrases: Phrases): Boolean {
        if (phrases.phrases.isEmpty()) return false
        val textWords = words(text)
        return phrases.phrases.all { phrase ->
            if (phrase.size <= 1) phrase.all { it in textWords }
            else textWords.indices.any { start ->
                phrase.indices.all { offset -> textWords.getOrNull(start + offset) == phrase[offset] }
            }
        }
    }

    fun people(query: String, people: List<Person>): List<Person> {
        val terms = words(query)
        if (terms.isEmpty()) return emptyList()
        return people.filter { person ->
            val nameWords = words(person.name.orEmpty())
            terms.all { term -> nameWords.any { it.startsWith(term) } }
        }
    }
}

/** One semantic-search hit shape, retained only for compatibility. */
data class SmartHit(val mediaId: Long, val score: Float = 0f, val atMs: Long = 0L)

/** Semantic search is unavailable in this build, so searches always return no result. */
data class SmartResult(val hits: List<SmartHit> = emptyList(), val unnamedSubject: Person? = null)

/** Semantic search is unavailable in this build. */
object SmartSearch {
    suspend fun search(context: Context, query: String): SmartResult? = null
}

/** A suggested search term shape, retained only for compatibility. */
data class Suggestion(val term: String, val coverId: Long = 0L)

/** Search suggestions require the removed semantic index, so none are produced. */
object SearchSuggestions {
    suspend fun load(context: Context, model: AiModel): List<Suggestion> = emptyList()
    suspend fun looksLike(context: Context, model: AiModel, mediaId: Long): List<String> = emptyList()
}

/** A subtitle cue shape, retained only for compatibility. */
data class Cue(val startMs: Long, val endMs: Long, val text: String)

/** Speech-to-text is unavailable in this build; generated subtitles are always empty. */
object Subtitles {
    fun generate(context: Context, item: MediaRef, atMs: Long = 0L): Flow<List<Cue>> = flowOf(emptyList())
    fun saved(context: Context, item: MediaRef): Pair<List<Cue>, Boolean>? = null
    fun timestamped(cues: List<Cue>): String = cues.joinToString("\n") { cue ->
        "[${formatTime(cue.startMs)}] ${cue.text}"
    }
    fun srt(cues: List<Cue>): String = cues.mapIndexed { index, cue ->
        "${index + 1}\n${formatTime(cue.startMs)} --> ${formatTime(cue.endMs)}\n${cue.text}"
    }.joinToString("\n\n")
    fun vtt(cues: List<Cue>): String = buildString {
        append("WEBVTT\n")
        for (cue in cues) append("\n${formatTime(cue.startMs)} --> ${formatTime(cue.endMs)}\n${cue.text}\n")
    }

    private fun formatTime(ms: Long): String {
        val totalSeconds = ms / 1_000
        val hours = totalSeconds / 3_600
        val minutes = totalSeconds % 3_600 / 60
        val seconds = totalSeconds % 60
        val millis = ms % 1_000
        return "%02d:%02d:%02d,%03d".format(hours, minutes, seconds, millis)
    }
}

/** One recognised text line shape, retained only for compatibility. */
class TextReader private constructor() {
    class Line(
        val text: String,
        val corners: FloatArray,
        val starts: FloatArray,
        val ends: FloatArray,
    )
}

/** OCR/Live Text is unavailable in this build. */
object LiveText {
    class Result(val lines: List<TextReader.Line>, val width: Int, val height: Int)

    fun cached(item: MediaRef): Result? = null
    suspend fun stored(context: Context, item: MediaRef): Pair<Result?, TextStore.Known> =
        null to TextStore.Known.NoText
    suspend fun read(context: Context, item: MediaRef): Result? = null
    suspend fun readVideoFrame(context: Context, item: MediaRef, atMs: Long): Result? = null
    fun warm(context: Context) = Unit
    fun release() = Unit
}

/** OCR text storage is unavailable in this build. */
object TextStore {
    enum class Known { NotRead, NoText, HasText }

    fun of(context: Context): TextStore = this
    fun search(query: String): List<Long> = emptyList()
    fun searchPhrases(phrases: QueryParts.Phrases): List<Long> = emptyList()
}

/** Speech models are unavailable in this build. */
object SpeechModel {
    fun installed(context: Context): Boolean = false
}

/** A model identifier shape used only by old storage/backup plumbing. */
data class AiModel(val id: String, val label: String = id) {
    val bytes: Long get() = 0L
}

/** No downloadable models ship in this build. */
object ModelCatalog {
    val Fast: AiModel = AiModel("fast")
    val Accurate: AiModel = AiModel("accurate")
    val all: List<AiModel> = listOf(Accurate, Fast)
    fun byId(id: String): AiModel = all.firstOrNull { it.id == id } ?: Fast
}

/** Feature packs that formerly downloaded models. */
enum class ModelPack { Search, Text, Faces, Subtitles, Cutout }

/** Download progress shape used by storage plumbing; downloads never start in this build. */
sealed interface DownloadState {
    data object Idle : DownloadState
    data object Waiting : DownloadState
    data class Running(val pack: ModelPack, val done: Long = 0L, val total: Long = 0L) : DownloadState
    data class Failed(val pack: ModelPack, val message: String = "") : DownloadState
}

/** Model downloads are unavailable in this build. */
object ModelDownloads {
    val state: StateFlow<DownloadState> = MutableStateFlow(DownloadState.Idle)
    fun installed(context: Context): AiModel? = null
    fun model(context: Context): AiModel = ModelCatalog.Fast
    fun bytes(context: Context, pack: ModelPack): Long = 0L
    fun usable(context: Context, pack: ModelPack): Boolean = false
}

/** No NPU runtime ships in this build. */
object Npu {
    fun chip(context: Context): String? = null
}

/** Legacy video-text preference values, preserved so existing settings remain readable. */
data class VideoTextRates(
    val short: Int = 2,
    val medium: Int = 1,
    val long: Int = 1,
    val longMaxFrames: Int = 0,
) {
    fun forDuration(durationMs: Long): Int = when {
        durationMs <= ShortUpToMs -> short
        durationMs <= MediumUpToMs -> medium
        else -> long
    }

    fun times(durationMs: Long, fraction: Float? = null): List<Long> = emptyList()

    companion object {
        const val Max = 4
        const val MaxFramesPerRate = 60
        const val ShortUpToMs = 60_000L
        const val MediumUpToMs = 600_000L
    }
}
