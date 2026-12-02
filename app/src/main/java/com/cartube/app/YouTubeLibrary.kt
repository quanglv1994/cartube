package com.cartube.app

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads the signed-in person's lists with Google's official YouTube Data API. Read only: the
 * app asks for nothing that could change the account.
 */
object YouTubeLibrary {

    const val SCOPE = "https://www.googleapis.com/auth/youtube.readonly"

    enum class Kind(val query: String) {
        SUBSCRIPTIONS("subscriptions?part=snippet&mine=true&order=alphabetical"),
        PLAYLISTS("playlists?part=snippet&mine=true"),
        LIKED("videos?part=snippet&myRating=like")
    }

    /** One row of a list and the page it opens. */
    data class Entry(val title: String, val subtitle: String, val url: String)

    data class Page(val entries: List<Entry>, val next: String?)

    sealed class Result {
        data class Loaded(val page: Page) : Result()

        /** [reason] is Google's short error name, or a network or format problem. */
        data class Failed(val reason: String) : Result()
    }

    private val idPattern = Regex("""[A-Za-z0-9_-]{2,64}""")

    /** Call off the main thread. */
    fun fetch(token: String, kind: Kind, pageToken: String?): Result {
        val next = pageToken?.takeIf { idPattern.matches(it) }?.let { "&pageToken=$it" }.orEmpty()
        val address = "https://www.googleapis.com/youtube/v3/${kind.query}&maxResults=50$next"
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(address).openConnection() as HttpURLConnection
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            // The token travels in a header so that it never appears in an address.
            connection.setRequestProperty("Authorization", "Bearer $token")
            val code = connection.responseCode
            if (code == 200) {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                Result.Loaded(parse(body, kind))
            } else {
                val body = connection.errorStream?.bufferedReader()?.use { it.readText() }
                Result.Failed(errorReason(body) ?: "HTTP $code")
            }
        } catch (e: IOException) {
            Result.Failed("network")
        } catch (e: JSONException) {
            Result.Failed("format")
        } finally {
            connection?.disconnect()
        }
    }

    fun parse(body: String, kind: Kind): Page {
        val data = JSONObject(body)
        val items = data.optJSONArray("items")
        val entries = mutableListOf<Entry>()
        for (index in 0 until (items?.length() ?: 0)) {
            val item = items!!.getJSONObject(index)
            val snippet = item.optJSONObject("snippet") ?: continue
            val title = snippet.optString("title").trim()
            val id = when (kind) {
                Kind.SUBSCRIPTIONS -> snippet.optJSONObject("resourceId")?.optString("channelId")
                Kind.PLAYLISTS, Kind.LIKED -> item.optString("id")
            }
            if (title.isEmpty() || id == null || !idPattern.matches(id)) continue
            entries += when (kind) {
                Kind.SUBSCRIPTIONS ->
                    Entry(title, "", "https://www.youtube.com/channel/$id/videos")
                Kind.PLAYLISTS ->
                    Entry(title, "", "https://www.youtube.com/playlist?list=$id")
                Kind.LIKED ->
                    Entry(title, snippet.optString("channelTitle"), "https://www.youtube.com/watch?v=$id")
            }
        }
        return Page(entries, data.optString("nextPageToken").ifEmpty { null })
    }

    fun errorReason(body: String?): String? = try {
        body?.let {
            JSONObject(it).getJSONObject("error").getJSONArray("errors")
                .getJSONObject(0).getString("reason")
        }
    } catch (e: JSONException) {
        null
    }
}
