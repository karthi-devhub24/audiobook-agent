package com.aivar.audiobookagent.scraper

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class ScrapedChapter(
    val title: String,
    val body: String,
    val nextUrl: String?
)

data class BookMeta(
    val suggestedTitle: String,
    val coverImageUrl: String?
)

@Singleton
class NovelScraper @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun scrapeChapter(url: String): ScrapedChapter {
        var lastException: Exception? = null
        repeat(3) { attempt ->
            try {
                return scrapeChapterOnce(url)
            } catch (e: IOException) {
                lastException = e
                Log.w("NovelScraper", "Attempt ${attempt + 1}/3 failed for $url: ${e.message}")
                if (attempt < 2) delay(2000L * (attempt + 1))
            }
        }
        throw lastException!!
    }

    private suspend fun scrapeChapterOnce(url: String): ScrapedChapter = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                // Desktop UA: avoids mobile layouts where #next_chap href is JS-populated
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
            )
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.5")
            .header("Referer", "https://www.google.com/")
            .build()

        val response = client.newCall(request).execute()
        val html = response.body?.string() ?: throw Exception("Empty response from $url")
        // Use the final URL after redirects as Jsoup base so relative hrefs resolve correctly
        val finalUrl = response.request.url.toString()
        response.close()

        val doc = Jsoup.parse(html, finalUrl)

        // Extract next chapter URL BEFORE removing nav elements
        val nextEl = doc.selectFirst("#next_chap")
            ?: doc.selectFirst("a.next_chap")
            ?: doc.selectFirst("a[rel=next]")
            ?: doc.selectFirst("a[data-chapter-nav=next]")
        val href = nextEl?.attr("href")
        val rawNext = if (nextEl != null && !nextEl.hasAttr("disabled") && !isDeadNextLink(href)) {
            nextEl.absUrl("href").takeIf { it.isNotBlank() }
        } else {
            null
        }
        Log.d("NovelScraper", "url=$finalUrl | nextEl=${nextEl?.id()} | href=$href | rawNext=$rawNext")

        // Remove ads and navigation noise
        doc.select("[id^=pf-]").remove()
        doc.select("[data-format]").remove()
        doc.select(".chr-nav, .chapter-nav").remove()
        doc.select("#chr-nav-top, #chr-nav-bottom").remove()
        doc.select("script, style, noscript").remove()

        // Extract title — mirrors web extractTitle() priority order
        val title = doc.selectFirst("h2.chr-title, .chr-title, h1.chr-title, .chapter-title, h1.chapter-title")
            ?.text()?.trim()?.takeIf { it.isNotEmpty() }
            ?: doc.selectFirst("#chr-content h1, #chr-content h2, #chr-content h3, #chr-content h4")
                ?.text()?.trim()?.takeIf { it.isNotEmpty() }
            ?: doc.title().split("|")[0].split(" - ")[0].trim()

        // Extract body — mirrors web extractBody() content selector list
        val contentEl = doc.selectFirst("#chr-content, .chr-c, #chapter-content, .chapter-content, #content, .text-left, .reading-content")
        val body = if (contentEl != null) {
            contentEl.select("h1, h2, h3, h4, h5, h6").forEach { heading ->
                val t = heading.text().trim().lowercase()
                if (t.startsWith("chapter") || t.matches(Regex("ch\\s*\\d.*"))) heading.remove()
            }
            val paras = contentEl.select("p")
                .map { it.text().trim().replace(Regex("[“”\"„‟]"), "") }
                .filter { it.length > 2 }
            if (paras.isNotEmpty()) paras.joinToString("\n\n") else contentEl.text().trim()
        } else {
            doc.select("p")
                .map { it.text().trim().replace(Regex("[“”\"„‟]"), "") }
                .filter { it.length > 2 }
                .joinToString("\n\n")
        }

        ScrapedChapter(title = title, body = body, nextUrl = rawNext)
    }

    suspend fun scrapeBookMeta(url: String): BookMeta = withContext(Dispatchers.IO) {
        val slug = Regex("/b/([^/]+)").find(url)?.groupValues?.getOrNull(1) ?: ""
        val titleFromSlug = slug.takeIf { it.isNotBlank() }?.let { s ->
            s.replace("-", " ").split(" ")
                .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
        }

        // Derive the book landing page by keeping only up to /b/{slug}
        val bookPageUrl = Regex("(https?://[^/]+/b/[^/]+)").find(url)?.groupValues?.getOrNull(1)

        return@withContext if (bookPageUrl != null) {
            try {
                val request = Request.Builder()
                    .url(bookPageUrl)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.5")
                    .build()
                val response = client.newCall(request).execute()
                val html = response.body?.string() ?: ""
                response.close()
                val doc = Jsoup.parse(html, bookPageUrl)

                val title = titleFromSlug
                    ?: doc.selectFirst("h3.title[itemprop=name], h1[itemprop=name]")?.text()?.trim()
                    ?: doc.title().split("|")[0].trim().ifBlank { "Unknown Book" }

                // meta[itemprop=image] is the most reliable selector (schema.org structured data)
                val coverImageUrl =
                    doc.selectFirst("meta[itemprop=image]")?.attr("content")?.takeIf { it.isNotBlank() }
                        ?: doc.selectFirst("div.book img[src]")?.absUrl("src")?.takeIf { it.isNotBlank() }
                        ?: doc.selectFirst("div.books img[src]")?.absUrl("src")?.takeIf { it.isNotBlank() }

                BookMeta(suggestedTitle = title, coverImageUrl = coverImageUrl)
            } catch (e: Exception) {
                BookMeta(suggestedTitle = titleFromSlug ?: "Unknown Book", coverImageUrl = null)
            }
        } else {
            BookMeta(suggestedTitle = titleFromSlug ?: "Unknown Book", coverImageUrl = null)
        }
    }

    fun extractChapterNumber(url: String): Int {
        val regex = Regex("chapter[\\-_]?(\\d+)", RegexOption.IGNORE_CASE)
        val match = regex.find(url)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
    }

    private fun isDeadNextLink(href: String?): Boolean {
        if (href.isNullOrBlank()) return true
        val t = href.trim()
        return t == "null" || t == "#" || t.startsWith("javascript") ||
               t.endsWith("/null", ignoreCase = true)
    }
}
