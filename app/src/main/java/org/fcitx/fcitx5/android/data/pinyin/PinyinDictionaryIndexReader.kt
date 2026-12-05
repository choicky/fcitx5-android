/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.data.pinyin

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.net.URI
import java.net.URISyntaxException

private val sha256 = Regex("[0-9a-f]{64}")
private val revision = Regex("[0-9a-f]{40}")
private val id = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
private val windowsVersion = Regex("[0-9]+(?:\\.[0-9]+){2}")
private val jsonNumber = Regex("-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?")
private val maxInt64 = BigDecimal.valueOf(Long.MAX_VALUE)
private const val WHITE_SPACE = "\\u0009-\\u000d\\u0020\\u0085\\u00a0\\u1680\\u2000-\\u200a\\u2028\\u2029\\u202f\\u205f\\u3000"
// The tagged schema validator's \s also includes the four information separators.
private const val SCHEMA_SPACE = "$WHITE_SPACE\\u001c-\\u001f"
private val whiteSpace = Regex("[$WHITE_SPACE]")
private val nonblank = Regex("[^$SCHEMA_SPACE]")
private val https = Regex("https://[^/?#$SCHEMA_SPACE]+(?:[/?#][^$SCHEMA_SPACE]*)?")
private val copyCharacters = Regex("[^\\u0000-\\u001f\\u007f-\\u009f\\u2028\\u2029]*")
private val recommendationLimits = mapOf(
    "recommendation_zh" to 300,
    "recommendation_en" to 500,
    "short_recommendation_zh" to 80,
)
private val disclosureLimits = mapOf(
    "attribution_zh" to 400,
    "modification_statement_zh" to 300,
    "limitations_zh" to 300,
)

internal object AndroidDictionaryVersion {
    val format = Regex("[0-9]+(?:\\.[0-9]+){2,3}")

    fun parse(version: String): List<Int>? =
        if (format.matches(version)) versionComponents(version) else null
}

private fun versionComponents(version: String): List<Int>? =
    version.split('.').map { it.toIntOrNull() ?: return null }

/** The two validation stages follow the schema and INDEX_SCHEMA.md from dictionary-v2.0.0. */
internal fun readDictionaryIndex(
    root: JsonElement,
    expectedSchema: String,
    releaseBase: String,
): DictionaryCatalogReadResult {
    val index = try {
        IndexObject(root, "$").also { it.validateStructure(expectedSchema) }
    } catch (e: IllegalArgumentException) {
        return DictionaryCatalogReadResult.StructureError(e.message.orEmpty())
    }
    return try {
        DictionaryCatalogReadResult.Valid(index.validateSemantics(releaseBase))
    } catch (e: IllegalArgumentException) {
        DictionaryCatalogReadResult.SemanticError(e.message.orEmpty())
    }
}

private fun IndexObject.validateStructure(expectedSchema: String) {
    require(string("schema") == expectedSchema) { "$path.schema: expected $expectedSchema" }
    objectAt("min_client_versions").apply {
        string("windows", windowsVersion)
        string("android", AndroidDictionaryVersion.format)
    }
    objectAt("categories").apply {
        for (category in DictionaryCategory.entries) {
            objectAt(category.key).validateCopyCharacters(recommendationLimits)
        }
    }
    objectAt("build").apply {
        nonblankStrings("converter", "rule_version")
        for (key in listOf("fcitx5_commit", "kenlm_commit", "libime_commit")) string(key, revision)
        string("pinyindict_sha256", sha256)
        // Schema dependentRequired: the provenance fields are optional as a pair.
        if (has("librime_commit") || has("rime_deployer_sha256")) {
            string("librime_commit", revision)
            string("rime_deployer_sha256", sha256)
        }
        objectAt("official").apply {
            string("url", https)
            string("sha256", sha256)
            string("sha256_unpacked", sha256)
            nonblankStrings("file", "revision", "normalization")
        }
    }
    for (entry in objects("dictionaries")) {
        entry.apply {
            string("id", id)
            require(DictionaryCategory.fromKey(string("category")) != null) {
                "$path.category: unknown category"
            }
            nonblankStrings(
                "display_name", "canonical_name", "display_name_zh", "artifact", "version",
                "license", "license_file", "notice_file", "limitations", "attribution",
                "modification_statement",
            )
            string("source_repository", https)
            string("license_url", https)
            string("source_revision", revision)
            for (key in listOf("source_input_sha256", "sha256", "license_sha256", "notice_sha256")) {
                string(key, sha256)
            }
            positiveInt64("size")
            positiveInt64("entry_count")
            boolean("technical_approved")
            boolean("distribution_approved")
            validateCopyCharacters(disclosureLimits)
            objectAt("compatibility").apply {
                require(string("format") == "LibIME pinyindict") {
                    "$path.format: expected LibIME pinyindict"
                }
                nonblankStrings("official_dictionary", "converter_rule")
            }
        }
    }
}

