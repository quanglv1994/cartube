package com.cartube.app

import org.json.JSONException
import org.json.JSONObject

/** What the page's player is doing, as shown on the car's media card. */
data class NowPlaying(
    val state: State,
    val title: String = "",
    val author: String = "",
    val videoId: String = "",
    val durationMs: Long = 0,
    val positionMs: Long = 0
) {
    enum class State { NONE, PLAYING, PAUSED }

    companion object {
        val NOTHING = NowPlaying(State.NONE)

        private val idPattern = Regex("""[A-Za-z0-9_-]{11}""")

        /** Reads the answer of the page script; anything unexpected counts as nothing playing. */
        fun parse(json: String): NowPlaying = try {
            val data = JSONObject(json)
            val state = when (data.optString("state")) {
                "playing" -> State.PLAYING
                "paused" -> State.PAUSED
                else -> State.NONE
            }
            if (state == State.NONE) {
                NOTHING
            } else {
                NowPlaying(
                    state = state,
                    title = data.optString("title"),
                    author = data.optString("author"),
                    videoId = data.optString("id").takeIf { idPattern.matches(it) }.orEmpty(),
                    durationMs = millis(data.optDouble("duration")),
                    positionMs = millis(data.optDouble("position"))
                )
            }
        } catch (e: JSONException) {
            NOTHING
        }

        private fun millis(seconds: Double): Long =
            if (seconds.isFinite() && seconds > 0) (seconds * 1000).toLong() else 0
    }
}
