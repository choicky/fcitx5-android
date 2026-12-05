/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.data.pinyin

import androidx.annotation.VisibleForTesting
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.fcitx.fcitx5.android.utils.appContext
import timber.log.Timber
import java.nio.charset.CharacterCodingException
import java.security.MessageDigest
import java.util.Locale

internal enum class DictionaryCategory(val key: String) {
    General("general"),
    ProperNoun("proper_noun");

    companion object {
        fun fromKey(key: String): DictionaryCategory? =
            entries.firstOrNull { it.key == key }
    }
}

internal data class DictionaryCategoryCopy(
    val recommendationZh: String,
    val recommendationEn: String,
    val shortRecommendationZh: String,
) {
    fun localizedRecommendation(locale: Locale): String =
        if (locale.language == "zh") recommendationZh else recommendationEn
}

internal data class DictionaryDisclosure(
    val attribution: String,
    val modificationStatement: String,
    val limitations: String,
)

/** Metadata for a shared release artifact from the verified v4 index. */
internal data class PinyinDictionaryCatalogEntry(
    val id: String,
    val displayName: String,
    val displayNameZh: String = displayName,
    val canonicalName: String = displayName,
    val category: DictionaryCategory = DictionaryCategory.General,
    val version: String,
    val url: String,
    val size: Long,
    val sha256: String,
    val license: String,
    val licenseUrl: String,
    val sourceRepository: String,
    val sourceRevision: String,
    val sourceInputSha256: String,
    val noticeSha256: String,
    val englishDisclosure: DictionaryDisclosure,
    val chineseDisclosure: DictionaryDisclosure,
    /** Number of rows in the compiled dictionary dump. */
    val entryCount: Long,
) {
    val fileName: String get() = "$id.dict"

    fun localizedDisplayName(locale: Locale = Locale.getDefault()): String =
        if (locale.language.equals("zh", ignoreCase = true)) displayNameZh else displayName

    fun localizedDisclosure(locale: Locale): DictionaryDisclosure =
        if (locale.language == "zh") chineseDisclosure else englishDisclosure
}

internal data class LoadedDictionaryCatalog(
    val minAndroidVersion: String,
    val categories: Map<DictionaryCategory, DictionaryCategoryCopy>,
    val entries: List<PinyinDictionaryCatalogEntry>,
)

internal sealed interface DictionaryCatalogReadResult {
    data class StructureError(val reason: String) : DictionaryCatalogReadResult
    data class SemanticError(val reason: String) : DictionaryCatalogReadResult
    data class Valid(val catalog: LoadedDictionaryCatalog) : DictionaryCatalogReadResult
}

internal object PinyinDictionaryCatalog {
    const val RELEASE_REPOSITORY = "choicky/fusion-dictionaries"
    const val RELEASE_TAG = "dictionary-v2.0.0"
    const val INDEX_ASSET_PATH = "dictionaries/index.json"
    const val INDEX_SHA256 =
        "cdd8fdb7d944f557c33fdc0c5e2d54ee552d5c027a620692da24bccb895e4847"
    const val EXPECTED_SCHEMA = "fcitx5-moqi-dictionary-index-v4"

    private const val RELEASE_BASE =
        "https://github.com/$RELEASE_REPOSITORY/releases/download/$RELEASE_TAG"

    private val gitDescribeSuffix = Regex("-[0-9]+-g[0-9a-fA-F]+(?:-dirty)?\\z")
    private val fusionVersion = Regex("([0-9]+\\.[0-9]+\\.[0-9]+)-fusion\\.([0-9]+)")
    private val emptyCatalog = LoadedDictionaryCatalog("", emptyMap(), emptyList())

    @VisibleForTesting
    internal var indexBytesProvider: (() -> ByteArray?)? = null
        set(value) {
            field = value
            cachedLoaded = null
        }

    @Volatile
    private var cachedLoaded: LoadedDictionaryCatalog? = null

    private val loaded: LoadedDictionaryCatalog
        get() = cachedLoaded ?: synchronized(this) {
            cachedLoaded ?: loadBundled().also { cachedLoaded = it }
        }

    val minBaseVersion: String
        get() = loaded.minAndroidVersion

    val categories: Map<DictionaryCategory, DictionaryCategoryCopy>
        get() = loaded.categories

    val entries: List<PinyinDictionaryCatalogEntry>
        get() = loaded.entries

    /** Normalize VERSION_NAME and compare numeric components at download entry. */
    fun baseCompatible(versionName: String, minimumVersion: String = minBaseVersion): Boolean {
        val version = versionName.removePrefix("v").replace(gitDescribeSuffix, "")
        val fusion = fusionVersion.matchEntire(version)
        val clientVersion = fusion?.destructured?.let { (base, build) -> "$base.$build" } ?: version
        val current = AndroidDictionaryVersion.parse(clientVersion) ?: return false
        val minimum = AndroidDictionaryVersion.parse(minimumVersion) ?: return false
        for (i in 0..3) {
            val a = current.getOrElse(i) { 0 }
            val b = minimum.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return true
    }

    fun find(id: String): PinyinDictionaryCatalogEntry? =
        entries.firstOrNull { it.id == id }

    private fun loadBundled(): LoadedDictionaryCatalog {
        val bytes = readBundledIndexBytes() ?: return emptyCatalog
        return when (val result = parseIndex(bytes, expectedSha256 = INDEX_SHA256)) {
            is DictionaryCatalogReadResult.Valid -> result.catalog
            is DictionaryCatalogReadResult.StructureError -> {
                Timber.w("Dictionary index structure: ${result.reason}")
                emptyCatalog
            }
            is DictionaryCatalogReadResult.SemanticError -> {
                Timber.w("Dictionary index semantics: ${result.reason}")
                emptyCatalog
            }
        }
    }

    internal fun parseIndex(
        bytes: ByteArray,
        expectedSha256: String? = null,
    ): DictionaryCatalogReadResult {
        if (expectedSha256 != null) {
            val actualSha = sha256Hex(bytes)
            if (actualSha != expectedSha256) {
                return DictionaryCatalogReadResult.StructureError(
                    "SHA-256 mismatch: expected $expectedSha256, got $actualSha"
                )
            }
        }
        val root = try {
            Json.parseToJsonElement(bytes.decodeToString(throwOnInvalidSequence = true))
        } catch (e: CharacterCodingException) {
            return DictionaryCatalogReadResult.StructureError("Invalid UTF-8: ${e.message}")
        } catch (e: SerializationException) {
            return DictionaryCatalogReadResult.StructureError("Invalid JSON: ${e.message}")
        }
        return readDictionaryIndex(root, EXPECTED_SCHEMA, RELEASE_BASE)
    }

    internal fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun readBundledIndexBytes(): ByteArray? {
        val provider = indexBytesProvider
        if (provider != null) {
            return runCatching { provider() }.getOrElse {
                Timber.w("Failed to read dictionary index bytes: ${it.message}")
                null
            }
        }
        return runCatching {
            appContext.assets.open(INDEX_ASSET_PATH).use { it.readBytes() }
        }.getOrElse {
            Timber.w("Embedded dictionary index asset '$INDEX_ASSET_PATH' not readable: ${it.message}")
            null
        }
    }
}
