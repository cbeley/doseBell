package io.github.cbeley.dosebell.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class RxSuggestion(
    val displayName: String,
    val route: String?,
    val strengths: List<String>
)

/**
 * Queries the free, keyless US NIH NLM Clinical Table Search Service (RxTerms v3).
 * Docs: https://clinicaltables.nlm.nih.gov/apidoc/rxterms/v3/doc.html
 */
object RxTermsClient {
    private const val BASE_URL =
        "https://clinicaltables.nlm.nih.gov/api/rxterms/v3/search"

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun search(query: String, maxResults: Int = 8): List<RxSuggestion> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()

        return withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = URL(
                    "$BASE_URL?terms=$encoded&ef=STRENGTHS_AND_FORMS&maxList=$maxResults"
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                        emptyList()
                    } else {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        parseResponse(body)
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(emptyList())
        }
    }

    /**
     * Parses the RxTerms v3 JSON tuple:
     * [ totalCount, [code1, code2, ...], { "STRENGTHS_AND_FORMS": [[...], [...]] }, [[display1], ...] ]
     */
    internal fun parseResponse(rawJson: String): List<RxSuggestion> {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonArray
            ?: return emptyList()
        if (root.size < 3) return emptyList()

        val namesArray = root[1] as? JsonArray ?: return emptyList()
        val extraObj = root[2] as? JsonObject
        val strengthsOuter = extraObj?.get("STRENGTHS_AND_FORMS") as? JsonArray

        val results = mutableListOf<RxSuggestion>()
        val seenNames = mutableSetOf<String>()

        for (i in namesArray.indices) {
            val rawName = runCatching { namesArray[i].jsonPrimitive.content }.getOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: continue

            val (cleanName, route) = splitNameAndRoute(rawName)
            val strengths = (strengthsOuter?.getOrNull(i) as? JsonArray)
                ?.mapNotNull { runCatching { it.jsonPrimitive.content.trim() }.getOrNull() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                ?.take(6)
                ?: emptyList()

            val dedupKey = "${cleanName.lowercase()}|${route.orEmpty().lowercase()}"
            if (seenNames.add(dedupKey)) {
                results.add(
                    RxSuggestion(
                        displayName = cleanName,
                        route = route,
                        strengths = strengths
                    )
                )
            }
        }
        return results
    }

    internal fun splitNameAndRoute(raw: String): Pair<String, String?> {
        val openIdx = raw.lastIndexOf('(')
        val closeIdx = raw.lastIndexOf(')')
        if (openIdx > 0 && closeIdx > openIdx) {
            val base = raw.substring(0, openIdx).trim()
            val route = raw.substring(openIdx + 1, closeIdx).trim().takeIf { it.isNotEmpty() }
            return toReadableTitleCase(base) to route
        }
        return toReadableTitleCase(raw) to null
    }

    private fun toReadableTitleCase(text: String): String {
        return text.lowercase()
            .split(" ")
            .filter { it.isNotEmpty() }
            .joinToString(" ") { word ->
                word.split("-").joinToString("-") { part ->
                    part.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                    }
                }
            }
    }
}
