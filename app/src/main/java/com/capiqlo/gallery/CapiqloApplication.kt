package com.capiqlo.gallery

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.memory.MemoryCache
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.imageDecoderEnabled
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.gif.AnimatedImageDecoder
import coil3.request.Options
import com.github.awxkee.avifcoil.decoder.HeifDecoder
import com.github.awxkee.avifcoil.decoder.animation.AnimatedAvifDecoder
import com.awxkee.jxlcoder.coil.JxlDecoder
import coil3.svg.SvgDecoder
import coil3.video.VideoFrameDecoder
import com.capiqlo.gallery.data.GridThumbnailFetcher
import com.capiqlo.gallery.data.MediaThumbnailFetcher
import com.capiqlo.gallery.ui.AppLock
import androidx.work.WorkManager
import com.capiqlo.gallery.data.CapiqloPrefs
import com.capiqlo.gallery.data.vault.VaultFetcher

/** App-wide image loader, shared by the main app and the viewer other apps open. */
class CapiqloApplication : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        if (getProcessName() != packageName) return
        // A restore staged before the restart goes in now, before any database is opened.
        val restoredFavorites = com.capiqlo.gallery.data.backup.RestoreStaging.apply(this)
        AppLock.install(this)
        // A photo whose edit or rotation was cut off part-way (Capiqlo killed, phone off) gets its
        // old contents back. Off the main thread: it may write a file.
        Thread({ com.capiqlo.gallery.data.edit.SafeOverwrite.recover(this) }, "SafeOverwrite").start()
        val prefs = CapiqloPrefs(this)
        if (restoredFavorites.isNotEmpty()) prefs.pendingFavorites = restoredFavorites
        // Old AI indexing jobs are no longer used: clear any that remain queued.
        WorkManager.getInstance(this).cancelAllWork()
        // Automatic backups stay queued as Settings has them (none until a backup is set up).
        com.capiqlo.gallery.data.backup.BackupSchedule.apply(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            // A hard cap at 15% of the phone's memory: on a 2 GB device Coil's default cache
            // could otherwise hold far more bitmaps than the app's heap allows.
            .memoryCache { MemoryCache.Builder().maxSizePercent(context as Context, 0.15).build() }
            // Platform ImageDecoder handles AVIF/HEIF, which BitmapFactory can't on every device.
            .imageDecoderEnabled(true)
            .components {
                add(MediaThumbnailFetcher.Factory())
                // Encrypted Hidden items: decrypted in memory, only while the vault is open.
                add(VaultFetcher.Factory())
                add(VaultFetcher.UriFactory())
                add(GridThumbnailFetcher.Factory(context))
                add(VideoFrameDecoder.Factory())
                // AVIF through bundled libavif + dav1d, not the phone's codec: on some phones
                // (the owner's Motorola) the platform AV1 decoder can't get output buffers and
                // every AVIF comes out blank. HEIC stays on the platform decoder, which works.
                add(AvifOnly(AnimatedAvifDecoder.Factory()))
                add(AvifOnly(HeifDecoder.Factory()))
                // JPEG XL: Android has no decoder for it. Picks its files by their first bytes, so
                // it works whatever type the phone gave them. Animated ones show their first frame.
                add(JxlDecoder.Factory())
                add(SvgDecoder.Factory())
                // Animated GIF, WebP, AVIF and HEIF play in the viewer. Grid cells stay still:
                // they come from GridThumbnail's cached stills, not through this decoder.
                add(AnimatedImageDecoder.Factory())
            }
            .build()
}

/** Hands only AVIF files to [inner]; everything else goes to the next decoder. */
private class AvifOnly(private val inner: Decoder.Factory) : Decoder.Factory {
    override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? =
        if (result.mimeType == "image/avif") inner.create(result, options, imageLoader) else null
}
