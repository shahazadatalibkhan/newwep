package com.example.data

import com.example.model.ChromeMode
import com.example.model.WebProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SiteInspectionResult(
    val resolvedUrl: String,
    val title: String,
    val description: String,
    val themeColorHex: String?,
    val faviconUrl: String?,
    val suggestedPackageName: String,
    val pwaManifestFound: Boolean,
    val pwaDisplayMode: String?,
    val httpStatusCode: Int,
)

class SiteInspectorService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun inspect(rawUrl: String): Result<SiteInspectionResult> = withContext(Dispatchers.IO) {
        try {
            val normalized = WebProject.normalizeUrl(rawUrl)
            val parsedUrl = normalized.toHttpUrlOrNull()
                ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// URL."))

            val request = Request.Builder()
                .url(parsedUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                )
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val finalUrl = response.request.url
                val statusCode = response.code
                val bodyText = response.body?.string()?.take(250_000).orEmpty()

                var title = extractTagContent(bodyText, "title")
                    ?: extractMetaContent(bodyText, "property", "og:title")
                    ?: finalUrl.host
                title = decodeBasicEntities(title).trim().take(30)
                if (title.isEmpty()) title = finalUrl.host.take(30)

                val description = decodeBasicEntities(
                    extractMetaContent(bodyText, "name", "description")
                        ?: extractMetaContent(bodyText, "property", "og:description")
                        ?: ""
                ).trim().take(300)

                var themeColor = extractMetaContent(bodyText, "name", "theme-color")
                    ?.takeIf { WebProject.HEX_COLOR_REGEX.matches(it.trim()) }
                    ?.trim()
                    ?.uppercase()

                var iconUrl = extractLinkHref(bodyText, listOf("apple-touch-icon", "icon", "shortcut icon"))
                    ?.let { finalUrl.resolve(it)?.toString() }
                    ?: "${finalUrl.scheme}://${finalUrl.host}/favicon.ico"

                var pwaFound = false
                var pwaDisplay: String? = null
                val manifestHref = extractLinkHref(bodyText, listOf("manifest"))
                val manifestUrl = manifestHref?.let { finalUrl.resolve(it) }
                if (manifestUrl != null) {
                    runCatching {
                        val manifestReq = Request.Builder().url(manifestUrl).get().build()
                        client.newCall(manifestReq).execute().use { mResp ->
                            if (mResp.isSuccessful) {
                                val rawJson = mResp.body?.string()?.take(100_000)
                                if (!rawJson.isNullOrBlank()) {
                                    val json = JSONObject(rawJson)
                                    pwaFound = true
                                    val shortName = json.optString("short_name").ifBlank { json.optString("name") }
                                    if (shortName.isNotBlank()) {
                                        title = shortName.trim().take(30)
                                    }
                                    val manifestTheme = json.optString("theme_color")
                                    if (WebProject.HEX_COLOR_REGEX.matches(manifestTheme.trim())) {
                                        themeColor = manifestTheme.trim().uppercase()
                                    }
                                    pwaDisplay = json.optString("display").takeIf { it.isNotBlank() }
                                    val icons = json.optJSONArray("icons")
                                    if (icons != null && icons.length() > 0) {
                                        val firstSrc = icons.optJSONObject(icons.length() - 1)?.optString("src")
                                        if (!firstSrc.isNullOrBlank()) {
                                            manifestUrl.resolve(firstSrc)?.toString()?.let { iconUrl = it }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Result.success(
                    SiteInspectionResult(
                        resolvedUrl = finalUrl.toString(),
                        title = title,
                        description = description,
                        themeColorHex = themeColor,
                        faviconUrl = iconUrl,
                        suggestedPackageName = derivePackageName(finalUrl.host),
                        pwaManifestFound = pwaFound,
                        pwaDisplayMode = pwaDisplay,
                        httpStatusCode = statusCode,
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun applyInspectionToProject(current: WebProject, result: SiteInspectionResult): WebProject {
        val suggestedChrome = when (result.pwaDisplayMode?.lowercase()) {
            "fullscreen", "standalone" -> ChromeMode.FULLSCREEN.name
            else -> current.chromeMode
        }
        return current.copy(
            appName = result.title.ifBlank { current.appName }.take(30),
            packageName = result.suggestedPackageName,
            websiteUrl = result.resolvedUrl.take(500),
            description = result.description.ifBlank { current.description }.take(300),
            primaryColorHex = result.themeColorHex ?: current.primaryColorHex,
            faviconUrl = result.faviconUrl,
            chromeMode = suggestedChrome,
        )
    }

    private fun derivePackageName(host: String): String {
        val cleaned = host.lowercase()
            .removePrefix("www.")
            .removePrefix("m.")
            .split(".")
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
            .replace(Regex("[^a-z0-9]"), "")
            .ifEmpty { "webapp" }
        val safeSegment = if (cleaned.first().isDigit()) "app$cleaned" else cleaned
        return "com.web2apk.$safeSegment".take(100)
    }

    private fun extractTagContent(html: String, tag: String): String? {
        val regex = Regex("<$tag[^>]*>(.*?)</$tag>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        return regex.find(html)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun extractMetaContent(html: String, attr: String, attrValue: String): String? {
        val patternA = Regex(
            """<meta[^>]*$attr\s*=\s*["']$attrValue["'][^>]*content\s*=\s*["']([^"']*)["'][^>]*>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val patternB = Regex(
            """<meta[^>]*content\s*=\s*["']([^"']*)["'][^>]*$attr\s*=\s*["']$attrValue["'][^>]*>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        return (patternA.find(html) ?: patternB.find(html))?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun extractLinkHref(html: String, relTargets: List<String>): String? {
        val linkTags = Regex("<link[^>]+>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).findAll(html)
        for (rel in relTargets) {
            for (match in linkTags) {
                val tag = match.value
                val relMatch = Regex("""rel\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(tag)
                    ?.groupValues?.getOrNull(1)?.lowercase()
                if (relMatch != null && relMatch.split(Regex("\\s+")).contains(rel.lowercase())) {
                    val href = Regex("""href\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(tag)
                        ?.groupValues?.getOrNull(1)?.trim()
                    if (!href.isNullOrEmpty()) return href
                }
            }
        }
        return null
    }

    private fun decodeBasicEntities(input: String): String =
        input.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
}
