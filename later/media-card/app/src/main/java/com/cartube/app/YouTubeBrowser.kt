package com.cartube.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.util.concurrent.Executors

enum class TextField { NONE, SEARCH, LOGIN }

/**
 * Owns the single web view of a car session. The view outlives the car surface, so the video
 * keeps going while another app is on the car screen. Use from the main thread only.
 */
class YouTubeBrowser(private val appContext: Context) {

    var view: WebView? = null
        private set

    /** Where touches go: the full screen video when one is showing, else the page. */
    val touchTarget: View? get() = fullscreen ?: view

    private val settings = Settings(appContext)
    private val scripts = ScriptInjector(appContext, settings)
    private val handler = Handler(Looper.getMainLooper())
    private val network = Executors.newSingleThreadExecutor()
    private var wrapper: MutableContextWrapper? = null
    private var container: FrameLayout? = null
    private var fullscreen: View? = null
    private var pendingUrl: String? = null
    private var segmentsFor: String? = null
    private var segments: List<Segment> = emptyList()
    private var released = false

    private val settingsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            // A new video quality applies to the playing video; the rest needs a reload.
            if (key == Settings.QUALITY_KEY) pushQuality() else applySettings()
        }

    init {
        settings.register(settingsListener)
    }

    fun attach(displayContext: Context, parent: FrameLayout) {
        if (released) return
        container = parent
        val web = view ?: create(displayContext)
        wrapper?.baseContext = displayContext
        (web.parent as? ViewGroup)?.removeView(web)
        parent.addView(web, matchParent())
    }

    fun detach() {
        exitFullscreen()
        view?.let { (it.parent as? ViewGroup)?.removeView(it) }
        container = null
    }

    /** Throws the web view away. The next [attach] makes a new one at the same address. */
    fun discardView() {
        val old = view ?: return
        exitFullscreen()
        pendingUrl = old.url
        (old.parent as? ViewGroup)?.removeView(old)
        old.destroy()
        view = null
    }

    fun load(url: String) {
        exitFullscreen()
        val web = view
        if (web == null) pendingUrl = url else web.loadUrl(url)
    }

    fun goHome() = load(YouTubeUrls.HOME)

    fun goBack() {
        if (fullscreen != null) {
            exitFullscreen()
            return
        }
        view?.takeIf { it.canGoBack() }?.goBack()
    }

    fun play() = runOnVideo("v.play()")

    fun pause() = runOnVideo("v.pause()")

    fun togglePlayback() = runOnVideo("v.paused ? v.play() : v.pause()")

    var quality: Quality
        get() = settings.quality
        set(value) {
            settings.quality = value
        }

    /**
     * Reports what kind of text field the page is focused on, and takes the focus away so the
     * web view does not wait for a keyboard it cannot get on the car display.
     */
    fun takeTextFocus(result: (TextField) -> Unit) {
        view?.evaluateJavascript(
            "(function(){var e=document.activeElement;" +
                "if(!e||e.tagName!=='INPUT')return 'none';" +
                "var t=(e.type||'text').toLowerCase();" +
                "if(t==='password'||t==='email'){e.blur();return 'login';}" +
                "if(t==='text'||t==='search'){e.blur();return 'search';}" +
                "return 'none';})()"
        ) {
            result(
                when (it.trim('"')) {
                    "search" -> TextField.SEARCH
                    "login" -> TextField.LOGIN
                    else -> TextField.NONE
                }
            )
        }
    }

    fun nextVideo() {
        view?.evaluateJavascript(
            "(function(){var p=document.getElementById('movie_player');" +
                "if(p&&p.nextVideo){p.nextVideo();}})()",
            null
        )
    }

    /** Reports what the page's video is doing. */
    fun nowPlaying(result: (NowPlaying) -> Unit) {
        val web = view ?: return result(NowPlaying.NOTHING)
        web.evaluateJavascript(
            "(function(){var v=document.querySelector('video');" +
                "if(!v||!v.currentSrc)return {state:'none'};" +
                "var p=document.getElementById('movie_player');" +
                "var d=(p&&p.getVideoData&&p.getVideoData())||{};" +
                "return {state:v.paused?'paused':'playing'," +
                "title:d.title||document.title.replace(/ - YouTube$/,'')," +
                "author:d.author||'',id:d.video_id||''," +
                "duration:v.duration,position:v.currentTime};})()"
        ) { result(NowPlaying.parse(it)) }
    }

    fun release() {
        if (released) return
        released = true
        settings.unregister(settingsListener)
        detach()
        view?.destroy()
        view = null
        network.shutdownNow()
        handler.removeCallbacksAndMessages(null)
    }

    private fun pushQuality() {
        view?.evaluateJavascript(
            "window.__cartubeQuality && window.__cartubeQuality.set('${settings.quality.level}')",
            null
        )
    }

    private fun runOnVideo(action: String) {
        view?.evaluateJavascript(
            "(function(){var v=document.querySelector('video');if(v){$action;}})()",
            null
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun create(displayContext: Context): WebView {
        val context = MutableContextWrapper(displayContext)
        wrapper = context
        val web = WebView(context)
        web.setBackgroundColor(Color.BLACK)
        web.keepScreenOn = true
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            builtInZoomControls = true
            displayZoomControls = false
            allowFileAccess = false
            allowContentAccess = false
            userAgentString = userAgent()
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.webViewClient = Client()
        web.webChromeClient = Chrome()
        view = web
        web.loadUrl(pendingUrl ?: YouTubeUrls.HOME)
        pendingUrl = null
        return web
    }

    private fun userAgent(): String = UserAgents.build(
        WebSettings.getDefaultUserAgent(appContext),
        settings.tabletMode
    )

    private fun applySettings() {
        val web = view ?: return
        web.settings.userAgentString = userAgent()
        segmentsFor = null
        segments = emptyList()
        web.reload()
    }

    private fun requestSegments(url: String) {
        val videoId = YouTubeUrls.videoId(url) ?: return
        if (!settings.sponsorBlock || videoId == segmentsFor) return
        segmentsFor = videoId
        segments = emptyList()
        network.execute {
            val found = SponsorBlockClient.fetch(videoId)
            handler.post {
                if (released || segmentsFor != videoId) return@post
                if (found == null) {
                    segmentsFor = null // network error: try again on the next visit
                } else {
                    segments = found
                    pushSegments()
                }
            }
        }
    }

    private fun pushSegments() {
        val videoId = segmentsFor ?: return
        view?.evaluateJavascript(ScriptInjector.segmentsCall(videoId, segments), null)
    }

    private fun exitFullscreen() {
        val current = fullscreen ?: return
        fullscreen = null
        (current.parent as? ViewGroup)?.removeView(current)
        view?.visibility = View.VISIBLE
        view?.evaluateJavascript("document.exitFullscreen && document.exitFullscreen()", null)
    }

    private fun matchParent() = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    )

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            // Stay inside the web view and ignore app links such as intent:// or vnd.youtube:
            return request.url.scheme != "https" && request.url.scheme != "http"
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            // YouTube changes video without a page load, so watch the address instead.
            requestSegments(url)
        }

        override fun onPageFinished(view: WebView, url: String) {
            scripts.inject(view, url)
            pushSegments()
            pushQuality()
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            // Replace a crashed web view instead of letting Android kill the app.
            val parent = container
            val displayContext = wrapper?.baseContext ?: appContext
            discardView()
            if (parent != null) attach(displayContext, parent)
            return true
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onShowCustomView(custom: View, callback: CustomViewCallback) {
            val parent = container
            if (parent == null || fullscreen != null) {
                callback.onCustomViewHidden()
                return
            }
            fullscreen = custom
            view?.visibility = View.INVISIBLE
            parent.addView(custom, matchParent())
        }

        override fun onHideCustomView() = exitFullscreen()
    }
}
