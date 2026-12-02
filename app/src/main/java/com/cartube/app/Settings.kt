package com.cartube.app

import android.content.Context
import android.content.SharedPreferences

class Settings(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("cartube", Context.MODE_PRIVATE)

    var adBlock: Boolean
        get() = prefs.getBoolean("adblock", true)
        set(value) = prefs.edit().putBoolean("adblock", value).apply()

    var sponsorBlock: Boolean
        get() = prefs.getBoolean("sponsorblock", true)
        set(value) = prefs.edit().putBoolean("sponsorblock", value).apply()

    var fillScreen: Boolean
        get() = prefs.getBoolean("fillscreen", true)
        set(value) = prefs.edit().putBoolean("fillscreen", value).apply()

    /** Cheaper video and fewer redraws, to keep the phone cool while it drives the car screen. */
    var batterySaver: Boolean
        get() = prefs.getBoolean("saver", true)
        set(value) = prefs.edit().putBoolean("saver", value).apply()

    var desktopMode: Boolean
        get() = prefs.getBoolean("desktop", true)
        set(value) = prefs.edit().putBoolean("desktop", value).apply()

    var tabletMode: Boolean
        get() = prefs.getBoolean("tablet", true)
        set(value) = prefs.edit().putBoolean("tablet", value).apply()

    var quality: Quality
        get() = Quality.fromLevel(prefs.getString(QUALITY_KEY, null))
        set(value) = prefs.edit().putString(QUALITY_KEY, value.level).apply()

    /** The caller must keep a reference to the listener: Android holds it weakly. */
    fun register(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregister(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    companion object {
        const val QUALITY_KEY = "quality"
    }
}
