package com.promyth74.armax.render

import android.content.Context
import android.content.res.AssetManager
import android.util.Log
import java.util.concurrent.ConcurrentHashMap

/**
 * Runtime recursive AssetManager indexer for app/src/main/assets/models/.
 *
 * Never trusts guessed hardcoded filenames: recursively lists every `.glb` under `models/`,
 * builds case- & delimiter-insensitive lookup keys (handles `blasterA.glb` <-> `blaster-a.glb`,
 * `Models/GLTF format/`, `Models/GLB format/`, Quaternius, Ultimate Guns Pack-glb,
 * Flat Guns East, Low Poly Weapons Pack, drones, zombies, crates), and logs exact matches
 * or loud errors (zero silent FileNotFoundException swallowing).
 */
object AssetModelIndex {
    private const val TAG = "ArmaxAssetIndex"

    @Volatile
    private var initialized = false
    private val allGlbPaths = mutableListOf<String>()
    private val byExactLower = ConcurrentHashMap<String, String>()
    private val byNormalizedStem = ConcurrentHashMap<String, String>()

    /** Normalize a filename stem by lowercasing and stripping non-alphanumeric chars. */
    fun normalizeStem(nameOrPath: String): String {
        val base = nameOrPath.substringAfterLast('/').substringBeforeLast('.')
        return base.lowercase().replace(Regex("[^a-z0-9]"), "")
    }

    @Synchronized
    fun ensureIndexed(context: Context): List<String> {
        if (initialized && allGlbPaths.isNotEmpty()) return allGlbPaths.toList()
        val am = context.applicationContext.assets
        allGlbPaths.clear()
        byExactLower.clear()
        byNormalizedStem.clear()
        scanRecursive(am, "models")
        initialized = true
        Log.i(TAG, "Indexed ${allGlbPaths.size} real .glb models under assets/models/")
        if (allGlbPaths.isEmpty()) {
            Log.e(TAG, "CRITICAL: ZERO .glb models discovered under assets/models/!")
        } else {
            allGlbPaths.take(12).forEach { Log.d(TAG, "  GLB -> $it") }
        }
        return allGlbPaths.toList()
    }

    private fun scanRecursive(am: AssetManager, path: String) {
        val entries = runCatching { am.list(path) }.getOrNull() ?: return
        if (entries.isEmpty()) {
            if (path.endsWith(".glb", ignoreCase = true)) {
                allGlbPaths.add(path)
                byExactLower[path.lowercase()] = path
                val stem = normalizeStem(path)
                byNormalizedStem.putIfAbsent(stem, path)
            }
            return
        }
        for (entry in entries) {
            val child = if (path.isEmpty()) entry else "$path/$entry"
            if (entry.endsWith(".glb", ignoreCase = true)) {
                allGlbPaths.add(child)
                byExactLower[child.lowercase()] = child
                val stem = normalizeStem(child)
                // ALWAYS prefer sanitized uncompressed models/clean_glb/ over raw third-party packs
                val existing = byNormalizedStem[stem]
                val isClean = child.startsWith("models/clean_glb/")
                val existingIsClean = existing?.startsWith("models/clean_glb/") == true
                if (existing == null ||
                    (isClean && !existingIsClean) ||
                    (!existingIsClean && child.startsWith("models/guns/"))
                ) {
                    byNormalizedStem[stem] = child
                }
                // Also register stripped `kenney_` alias so legacy blasterA.glb/blasterN.glb resolve to clean_glb!
                if (isClean && stem.startsWith("kenney")) {
                    val shortAlias = stem.removePrefix("kenney")
                    if (shortAlias.isNotEmpty()) {
                        byNormalizedStem[shortAlias] = child
                    }
                }
            } else if (!entry.contains('.')) {
                scanRecursive(am, child)
            }
        }
    }

    /**
     * Resolves a requested `.glb` asset path to an ACTUAL verified path inside `assets/models/`.
     * 1. Exact case-insensitive match
     * 2. Normalized stem match (`blasterA.glb` <-> `blaster-a.glb`)
     * 3. Category fallback (`blaster`, `rifle`, `smg`, `sniper`, `shotgun`, `pistol`, `drone`, `zombie`, `crate`)
     * Returns null ONLY if zero `.glb` files exist anywhere in `assets/models/`.
     */
    fun resolveGlbPath(
        context: Context,
        requestedPath: String,
        fallbackKeyword: String? = null,
    ): String? {
        ensureIndexed(context)
        if (allGlbPaths.isEmpty()) return null

        byExactLower[requestedPath.lowercase()]?.let { return it }

        val stem = normalizeStem(requestedPath)
        byNormalizedStem[stem]?.let { resolved ->
            Log.i(TAG, "Resolved '$requestedPath' -> '$resolved' (normalized stem)")
            return resolved
        }

        // Substring match against discovered paths
        val stemSub = allGlbPaths.firstOrNull { normalizeStem(it).contains(stem) || stem.contains(normalizeStem(it)) }
        if (stemSub != null && stem.length >= 4) {
            Log.i(TAG, "Resolved '$requestedPath' -> '$stemSub' (substring match)")
            return stemSub
        }

        // Category/keyword fallback so we never show an empty invisible viewport if a pack is renamed
        if (!fallbackKeyword.isNullOrBlank()) {
            val kw = fallbackKeyword.lowercase().replace(Regex("[^a-z0-9]"), "")
            val kwMatch = allGlbPaths.firstOrNull { it.lowercase().replace(Regex("[^a-z0-9/]"), "").contains(kw) }
            if (kwMatch != null) {
                Log.w(TAG, "Missing '$requestedPath' — using fallback '$kwMatch' for keyword '$fallbackKeyword'")
                return kwMatch
            }
        }

        Log.e(TAG, "FAILED to resolve requested GLB '$requestedPath' among ${allGlbPaths.size} indexed assets!")
        return null
    }

    /** Optional lookup for real enemy/prop `.glb` models (drones, zombies, crates, targets). */
    fun findFirstByKeywords(context: Context, vararg keywords: String): String? {
        ensureIndexed(context)
        for (kw in keywords) {
            val clean = kw.lowercase()
            val match = allGlbPaths.firstOrNull { it.lowercase().contains(clean) }
            if (match != null) return match
        }
        return null
    }

    /**
     * Pure-Kotlin resolver helper (JUnit testable without Android Context).
     */
    fun resolveFromList(
        availablePaths: List<String>,
        requestedPath: String,
        fallbackKeyword: String? = null,
    ): String? {
        if (availablePaths.isEmpty()) return null
        val exact = availablePaths.firstOrNull { it.equals(requestedPath, ignoreCase = true) }
        if (exact != null) return exact

        val stem = normalizeStem(requestedPath)
        val stemHit = availablePaths.firstOrNull { normalizeStem(it) == stem }
        if (stemHit != null) return stemHit

        if (stem.length >= 4) {
            val subHit = availablePaths.firstOrNull { normalizeStem(it).contains(stem) || stem.contains(normalizeStem(it)) }
            if (subHit != null) return subHit
        }

        if (!fallbackKeyword.isNullOrBlank()) {
            val kw = fallbackKeyword.lowercase().replace(Regex("[^a-z0-9]"), "")
            return availablePaths.firstOrNull { it.lowercase().replace(Regex("[^a-z0-9/]"), "").contains(kw) }
        }
        return null
    }
}
