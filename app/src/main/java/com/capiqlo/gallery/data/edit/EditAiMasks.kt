package com.capiqlo.gallery.data.edit

import android.content.Context
import android.graphics.Bitmap
import com.capiqlo.gallery.ai.Cutout
import com.capiqlo.gallery.data.MediaItem

/** Model masks an edit needs: only the local, on-device subject mask. */
object EditAiMasks {
    private const val ReadSide = 1024

    fun needed(edit: PhotoEdit): Boolean = edit.masks.any { it.usesSubjects }

    fun complete(masks: AiMasks?, edit: PhotoEdit): Boolean =
        !edit.masks.any { it.usesSubjects } || masks?.subjects != null

    suspend fun of(context: Context, photo: Bitmap, edit: PhotoEdit, previous: AiMasks? = null): AiMasks? {
        val subjects = previous?.subjects?.let { previous.side to it }
            ?: if (edit.masks.any { it.usesSubjects } && Cutout.available(context)) {
                Cutout.subjects(context, photo)?.let { it.side to it.values }
            } else null
        return AiMasks.of(subjects, null)
    }

    suspend fun of(context: Context, item: MediaItem, edit: PhotoEdit): AiMasks? {
        if (!needed(edit)) return null
        val photo = PhotoEditSaver.decode(context, item, ReadSide) ?: return null
        return try { of(context, photo, edit) } finally { photo.recycle() }
    }
}
