package com.epannxd.animein.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Wrapper generik API berpola { status, success, data } dan { status, success, error }.
 */
@Serializable
data class ApiResponseDto<T>(
    val status: Int? = null,
    val success: Boolean = false,
    val data: T? = null,
    val error: String? = null,
    val message: String? = null
)

/**
 * Helper parsing defensif untuk mencegah crash saat field API berbeda tipe atau null.
 */
object JsonExtract {
    fun JsonElement?.asObj(): JsonObject? =
        if (this == null || this is JsonNull) null else runCatching { this.jsonObject }.getOrNull()

    fun JsonElement?.asArr(): JsonArray? =
        if (this == null || this is JsonNull) null else runCatching { this.jsonArray }.getOrNull()

    fun JsonObject?.str(vararg keys: String): String? {
        if (this == null) return null
        for (key in keys) {
            val el = this[key] ?: continue
            if (el is JsonNull) continue
            val value = runCatching { el.jsonPrimitive.contentOrNull }.getOrNull()
            if (!value.isNullOrBlank()) return value.trim()
        }
        return null
    }

    fun JsonObject?.arr(vararg keys: String): List<JsonObject> {
        if (this == null) return emptyList()
        for (key in keys) {
            val arr = this[key].asArr()
            if (arr != null && arr.isNotEmpty()) {
                return arr.mapNotNull { it.asObj() }
            }
        }
        return emptyList()
    }

    fun JsonObject?.strList(vararg keys: String): List<String> {
        if (this == null) return emptyList()
        for (key in keys) {
            val arr = this[key].asArr() ?: continue
            val items = arr.mapNotNull { el ->
                when (el) {
                    is JsonPrimitive -> el.contentOrNull?.takeIf { it.isNotBlank() }
                    is JsonObject -> el.str("name", "title", "genre", "slug")
                    else -> null
                }
            }
            if (items.isNotEmpty()) return items
        }
        return emptyList()
    }

    fun JsonObject?.obj(vararg keys: String): JsonObject? {
        if (this == null) return null
        for (key in keys) {
            val o = this[key].asObj()
            if (o != null) return o
        }
        return null
    }

    fun JsonObject?.bool(vararg keys: String): Boolean? {
        if (this == null) return null
        for (key in keys) {
            val el = this[key] ?: continue
            val b = runCatching { el.jsonPrimitive.booleanOrNull }.getOrNull()
            if (b != null) return b
        }
        return null
    }

    fun extractSlug(rawSlugOrUrl: String?): String {
        if (rawSlugOrUrl.isNullOrBlank()) return ""
        val trimmed = rawSlugOrUrl.trim().trimEnd('/')
        return if (trimmed.contains("/")) trimmed.substringAfterLast('/') else trimmed
    }

    fun inferQuality(labelOrUrl: String): String {
        val lower = labelOrUrl.lowercase()
        return when {
            lower.contains("1080") -> "1080p"
            lower.contains("720") -> "720p"
            lower.contains("480") -> "480p"
            lower.contains("360") -> "360p"
            lower.contains("auto") || lower.contains("hls") || lower.contains("m3u8") -> "Auto HLS"
            else -> "HD"
        }
    }
}