private fun IndexObject.validateSemantics(releaseBase: String): LoadedDictionaryCatalog {
    val versions = objectAt("min_client_versions")
    val androidMinimum = versions.text("android")
    for (platform in listOf("windows", "android")) {
        require(versionComponents(versions.text(platform)) != null) {
            "${versions.path}.$platform: version component exceeds signed 32-bit range"
        }
    }
    objectAt("build").objectAt("official").validateHttps("url")
    val categoryObjects = objectAt("categories")
    val categories = DictionaryCategory.entries.associateWith { category ->
        val copy = categoryObjects.objectAt(category.key)
        copy.validateCopyLengths(recommendationLimits)
        DictionaryCategoryCopy(
            recommendationZh = copy.text("recommendation_zh"),
            recommendationEn = copy.text("recommendation_en"),
            shortRecommendationZh = copy.text("short_recommendation_zh"),
        )
    }
    val seen = mutableSetOf<String>()
    val visible = objects("dictionaries").mapNotNull { entry ->
        val entryId = entry.text("id")
        require(seen.add(entryId)) { "${entry.path}.id: duplicate ID '$entryId'" }
        val category = requireNotNull(DictionaryCategory.fromKey(entry.text("category")))
        require(category in categories) { "${entry.path}.category: missing category recommendation" }
        entry.validateFileName("artifact", "$entryId.dict")
        entry.validateFileName("license_file", "$entryId.LICENSE")
        entry.validateFileName("notice_file", "$entryId.NOTICE")
        val size = entry.integerToken("size")
        val entryCount = entry.integerToken("entry_count")
        entry.validateHttps("source_repository")
        entry.validateHttps("license_url")
        entry.validateCopyLengths(disclosureLimits)
        if (!entry.boolean("technical_approved") || !entry.boolean("distribution_approved")) {
            return@mapNotNull null
        }
        PinyinDictionaryCatalogEntry(
            id = entryId,
            displayName = entry.text("display_name"),
            displayNameZh = entry.text("display_name_zh"),
            canonicalName = entry.text("canonical_name"),
            category = category,
            version = entry.text("version"),
            url = "$releaseBase/${entry.text("artifact")}",
            size = size,
            sha256 = entry.text("sha256"),
            license = entry.text("license"),
            licenseUrl = entry.text("license_url"),
            sourceRepository = entry.text("source_repository"),
            sourceRevision = entry.text("source_revision"),
            sourceInputSha256 = entry.text("source_input_sha256"),
            noticeSha256 = entry.text("notice_sha256"),
            englishDisclosure = DictionaryDisclosure(
                entry.text("attribution"),
                entry.text("modification_statement"),
                entry.text("limitations"),
            ),
            chineseDisclosure = DictionaryDisclosure(
                entry.text("attribution_zh"),
                entry.text("modification_statement_zh"),
                entry.text("limitations_zh"),
            ),
            entryCount = entryCount,
        )
    }
    return LoadedDictionaryCatalog(androidMinimum, categories, visible)
}

private class IndexObject(element: JsonElement?, val path: String) {
    private val fields = requireNotNull(element as? JsonObject) { "$path: expected object" }

    fun has(key: String): Boolean = key in fields

    fun objectAt(key: String): IndexObject = IndexObject(fields[key], "$path.$key")

    fun objects(key: String): List<IndexObject> {
        val array = requireNotNull(fields[key] as? JsonArray) { "$path.$key: expected array" }
        return array.mapIndexed { i, value -> IndexObject(value, "$path.$key[$i]") }
    }

    fun text(key: String): String = primitive(key).content

    fun string(key: String, format: Regex? = null): String {
        val value = primitive(key)
        require(value.isString) { "$path.$key: expected string" }
        val text = value.content
        require(format?.matches(text) ?: nonblank.containsMatchIn(text)) {
            "$path.$key: invalid string format"
        }
        return text
    }

    fun nonblankStrings(vararg keys: String) {
        for (key in keys) string(key)
    }

    fun boolean(key: String): Boolean {
        val value = primitive(key)
        require(!value.isString && (value.content == "true" || value.content == "false")) {
            "$path.$key: expected boolean"
        }
        return value.content == "true"
    }

    fun positiveInt64(key: String) {
        val value = primitive(key)
        // JSON Schema integer permits integral numeric values such as 1.0.
        val number = if (!value.isString && jsonNumber.matches(value.content)) {
            value.content.toBigDecimalOrNull()
        } else {
            null
        }
        require(
            number != null && number >= BigDecimal.ONE && number <= maxInt64 &&
                number.stripTrailingZeros().scale() <= 0
        ) { "$path.$key: expected an integer in 1..${Long.MAX_VALUE}" }
    }

    fun integerToken(key: String): Long {
        val number = text(key).toLongOrNull()
        require(number != null && number > 0) { "$path.$key: expected a positive JSON integer token" }
        return number
    }

    fun validateFileName(key: String, expected: String) {
        require(text(key) == expected) { "$path.$key: expected '$expected'" }
    }

    fun validateHttps(key: String) {
        val uri = try {
            URI(text(key)).parseServerAuthority()
        } catch (_: URISyntaxException) {
            null
        }
        require(uri?.host?.isNotEmpty() == true && uri.port in -1..65535) {
            "$path.$key: invalid HTTPS host or port"
        }
    }

    fun validateCopyCharacters(limits: Map<String, Int>) {
        for (key in limits.keys) string(key, copyCharacters)
    }

    fun validateCopyLengths(limits: Map<String, Int>) {
        for ((key, max) in limits) {
            val trimmed = text(key).trim { whiteSpace.matches(it.toString()) }
            var offset = 0
            var length = 0
            while (offset < trimmed.length) {
                val codePoint = trimmed.codePointAt(offset)
                require(codePoint !in 0xd800..0xdfff) { "$path.$key: unpaired surrogate" }
                offset += Character.charCount(codePoint)
                length++
            }
            require(length in 1..max) { "$path.$key: expected 1..$max code points after trimming" }
        }
    }

    private fun primitive(key: String): JsonPrimitive =
        requireNotNull(fields[key] as? JsonPrimitive) { "$path.$key: expected primitive" }
}
