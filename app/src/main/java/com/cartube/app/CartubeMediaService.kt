package com.cartube.app

import android.media.browse.MediaBrowser
import android.media.session.MediaSession
import android.os.Bundle
import android.os.Process
import android.service.media.MediaBrowserService

/** The one media session of the app, shared by the car screen and the media service. */
object MediaHub {
    private var session: MediaSession? = null

    fun session(context: android.content.Context): MediaSession =
        session ?: MediaSession(context.applicationContext, "Cartube").also { session = it }
}

/**
 * Makes Android Auto treat Cartube as a media app too, so that its media card (next to a map)
 * can show the video's title and play and pause it. It offers nothing to browse.
 */
class CartubeMediaService : MediaBrowserService() {

    override fun onCreate() {
        super.onCreate()
        sessionToken = MediaHub.session(this).sessionToken
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        // Only the car, the system and this app may control playback.
        val genuine = packageManager.getPackagesForUid(clientUid)?.contains(clientPackageName) == true
        val allowed = clientUid == Process.myUid() || clientUid == Process.SYSTEM_UID ||
            (genuine && clientPackageName in TRUSTED)
        return if (allowed) BrowserRoot(ROOT, null) else null
    }

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowser.MediaItem>>) {
        result.sendResult(mutableListOf())
    }

    private companion object {
        const val ROOT = "root"
        val TRUSTED = setOf(
            "com.google.android.projection.gearhead",
            "com.android.systemui",
            "com.android.bluetooth"
        )
    }
}
