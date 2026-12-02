package com.cartube.app

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/** Reading and building YouTube addresses. Plain Kotlin so it can be unit tested on the PC. */
object YouTubeUrls {

    const val HOME = "https://m.youtube.com/"

    private val linkPattern = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val idPattern = Regex("""[A-Za-z0-9_-]{11}""")

    /** The same address on the computer or the mobile site, to match the chosen layout. */
    fun forLayout(url: String, desktop: Boolean): String {
        val from = if (desktop) "https://m.youtube.com" else "https://www.youtube.com"
        val to = if (desktop) "https://www.youtube.com" else "https://m.youtube.com"
        return if (url == from || url.startsWith("$from/")) to + url.removePrefix(from) else url
    }

    fun search(query: String): String =
        "https://m.youtube.com/results?search_query=" +
            URLEncoder.encode(query.trim(), "UTF-8")

    /** The first YouTube link in shared or pasted text, as an https address; null if none. */
    fun fromText(text: String): String? =
        linkPattern.findAll(text).firstNotNullOfOrNull { normalize(it.value) }

    fun videoId(url: String): String? {
        val uri = parse(url) ?: return null
        val host = uri.host.lowercase()
        val path = uri.rawPath.orEmpty()
        val candidate = when {
            host == "youtu.be" -> path.trim('/').substringBefore('/')
            !isYouTubeHost(host) -> null
            path == "/watch" -> query(uri, "v")
            else -> listOf("/shorts/", "/live/", "/embed/")
                .firstOrNull { path.startsWith(it) }
                ?.let { path.removePrefix(it).substringBefore('/') }
        }
        return candidate?.takeIf { idPattern.matches(it) }
    }

    private fun normalize(url: String): String? {
        val uri = parse(url) ?: return null
        val host = uri.host.lowercase()
        if (host != "youtu.be" && !isYouTubeHost(host)) return null

        val id = videoId(url)
        if (id != null) {
            val start = query(uri, "t")?.takeIf { it.matches(Regex("""[0-9hms]+""")) }
            return "${HOME}watch?v=$id" + (start?.let { "&t=$it" } ?: "")
        }
        if (host == "youtu.be") return null
        // Playlists, channels and the like: keep the address but force https.
        val tail = uri.rawQuery?.let { "?$it" }.orEmpty()
        return "https://$host${uri.rawPath.orEmpty()}$tail"
    }

    private fun isYouTubeHost(host: String) = host == "youtube.com" || host.endsWith(".youtube.com")

    private fun parse(url: String): URI? = try {
        URI(url.trim()).takeIf {
            it.host != null && (it.scheme.equals("https", true) || it.scheme.equals("http", true))
        }
    } catch (e: java.net.URISyntaxException) {
        null
    }

    private fun query(uri: URI, name: String): String? =
        uri.rawQuery?.split('&')
            ?.firstOrNull { it.startsWith("$name=") }
            ?.let {
                try {
                    URLDecoder.decode(it.substringAfter('='), "UTF-8")
                } catch (e: IllegalArgumentException) {
                    null
                }
            }
}
