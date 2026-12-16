package com.example.phonesmooth

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import java.io.File
import java.security.MessageDigest

object Scanner {
    private const val DAY = 24L * 60 * 60 * 1000
    private val SKIP_DIRS = listOf("/Android/data", "/Android/obb")

    const val LARGE_MIN_BYTES = 50L * 1024 * 1024
    private const val DUP_MIN_BYTES = 100L * 1024
    private const val DUP_MAX_BYTES = 300L * 1024 * 1024

    fun root(): File = Environment.getExternalStorageDirectory()

    private fun walk(
        dir: File,
        skipHidden: Boolean,
        cancelled: () -> Boolean,
        onFile: (File) -> Unit
    ) {
        val children = dir.listFiles() ?: return
        for (f in children) {
            if (cancelled()) return
            if (skipHidden && f.name.startsWith(".")) continue
            if (f.isDirectory) {
                val p = f.absolutePath
                if (SKIP_DIRS.any { p.endsWith(it) }) continue
                val isLink = try {
                    java.nio.file.Files.isSymbolicLink(f.toPath())
                } catch (e: Exception) {
                    true
                }
                if (isLink) continue
                walk(f, skipHidden, cancelled, onFile)
            } else {
                onFile(f)
            }
        }
    }

    fun findLarge(cancelled: () -> Boolean): List<File> {
        val out = ArrayList<File>()
        walk(root(), false, cancelled) { f ->
            if (f.length() >= LARGE_MIN_BYTES) out.add(f)
        }
        return out.sortedByDescending { it.length() }.take(200)
    }

    /** Each inner list = identical files, oldest first. */
    fun findDuplicates(cancelled: () -> Boolean): List<List<File>> {
        val bySize = HashMap<Long, MutableList<File>>()
        walk(root(), true, cancelled) { f ->
            val len = f.length()
            if (len in DUP_MIN_BYTES..DUP_MAX_BYTES) {
                bySize.getOrPut(len) { mutableListOf() }.add(f)
            }
        }
        val result = ArrayList<List<File>>()
        for (group in bySize.values) {
            if (cancelled()) break
            if (group.size < 2) continue
            val byHash = HashMap<String, MutableList<File>>()
            for (f in group) {
                val h = md5(f) ?: continue
                byHash.getOrPut(h) { mutableListOf() }.add(f)
            }
            for (same in byHash.values) {
                if (same.size > 1) result.add(same.sortedBy { it.lastModified() })
            }
        }
        return result
            .sortedByDescending { it[0].length() * (it.size - 1) }
            .take(100)
    }

    fun findWhatsAppJunk(cancelled: () -> Boolean): List<File> {
        val roots = listOf(
            "WhatsApp/Media",
            "Android/media/com.whatsapp/WhatsApp/Media",
            "WhatsApp Business/Media",
            "Android/media/com.whatsapp.w4b/WhatsApp Business/Media"
        )
        val cutoff = System.currentTimeMillis() - 30 * DAY
        val out = ArrayList<File>()
        for (r in roots) {
            val d = File(root(), r)
            if (!d.isDirectory) continue
            walk(d, false, cancelled) { f ->
                if (f.name != ".nomedia" &&
                    f.lastModified() < cutoff &&
                    !f.absolutePath.contains("/Sent")
                ) out.add(f)
            }
        }
        return out.sortedByDescending { it.length() }.take(500)
    }

    /** Deletes files and returns how many bytes were freed. */
    fun deleteFiles(ctx: Context, files: List<File>): Long {
        var freed = 0L
        val paths = ArrayList<String>()
        for (f in files) {
            val len = f.length()
            if (f.delete()) {
                freed += len
                paths.add(f.absolutePath)
            }
        }
        if (paths.isNotEmpty()) {
            MediaScannerConnection.scanFile(ctx, paths.toTypedArray(), null, null)
        }
        return freed
    }

    private fun md5(f: File): String? {
        return try {
            val md = MessageDigest.getInstance("MD5")
            val buf = ByteArray(65536)
            f.inputStream().use { s ->
                var n = s.read(buf)
                while (n > 0) {
                    md.update(buf, 0, n)
                    n = s.read(buf)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            null
        }
    }
}
