package com.capiqlo.gallery.data

import com.capiqlo.gallery.ai.MediaRef

/** Converts a gallery item to the lightweight local media-reference shape used by cutout/search. */
fun MediaItem.toRef() = MediaRef(
    id = id,
    uri = uri,
    mimeType = mimeType,
    isVideo = isVideo,
    takenAt = takenAt,
    durationMs = durationMs,
    modified = modified,
    name = name,
)
