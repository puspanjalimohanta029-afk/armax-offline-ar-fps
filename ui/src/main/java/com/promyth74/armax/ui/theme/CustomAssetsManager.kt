package com.promyth74.armax.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.promyth74.armax.core.ArmaxBrand
import java.io.File

/**
 * Manages offline user-imported UI assets stored safely under filesDir/custom_ui/
 * (loading screen background image, custom loading music, custom .ttf/.otf font).
 * Also caches bundled Kenney Blaster PNG silhouettes for zero-jank landscape UI rendering.
 */
object CustomAssetsManager {

    private val assetBitmapCache = LinkedHashMap<String, Bitmap>(24, 0.75f, true)

    fun customUiDir(context: Context): File = File(context.filesDir, ArmaxBrand.CUSTOM_UI_DIR).apply {
        if (!exists()) mkdirs()
    }

    fun copyUriToCustomUi(context: Context, uri: Uri, targetBaseName: String): Pair<String, String>? =
        copyUriToSubfolder(context, uri, ArmaxBrand.CUSTOM_UI_DIR, targetBaseName)

    fun copyUriToSubfolder(
        context: Context,
        uri: Uri,
        subfolder: String,
        targetBaseName: String,
    ): Pair<String, String>? {
        return runCatching {
            val displayName = resolveDisplayName(context, uri) ?: targetBaseName
            val ext = displayName.substringAfterLast('.', missingDelimiterValue = "")
                .lowercase()
                .takeIf { it.isNotEmpty() && it.length <= 5 }
                ?: "bin"
            val dir = File(context.filesDir, subfolder).apply { if (!exists()) mkdirs() }
            dir.listFiles()?.forEach { f ->
                if (f.name.startsWith("${targetBaseName}.")) f.delete()
            }
            val dest = File(dir, "${targetBaseName}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            dest.absolutePath to displayName
        }.getOrNull()
    }

    fun clearCustomSlot(context: Context, targetBaseName: String) {
        clearSubfolderSlot(context, ArmaxBrand.CUSTOM_UI_DIR, targetBaseName)
    }

    fun clearSubfolderSlot(context: Context, subfolder: String, targetBaseName: String) {
        val dir = File(context.filesDir, subfolder)
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { f ->
            if (f.name.startsWith("${targetBaseName}.")) f.delete()
        }
    }

    fun loadLocalBitmap(path: String?, maxDimPx: Int = 1280): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.isFile) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxDimPx || bounds.outHeight / sample > maxDimPx) {
                sample *= 2
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    fun loadAssetBitmap(context: Context, assetPath: String?): Bitmap? {
        if (assetPath.isNullOrBlank()) return null
        synchronized(assetBitmapCache) {
            assetBitmapCache[assetPath]?.let { return it }
        }
        val decoded = runCatching {
            context.assets.open(assetPath).use { stream -> BitmapFactory.decodeStream(stream) }
        }.getOrNull() ?: return null
        synchronized(assetBitmapCache) {
            assetBitmapCache[assetPath] = decoded
            if (assetBitmapCache.size > 32) {
                val oldestKey = assetBitmapCache.keys.firstOrNull()
                if (oldestKey != null) assetBitmapCache.remove(oldestKey)
            }
        }
        return decoded
    }

    fun listBundledFonts(context: Context): List<String> = runCatching {
        context.assets.list("fonts")
            ?.filter { it.endsWith(".ttf", true) || it.endsWith(".otf", true) }
            ?.sorted()
            ?: emptyList()
    }.getOrDefault(emptyList())

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
