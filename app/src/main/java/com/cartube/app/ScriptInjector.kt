package com.cartube.app

import android.content.Context
import android.webkit.WebView
import org.json.JSONObject
import java.net.URI

/** Adds the scripts in assets/scripts to YouTube pages. Each script guards against re-running. */
class ScriptInjector(private val context: Context, private val settings: Settings) {

    private val cache = mutableMapOf<String, String>()

    fun inject(view: WebView, url: String) {
        if (!isYouTubePage(url)) return
        val names = buildList {
            add("keepalive.js")
            add("quality.js")
            if (settings.adBlock) add("adblock.js")
            if (settings.sponsorBlock) add("sponsorblock.js")
            add(if (settings.desktopMode) "desktop.js" else "mobile.js")
            // The computer layout is shown as YouTube made it.
            if (!settings.desktopMode && settings.fillScreen) add("fillscreen.js")
        }
        names.forEach { view.evaluateJavascript(load(it), null) }
    }

    fun load(name: String): String = cache.getOrPut(name) {
        context.assets.open("scripts/$name").bufferedReader().use { it.readText() }
    }

    companion object {
        fun isYouTubePage(url: String): Boolean {
            val host = runCatching { URI(url).host }.getOrNull()?.lowercase() ?: return false
            return host == "youtube.com" || host.endsWith(".youtube.com")
        }

        /**
         * Puts [text] into the remembered box and tells the page it changed. Nothing happens
         * if the page has moved to another site since the box was focused.
         */
        fun fillCall(origin: String, text: String): String =
            "(function(origin,text){if(location.origin!==origin)return;" +
                "var e=document.querySelector('[data-cartube-field]');if(!e)return;" +
                "var proto=e.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype" +
                ":HTMLInputElement.prototype;" +
                "Object.getOwnPropertyDescriptor(proto,'value').set.call(e,text);" +
                "e.dispatchEvent(new Event('input',{bubbles:true}));" +
                "e.dispatchEvent(new Event('change',{bubbles:true}));" +
                "})(${JSONObject.quote(origin)},${JSONObject.quote(text)})"

        /** [videoId] must already be validated by [YouTubeUrls.videoId]. */
        fun segmentsCall(videoId: String, segments: List<Segment>): String {
            val list = segments.joinToString(",") { "[${it.start},${it.end}]" }
            return "window.__cartubeSponsor && window.__cartubeSponsor.set('$videoId',[$list])"
        }
    }
}
