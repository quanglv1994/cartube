package com.cartube.app

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import kotlin.concurrent.thread

/** The part of the phone screen that connects or disconnects the Google account. */
class GoogleSection(private val activity: Activity) {

    private val status = TextView(activity).apply { textSize = 15f }
    private val button = Button(activity)
    private val client = Identity.getAuthorizationClient(activity)

    fun addTo(list: LinearLayout) {
        list.addView(TextView(activity).apply {
            setText(R.string.account_title)
            textSize = 18f
            setPadding(0, 24, 0, 8)
        })
        list.addView(status)
        list.addView(button)
        button.setOnClickListener {
            if (GoogleAccount.isConnected(activity)) disconnect() else connect()
        }
        refresh(null)
    }

    fun onResult(requestCode: Int, data: Intent?) {
        if (requestCode != REQUEST) return
        try {
            finish(client.getAuthorizationResultFromIntent(data))
        } catch (e: ApiException) {
            refresh(activity.getString(R.string.account_failed, e.statusCode))
        }
    }

    private fun connect() {
        authorize { result ->
            val consent = result.pendingIntent
            if (!result.hasResolution() || consent == null) {
                finish(result)
                return@authorize
            }
            try {
                activity.startIntentSenderForResult(
                    consent.intentSender, REQUEST, null, 0, 0, 0
                )
            } catch (e: IntentSender.SendIntentException) {
                refresh(activity.getString(R.string.account_failed, 0))
            }
        }
    }

    private fun disconnect() {
        authorize { result ->
            val token = result.accessToken
            thread {
                val revoked = token != null && GoogleAccount.revoke(token)
                Handler(Looper.getMainLooper()).post {
                    GoogleAccount.setConnected(activity, false)
                    refresh(
                        if (revoked) null else activity.getString(R.string.account_revoke_by_hand)
                    )
                }
            }
        }
    }

    private fun authorize(done: (AuthorizationResult) -> Unit) {
        client.authorize(GoogleAccount.request())
            .addOnSuccessListener { done(it) }
            .addOnFailureListener {
                val code = (it as? ApiException)?.statusCode ?: 0
                refresh(activity.getString(R.string.account_failed, code))
            }
    }

    private fun finish(result: AuthorizationResult) {
        // The person can untick the permission, so check that it was really granted.
        val granted = result.accessToken != null && YouTubeLibrary.SCOPE in result.grantedScopes
        GoogleAccount.setConnected(activity, granted)
        refresh(if (granted) null else activity.getString(R.string.account_not_granted))
    }

    private fun refresh(message: String?) {
        val connected = GoogleAccount.isConnected(activity)
        status.text = message ?: activity.getString(
            if (connected) R.string.account_connected else R.string.account_not_connected
        )
        button.setText(if (connected) R.string.account_disconnect else R.string.account_connect)
    }

    private companion object {
        const val REQUEST = 41
    }
}
