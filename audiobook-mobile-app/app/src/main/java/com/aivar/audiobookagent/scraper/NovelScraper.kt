package com.aivar.audiobookagent.scraper

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class ScrapedChapter(
    val title: String,
    val body: String,
    val nextUrl: String?
)

data class BookMeta(
    val suggestedTitle: String
)

@Singleton
class NovelScraper @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun scrapeChapter(url: String): ScrapedChapter = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 Chrome/91.0 Mobile Safari/537.36"
            )
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.5")
            .build()

        val response = client.newCall(request).execute()
        val html = response.body?.string() ?: throw Exception("Empty response from $url")
        response.close()

        val doc = Jsoup.parse(html, url)

        // Remove ads and navigation noise
        doc.select("[id^=pf-]").remove()
        doc.select("[data-format]").remove()
        doc.select(".chr-nav").remove()
        doc.select("#chr-nav-top").remove()
        doc.select("#chr-nav-bottom").remove()
        doc.select("script").remove()
        doc.select("style").remove()

        // Extract title
        val title = when {
            doc.selectFirst("#chr-title") != null -> doc.selectFirst("#chr-title")!!.text().trim()
            doc.selectFirst("#chr-content h4") != null -> doc.selectFirst("#chr-content h4")!!.text().trim()
            else -> doc.title().trim()
        }

        // Extract body from #chr-content
        val contentEl = doc.selectFirst("#chr-content")
        val body = if (contentEl != null) {
            // Remove headings that start with "chapter" (case-insensitive)
            contentEl.select("h1, h2, h3, h4, h5, h6").forEach { heading ->
                if (heading.text().trim().lowercase().startsWith("chapter")) {
                    heading.remove()
                }
            }
            // Collect paragraph text; strip double quotes so stored text is clean
            contentEl.select("p")
                .map { it.text().trim().replace(Regex("""["“”„‟]"""), "") }
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
        } else {
            doc.select("p")
                .map { it.text().trim().replace(Regex("""["“”„‟]"""), "") }
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
        }

        // Extract next chapter URL
        val nextEl = doc.selectFirst("#next_chap")
        val rawNext = nextEl?.absUrl("href")?.takeIf { href ->
            href.isNotBlank() && !href.endsWith("/") && !href.endsWith("/null") &&
                    !href.equals("null", ignoreCase = true)
        }

        ScrapedChapter(title = title, body = body, nextUrl = rawNext)
    }

    suspend fun scrapeBookMeta(url: String): BookMeta = withContext(Dispatchers.IO) {
        // Extract slug from URL pattern /b/{slug}/
        val slugRegex = Regex("/b/([^/]+)/?")
        val match = slugRegex.find(url)
        val slug = match?.groupValues?.getOrNull(1) ?: ""

        val title = if (slug.isNotBlank()) {
            slug.replace("-", " ")
                .split(" ")
                .joinToString(" ") { word ->
                    word.replaceFirstChar { it.uppercase() }
                }
        } else {
            // Try to fetch and parse title from page
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36")
                    .build()
                val response = client.newCall(request).execute()
                val html = response.body?.string() ?: ""
                response.close()
                val doc = Jsoup.parse(html)
                doc.title().trim().ifBlank { "Unknown Book" }
            } catch (e: Exception) {
                "Unknown Book"
            }
        }

        BookMeta(suggestedTitle = title)
    }

    fun extractChapterNumber(url: String): Int {
        val regex = Regex("chapter[\\-_]?(\\d+)", RegexOption.IGNORE_CASE)
        val match = regex.find(url)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
    }
}
