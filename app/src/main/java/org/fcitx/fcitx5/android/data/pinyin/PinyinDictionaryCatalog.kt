/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.data.pinyin

import androidx.annotation.VisibleForTesting
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.fcitx.fcitx5.android.utils.appContext
import timber.log.Timber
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

/**
 * Provenance and integrity metadata for a shared dictionary release artifact,
 * loaded from the embedded verified `index.json` (schema v3).
 */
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
    val sourceInputSha256: String? = null,
    val noticeSha256: String? = null,
    val limitations: String,
    val attribution: String,
    val modificationStatement: String,
    /** Number of rows in the compiled dictionary dump, when supplied by the release index. */
    val entryCount: Long? = null,
) {
    val fileName: String get() = "$id.dict"

    fun localizedDisplayName(locale: Locale = Locale.getDefault()): String =
        if (locale.language.equals("zh", ignoreCase = true)) displayNameZh else displayName
}

internal data class LoadedDictionaryCatalog(
    val minAndroidVersion: String,
    val entries: List<PinyinDictionaryCatalogEntry>,
)

@Serializable
private data class DictionaryIndexV3Dto(
    val schema: String? = null,
    @SerialName("min_client_versions")
    val minClientVersions: Map<String, String>? = null,
    val dictionaries: List<DictionaryIndexEntryDto>? = null,
)

@Serializable
private data class DictionaryIndexEntryDto(
    val id: String? = null,
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("canonical_name")
    val canonicalName: String? = null,
    @SerialName("display_name_zh")
    val displayNameZh: String? = null,
    val category: String? = null,
    val artifact: String? = null,
    val version: String? = null,
    @SerialName("source_repository")
    val sourceRepository: String? = null,
    @SerialName("source_revision")
    val sourceRevision: String? = null,
    @SerialName("source_input_sha256")
    val sourceInputSha256: String? = null,
    val sha256: String? = null,
    val size: Long? = null,
    @SerialName("entry_count")
    val entryCount: Long? = null,
    val license: String? = null,
    @SerialName("license_url")
    val licenseUrl: String? = null,
    @SerialName("license_file")
    val licenseFile: String? = null,
    @SerialName("license_sha256")
    val licenseSha256: String? = null,
    @SerialName("notice_file")
    val noticeFile: String? = null,
    @SerialName("notice_sha256")
    val noticeSha256: String? = null,
    val limitations: String? = null,
    val attribution: String? = null,
    @SerialName("modification_statement")
    val modificationStatement: String? = null,
    @SerialName("technical_approved")
    val technicalApproved: Boolean? = null,
    @SerialName("distribution_approved")
    val distributionApproved: Boolean? = null,
)

internal object PinyinDictionaryCatalog {
    /** Single Kotlin home for the shared dictionary release location and expected index SHA-256. */
    const val RELEASE_REPOSITORY = "choicky/fusion-dictionaries"
    const val RELEASE_TAG = "dictionary-v1.2.0"
    const val INDEX_ASSET_PATH = "dictionaries/index.json"
    const val INDEX_SHA256 =
        "83c5b65c1bbfa0d2d5050f8ecb27a091718ac1be3994aa81f1acbbf843ae62af"
    const val EXPECTED_SCHEMA = "fcitx5-moqi-dictionary-index-v3"

    private const val RELEASE_BASE =
        "https://github.com/$RELEASE_REPOSITORY/releases/download/$RELEASE_TAG"

    private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")
    private val json = Json { ignoreUnknownKeys = true }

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

    val entries: List<PinyinDictionaryCatalogEntry>
        get() = loaded.entries

