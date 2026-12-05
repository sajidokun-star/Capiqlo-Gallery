package com.capiqlo.gallery.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.net.Uri
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * A small, fully local subject cutout used by the gallery.
 *
 * There is no model download and no network access: a press picks the subject nearest the finger
 * with a colour-distance region grow on a downscaled copy of the photo. It is deliberately modest
 * on memory, which is what makes it usable on 2 GB phones. The result keeps the original position
 * of the picked area so the viewer can lift it from under the finger.
 */
object Cutout {

    /** The bitmap and where it belongs in the photo, in normalised (0..1) coordinates. */
    data class Result(val bitmap: Bitmap, val bounds: RectF)

    /** Per-pixel subject probabilities, for edits that need a subject mask. */
    class SubjectMasks(val side: Int, val values: FloatArray)

    private const val MaxSide = 720
    private const val Tolerance = 52

    /** Always available: this implementation ships inside the app. */
    fun available(context: Context): Boolean = true

    /** Nothing is cached between uses. */
    fun release() = Unit

    /** Decodes a photo at a bounded size so a cutout never loads a full-resolution bitmap. */
    private fun decode(context: Context, uri: Uri): Bitmap? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        return stream.use { input ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, bounds)
            val long = maxOf(bounds.outWidth, bounds.outHeight)
            val scale = if (long > MaxSide) long.toFloat() / MaxSide else 1f
            val options = BitmapFactory.Options().apply {
                inSampleSize = max(1, scale.toInt())
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            // Reopen: decodeStream consumed the first one.
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }
    }

    /**
     * Lifts the subject at [x], [y] (normalised photo coordinates) out of its background.
     * Returns null when the photo can't be read or the point is outside it.
     */
    suspend fun cut(context: Context, item: MediaRef, x: Float, y: Float): Result? {
        val photo = decode(context, item.uri) ?: return null
        val w = photo.width
        val h = photo.height
        if (w <= 0 || h <= 0) {
            photo.recycle()
            return null
        }
        val seedX = (x * w).toInt().coerceIn(0, w - 1)
        val seedY = (y * h).toInt().coerceIn(0, h - 1)
        val pixels = IntArray(w * h)
        photo.getPixels(pixels, 0, w, 0, 0, w, h)

        val seed = pixels[seedY * w + seedX]
        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0
        queue[tail++] = seedY * w + seedX
        visited[seedY * w + seedX] = true
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        while (head < tail) {
            val p = queue[head++]
            val px = p % w
            val py = p / w
            minX = min(minX, px)
            minY = min(minY, py)
            maxX = max(maxX, px)
            maxY = max(maxY, py)
            val colour = pixels[p]
            val neighbours = intArrayOf(p - 1, p + 1, p - w, p + w)
            for (n in neighbours) {
                if (n < 0 || n >= visited.size || visited[n]) continue
                val nx = n % w
                val ny = n / w
                if (abs(nx - px) + abs(ny - py) != 1) continue
                val c = pixels[n]
                val near = abs(((c shr 16) and 0xff) - ((colour shr 16) and 0xff)) +
                    abs(((c shr 8) and 0xff) - ((colour shr 8) and 0xff)) +
                    abs((c and 0xff) - (colour and 0xff)) < Tolerance
                if (!near) continue
                visited[n] = true
                queue[tail++] = n
            }
        }
        photo.recycle()

        val bw = maxX - minX + 1
        val bh = maxY - minY + 1
        if (bw < 4 || bh < 4) return null
        val crop = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        val out = IntArray(bw * bh)
        for (yy in minY..maxY) {
            for (xx in minX..maxX) {
                val src = yy * w + xx
                out[(yy - minY) * bw + (xx - minX)] = if (visited[src]) pixels[src] else 0
            }
        }
        crop.setPixels(out, 0, bw, 0, 0, bw, bh)
        return Result(
            crop,
            RectF(minX.toFloat() / w, minY.toFloat() / h, (maxX + 1).toFloat() / w, (maxY + 1).toFloat() / h),
        )
    }

    /** A coarse subject mask for the editor, from the same local region grow. */
    suspend fun subjects(context: Context, photo: Bitmap): SubjectMasks? {
        val side = min(MaxSide, max(photo.width, photo.height))
        val small = if (max(photo.width, photo.height) == side) photo
        else Bitmap.createScaledBitmap(photo, side, side, false)
        val owned = small !== photo
        val pixels = IntArray(side * side)
        small.getPixels(pixels, 0, side, 0, 0, side, side)
        val seed = pixels[side * (side / 2) + side / 2]
        val visited = BooleanArray(side * side)
        val queue = IntArray(side * side)
        var head = 0
        var tail = 0
        val start = side * (side / 2) + side / 2
        queue[tail++] = start
        visited[start] = true
        while (head < tail) {
            val p = queue[head++]
            val c = pixels[p]
            for (n in intArrayOf(p - 1, p + 1, p - side, p + side)) {
                if (n < 0 || n >= visited.size || visited[n]) continue
                if (abs(n % side - p % side) + abs(n / side - p / side) != 1) continue
                val v = pixels[n]
                if (abs(((v shr 16) and 0xff) - ((c shr 16) and 0xff)) +
                    abs(((v shr 8) and 0xff) - ((c shr 8) and 0xff)) +
                    abs((v and 0xff) - (c and 0xff)) >= Tolerance) continue
                visited[n] = true
                queue[tail++] = n
            }
        }
        if (owned) small.recycle()
        val values = FloatArray(side * side) { if (visited[it]) 1f else 0f }
        return SubjectMasks(side, values)
    }

    /** People outlines are a heavy feature; the local cutout does not draw them. */
    fun hasPeople(context: Context, item: MediaRef): Boolean = false

    /** People outlines are a heavy feature; the local cutout does not draw them. */
    fun outline(context: Context, item: MediaRef): List<FloatArray>? = null
}
