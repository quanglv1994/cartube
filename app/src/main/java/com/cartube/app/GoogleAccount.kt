package com.cartube.app

import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.common.api.Scope
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Access to the YouTube lists, granted through Google's own sign-in on the phone. Google Play
 * services keeps the grant; the app stores no password and no token, only whether the person
 * connected. The web page that plays videos stays signed out.
 */
object GoogleAccount {

    fun request(): AuthorizationRequest = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(YouTubeLibrary.SCOPE)))
        .build()

    fun isConnected(context: Context): Boolean = prefs(context).getBoolean(KEY, false)

    fun setConnected(context: Context, connected: Boolean) =
        prefs(context).edit().putBoolean(KEY, connected).apply()

    /** Withdraws the grant at Google. Call off the main thread. */
    fun revoke(token: String): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL("https://oauth2.googleapis.com/revoke").openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 8000
            connection.readTimeout = 8000
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use {
                it.write(("token=" + URLEncoder.encode(token, "UTF-8")).toByteArray())
            }
            connection.responseCode == 200
        } catch (e: IOException) {
            false
        } finally {
            connection?.disconnect()
        }
    }

    // A separate file, so connecting does not reload the car page like a display setting would.
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("account", Context.MODE_PRIVATE)

    private const val KEY = "connected"
}
