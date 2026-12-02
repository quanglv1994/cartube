package com.cartube.app

import org.json.JSONArray
import org.json.JSONException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class Segment(val start: Double, val end: Double)

/**
 * Looks up skippable segments at sponsor.ajay.app. Only the first four characters of the
 * video id's hash are sent, so the service does not learn which video is playing.
 * The request is made natively because YouTube's page rules can block it from a script.
 */
object SponsorBlockClient {
    private const val CATEGORIES = """["sponsor","selfpromo"]"""

    /** Returns an empty list when there is nothing to skip, and null when the lookup failed. */
    fun fetch(videoId: String): List<Segment>? {
        val address = "https://sponsor.ajay.app/api/skipSegments/${hashPrefix(videoId)}" +
            "?categories=" + URLEncoder.encode(CATEGORIES, "UTF-8")
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(address).openConnection() as HttpURLConnection
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            when (connection.responseCode) {
                200 -> parse(connection.inputStream.bufferedReader().use { it.readText() }, videoId)
                404 -> emptyList()
                else -> null
            }
        } catch (e: IOException) {
            null
        } catch (e: JSONException) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun hashPrefix(videoId: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(videoId.toByteArray(Charsets.UTF_8))
            .take(2)
            .joinToString("") { "%02x".format(it) }

    /** Picks this video's "skip" segments out of the answer, which can cover several videos. */
    fun parse(body: String, videoId: String): List<Segment> {
        val videos = JSONArray(body)
        val result = mutableListOf<Segment>()
        for (i in 0 until videos.length()) {
            val video = videos.getJSONObject(i)
            if (video.optString("videoID") != videoId) continue
            val segments = video.getJSONArray("segments")
            for (j in 0 until segments.length()) {
                val item = segments.getJSONObject(j)
                if (item.optString("actionType", "skip") != "skip") continue
                val times = item.getJSONArray("segment")
                val start = times.getDouble(0)
                val end = times.getDouble(1)
                if (start >= 0 && end > start) result += Segment(start, end)
            }
        }
        return result.sortedBy { it.start }
    }
}