    /** Dot-separated numeric comparison of the leading version components. */
    fun baseCompatible(
        versionName: String,
        minimumVersion: String = minBaseVersion,
    ): Boolean {
        if (minimumVersion.isBlank()) return false
        fun numbers(v: String) = v.split('.', '-').mapNotNull {
            it.toIntOrNull()
        }
        val current = numbers(versionName)
        val minimum = numbers(minimumVersion)
        for (i in 0 until maxOf(current.size, minimum.size)) {
            val a = current.getOrElse(i) { 0 }
            val b = minimum.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return true
    }

    fun find(id: String): PinyinDictionaryCatalogEntry? =
        entries.firstOrNull { it.id == id }

    fun loadBundled(logger: (String) -> Unit = { Timber.w(it) }): LoadedDictionaryCatalog {
        val bytes = readBundledIndexBytes(logger) ?: return LoadedDictionaryCatalog("", emptyList())
        return parseIndex(bytes, expectedSha256 = INDEX_SHA256, logger = logger)
    }

    internal fun parseIndex(
        bytes: ByteArray,
        expectedSha256: String? = null,
        logger: (String) -> Unit = { Timber.w(it) },
    ): LoadedDictionaryCatalog {
        if (expectedSha256 != null) {
            val actualSha = sha256Hex(bytes)
            if (actualSha != expectedSha256) {
                logger("Dictionary index SHA-256 mismatch: expected $expectedSha256, got $actualSha")
                return LoadedDictionaryCatalog("", emptyList())
            }
        }
        val dto = try {
            json.decodeFromString<DictionaryIndexV3Dto>(bytes.toString(Charsets.UTF_8))
        } catch (e: Exception) {
            logger("Failed to parse dictionary index JSON: ${e.message}")
            return LoadedDictionaryCatalog("", emptyList())
        }
        if (dto.schema != EXPECTED_SCHEMA) {
            logger("Unsupported dictionary index schema: ${dto.schema}")
            return LoadedDictionaryCatalog("", emptyList())
        }
        val minAndroid = dto.minClientVersions?.get("android")?.trim().orEmpty()
        if (minAndroid.isEmpty()) {
            logger("Dictionary index missing min_client_versions.android")
            return LoadedDictionaryCatalog("", emptyList())
        }
        val rawEntries = dto.dictionaries
        if (rawEntries == null) {
            logger("Dictionary index missing dictionaries array")
            return LoadedDictionaryCatalog("", emptyList())
        }
        val seenIds = mutableSetOf<String>()
        val result = mutableListOf<PinyinDictionaryCatalogEntry>()
        for (raw in rawEntries) {
            val id = raw.id?.trim().orEmpty()
            val displayName = raw.displayName?.trim().orEmpty()
            val displayNameZh = raw.displayNameZh?.trim().orEmpty()
            val canonicalName = raw.canonicalName?.trim().orEmpty()
            val categoryKey = raw.category?.trim().orEmpty()
            val artifact = raw.artifact?.trim().orEmpty()
            val version = raw.version?.trim().orEmpty()
            val sourceRepository = raw.sourceRepository?.trim().orEmpty()
            val sourceRevision = raw.sourceRevision?.trim().orEmpty()
            val sourceInputSha256 = raw.sourceInputSha256?.trim().orEmpty()
            val sha256 = raw.sha256?.trim().orEmpty()
            val size = raw.size
            val license = raw.license?.trim().orEmpty()
            val licenseUrl = raw.licenseUrl?.trim().orEmpty()
            val licenseSha256 = raw.licenseSha256?.trim().orEmpty()
            val noticeSha256 = raw.noticeSha256?.trim().orEmpty()
            val limitations = raw.limitations?.trim().orEmpty()
            val attribution = raw.attribution?.trim().orEmpty()
            val modificationStatement = raw.modificationStatement?.trim().orEmpty()

            if (id.isEmpty() || displayName.isEmpty() || displayNameZh.isEmpty() ||
                canonicalName.isEmpty() || categoryKey.isEmpty() || artifact.isEmpty() ||
                version.isEmpty() || sourceRepository.isEmpty() || sourceRevision.isEmpty() ||
                sourceInputSha256.isEmpty() || sha256.isEmpty() || license.isEmpty() ||
                licenseUrl.isEmpty() || licenseSha256.isEmpty() || noticeSha256.isEmpty() ||
                limitations.isEmpty() || attribution.isEmpty() || modificationStatement.isEmpty()
            ) {
                logger("Dictionary index entry '$id' missing required field")
                return LoadedDictionaryCatalog("", emptyList())
            }
            if (!seenIds.add(id)) {
                logger("Dictionary index contains duplicate id '$id'")
                return LoadedDictionaryCatalog("", emptyList())
            }
            if (artifact != "$id.dict") {
                logger("Dictionary index entry '$id' has invalid artifact '$artifact'")
                return LoadedDictionaryCatalog("", emptyList())
            }
            if (size == null || size <= 0L) {
                logger("Dictionary index entry '$id' has non-positive size: $size")
                return LoadedDictionaryCatalog("", emptyList())
            }
            if (raw.entryCount != null && raw.entryCount <= 0L) {
                logger("Dictionary index entry '$id' has non-positive entry_count: ${raw.entryCount}")
                return LoadedDictionaryCatalog("", emptyList())
            }
            if (!SHA256_REGEX.matches(sha256) ||
                !SHA256_REGEX.matches(sourceInputSha256) ||
                !SHA256_REGEX.matches(licenseSha256) ||
                !SHA256_REGEX.matches(noticeSha256)
            ) {
                logger("Dictionary index entry '$id' has invalid 64-hex SHA-256")
                return LoadedDictionaryCatalog("", emptyList())
            }
            val category = DictionaryCategory.fromKey(categoryKey)
            if (category == null) {
                logger("Skipping dictionary '$id': unknown category '$categoryKey'")
                continue
            }
            if (raw.technicalApproved != true || raw.distributionApproved != true) {
                logger(
                    "Skipping dictionary '$id': approval flags technical=${raw.technicalApproved}, distribution=${raw.distributionApproved}"
                )
                continue
            }
            result += PinyinDictionaryCatalogEntry(
                id = id,
                displayName = displayName,
                displayNameZh = displayNameZh,
                canonicalName = canonicalName,
                category = category,
                version = version,
                url = "$RELEASE_BASE/$artifact",
                size = size,
                sha256 = sha256,
                license = license,
                licenseUrl = licenseUrl,
                sourceRepository = sourceRepository,
                sourceRevision = sourceRevision,
                sourceInputSha256 = sourceInputSha256,
                noticeSha256 = noticeSha256,
                limitations = limitations,
                attribution = attribution,
                modificationStatement = modificationStatement,
                entryCount = raw.entryCount,
            )
        }
        return LoadedDictionaryCatalog(minAndroid, result)
    }

    internal fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun readBundledIndexBytes(logger: (String) -> Unit): ByteArray? {
        val provider = indexBytesProvider
        if (provider != null) {
            return runCatching { provider() }.getOrElse {
                logger("Failed to read dictionary index bytes: ${it.message}")
                null
            }
        }
        return runCatching {
            appContext.assets.open(INDEX_ASSET_PATH).use { it.readBytes() }
        }.getOrElse {
            logger("Embedded dictionary index asset '$INDEX_ASSET_PATH' not readable: ${it.message}")
            null
        }
    }
}
