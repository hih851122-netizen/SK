package com.example.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class WebSourceSnippet(
    val title: String,
    val url: String,
    val snippet: String,
    val fetchedAt: String
)

class LiveWebResearchClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private fun nowIso(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).format(Date())

    suspend fun searchWebSources(query: String): Result<List<WebSourceSnippet>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = query.trim()
            require(trimmed.isNotEmpty()) { "Research query cannot be empty." }

            if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return@runCatching listOf(fetchDirectUrl(trimmed))
            }

            val results = mutableListOf<WebSourceSnippet>()
            val timestamp = nowIso()

            // 1. DuckDuckGo Instant Answer JSON API (no API key required)
            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val req = Request.Builder()
                    .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                    .header("User-Agent", "SK-AI-Assistant/1.0 (Android)")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        if (body.isNotBlank()) {
                            val json = JSONObject(body)
                            val abstractText = json.optString("AbstractText")
                            val abstractUrl = json.optString("AbstractURL")
                            val heading = json.optString("Heading").ifBlank { trimmed }
                            if (abstractText.isNotBlank() && abstractUrl.isNotBlank()) {
                                results.add(
                                    WebSourceSnippet(
                                        title = heading,
                                        url = abstractUrl,
                                        snippet = abstractText.take(1200),
                                        fetchedAt = timestamp
                                    )
                                )
                            }
                            val related = json.optJSONArray("RelatedTopics")
                            if (related != null) {
                                for (i in 0 until minOf(related.length(), 4)) {
                                    val item = related.optJSONObject(i) ?: continue
                                    val text = item.optString("Text")
                                    val firstUrl = item.optString("FirstURL")
                                    if (text.isNotBlank() && firstUrl.isNotBlank()) {
                                        results.add(
                                            WebSourceSnippet(
                                                title = text.substringBefore(" - ").take(90),
                                                url = firstUrl,
                                                snippet = text.take(500),
                                                fetchedAt = timestamp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Wikipedia OpenSearch / Query API for factual grounding & source links
            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val wikiUrl = "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=4"
                val req = Request.Builder()
                    .url(wikiUrl)
                    .header("User-Agent", "SK-AI-Assistant/1.0 (Android)")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val searchArr = JSONObject(body)
                            .optJSONObject("query")
                            ?.optJSONArray("search")
                        if (searchArr != null) {
                            for (i in 0 until minOf(searchArr.length(), 4)) {
                                val item = searchArr.optJSONObject(i) ?: continue
                                val title = item.optString("title")
                                val rawSnippet = item.optString("snippet")
                                    .replace(Regex("<[^>]+>"), " ")
                                    .replace(Regex("\\s+"), " ")
                                    .trim()
                                val articleUrl = "https://en.wikipedia.org/wiki/" +
                                    URLEncoder.encode(title.replace(" ", "_"), "UTF-8")
                                if (title.isNotBlank() && rawSnippet.isNotBlank()) {
                                    results.add(
                                        WebSourceSnippet(
                                            title = "$title (Wikipedia)",
                                            url = articleUrl,
                                            snippet = rawSnippet.take(600),
                                            fetchedAt = timestamp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            results.distinctBy { it.url }.take(6)
        }
    }

    private fun fetchDirectUrl(url: String): WebSourceSnippet {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "SK-AI-Assistant/1.0 (Android)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code} fetching $url")
            }
            val raw = resp.body?.string().orEmpty()
            val title = Regex("<title[^>]*>(.*?)</title>", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.getOrNull(1)
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.ifBlank { url } ?: url
            val cleaned = raw
                .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .take(3500)
            return WebSourceSnippet(
                title = title.take(120),
                url = url,
                snippet = cleaned.ifBlank { "Fetched URL with no extractable plain text (may require JavaScript)." },
                fetchedAt = nowIso()
            )
        }
    }
}
