package com.cartube.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/** Receives "Share" from the YouTube app. It shows only a short message and closes. */
class ShareReceiverActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent
            ?.takeIf { it.action == Intent.ACTION_SEND }
            ?.getCharSequenceExtra(Intent.EXTRA_TEXT)
            ?.let { YouTubeUrls.fromText(it.toString()) }
        val message = when {
            url == null -> R.string.share_invalid
            LinkInbox.send(url) -> R.string.share_sent
            else -> R.string.share_queued
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        finish()
    }
}
