package com.example.phonesmooth

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.util.concurrent.Executors

/** Small thumbnail loader with a memory cache. No internet, no extra libraries. */
object Thumbs {
    private const val SIZE = 160

    private val IMG = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val VID = setOf("mp4", "mkv", "3gp", "webm", "avi", "mov", "m4v")
    private val AUD = setOf("mp3", "m4a", "wav", "aac", "ogg", "opus", "amr", "flac")
    private val DOC = setOf("doc", "docx", "txt", "xls", "xlsx", "ppt", "pptx", "csv")
    private val ZIP = setOf("zip", "rar", "7z", "tar", "gz")

    private val cache = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024) / 8).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val pool = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())

    private fun typeEmoji(f: File): String {
        val ext = f.extension.lowercase()
        return when {
            ext in IMG -> "🖼️"
            ext in VID -> "🎬"
            ext in AUD -> "🎵"
            ext == "pdf" -> "📕"
            ext in DOC -> "📝"
            ext == "apk" -> "📦"
            ext in ZIP -> "🗜️"
            else -> "📄"
        }
    }

    private fun hasPreview(f: File): Boolean {
        val ext = f.extension.lowercase()
        return ext in IMG || ext in VID || ext == "apk"
    }

    /** Shows the type icon at once, then swaps in the real thumbnail when it is ready. */
    fun load(ctx: Context, f: File, image: ImageView, fallback: TextView) {
        val key = f.absolutePath + "|" + f.lastModified()
        image.tag = key

        val cached = cache.get(key)
        if (cached != null) {
            show(image, fallback, cached)
            return
        }

        image.setImageDrawable(null)
        image.visibility = View.GONE
        fallback.text = typeEmoji(f)
        fallback.visibility = View.VISIBLE
        if (!hasPreview(f)) return

        val app = ctx.applicationContext
        pool.execute {
            val bmp = try {
                create(app, f)
            } catch (e: Throwable) {
                null
            }
            if (bmp != null) {
                cache.put(key, bmp)
                main.post {
                    if (image.tag == key) show(image, fallback, bmp)
                }
            }
        }
    }

    private fun show(image: ImageView, fallback: TextView, bmp: Bitmap) {
        image.setImageBitmap(bmp)
        image.visibility = View.VISIBLE
        fallback.visibility = View.GONE
    }

    private fun create(ctx: Context, f: File): Bitmap? {
        val ext = f.extension.lowercase()
        return when {
            ext in IMG -> decodeSampled(f)
            ext in VID -> videoThumb(f)
            ext == "apk" -> apkIcon(ctx, f)
            else -> null
        }
    }

    private fun decodeSampled(f: File): Bitmap? {
        val bounds = BitmapFactory.Options()
        bounds.inJustDecodeBounds = true
        BitmapFactory.decodeFile(f.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= SIZE && bounds.outHeight / (sample * 2) >= SIZE) {
            sample *= 2
        }
        val opts = BitmapFactory.Options()
        opts.inSampleSize = sample
        return BitmapFactory.decodeFile(f.absolutePath, opts)
    }

    @Suppress("DEPRECATION")
    private fun videoThumb(f: File): Bitmap? {
        return if (Build.VERSION.SDK_INT >= 29) {
            ThumbnailUtils.createVideoThumbnail(f, Size(SIZE, SIZE), null)
        } else {
            ThumbnailUtils.createVideoThumbnail(
                f.absolutePath, MediaStore.Video.Thumbnails.MINI_KIND
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun apkIcon(ctx: Context, f: File): Bitmap? {
        val pm = ctx.packageManager
        val info = pm.getPackageArchiveInfo(f.absolutePath, 0) ?: return null
        val ai = info.applicationInfo ?: return null
        ai.sourceDir = f.absolutePath
        ai.publicSourceDir = f.absolutePath
        return ai.loadIcon(pm).toBitmap(96, 96)
    }
}
