package com.cartube.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Keeps the media session up to date so the car's media card and the steering wheel buttons
 * can show and control the page. Audio focus is left to the web view, which requests it
 * itself; a second request from the app would pause it.
 */
class PlaybackSession(context: Context, private val browser: YouTubeBrowser) {

    private val session = MediaHub.session(context)
    private val handler = Handler(Looper.getMainLooper())
    private val network = Executors.newSingleThreadExecutor()
    private var shown: NowPlaying = NowPlaying.NOTHING
    private var released = false

    private val poll = object : Runnable {
        override fun run() {
            browser.nowPlaying { if (!released) update(it) }
            browser.collectQualityPick()
            handler.postDelayed(this, POLL_MS)
        }
    }

    init {
        session.setCallback(object : MediaSession.Callback() {
            override fun onPlay() = browser.play()
            override fun onPause() = browser.pause()
            override fun onStop() = browser.pause()
            override fun onSkipToNext() = browser.nextVideo()
            override fun onSkipToPrevious() = browser.goBack()

            // A spoken search shows the results; the video is then picked on the screen.
            override fun onPlayFromSearch(query: String?, extras: Bundle?) {
                if (!query.isNullOrBlank()) browser.load(YouTubeUrls.search(query))
            }
        }, handler)
        handler.post(poll)
    }

    fun release() {
        released = true
        handler.removeCallbacksAndMessages(null)
        network.shutdownNow()
        // The session itself stays: the media service may still be holding its token.
        update(NowPlaying.NOTHING)
        session.setCallback(null)
    }

    private fun update(now: NowPlaying) {
        val newVideo = now.videoId != shown.videoId || now.title != shown.title
        shown = now
        if (newVideo) {
            publish(now, null)
            loadArtwork(now)
        }
        val code = when (now.state) {
            NowPlaying.State.PLAYING -> PlaybackState.STATE_PLAYING
            NowPlaying.State.PAUSED -> PlaybackState.STATE_PAUSED
            NowPlaying.State.NONE -> PlaybackState.STATE_NONE
        }
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_PLAY_FROM_SEARCH
                )
                .setState(code, now.positionMs, if (code == PlaybackState.STATE_PLAYING) 1f else 0f)
                .build()
        )
        session.isActive = code != PlaybackState.STATE_NONE
    }

    private fun publish(now: NowPlaying, artwork: Bitmap?) {
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, now.title.ifEmpty { "Cartube" })
            .putString(MediaMetadata.METADATA_KEY_ARTIST, now.author)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, now.durationMs)
        if (artwork != null) metadata.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
        session.setMetadata(metadata.build())
    }

    private fun loadArtwork(now: NowPlaying) {
        // The id is already validated, so it is safe inside the address.
        if (now.videoId.isEmpty()) return
        network.execute {
            val picture = download("https://i.ytimg.com/vi/${now.videoId}/mqdefault.jpg")
                ?: return@execute
            handler.post {
                if (!released && shown.videoId == now.videoId) publish(shown, picture)
            }
        }
    }

    private fun download(address: String): Bitmap? {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(address).openConnection() as HttpURLConnection
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            connection.inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (e: IOException) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private companion object {
        const val POLL_MS = 1500L
    }
}
