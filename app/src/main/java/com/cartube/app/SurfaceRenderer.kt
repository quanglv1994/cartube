package com.cartube.app

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.hardware.display.VirtualDisplayConfig
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer

/**
 * Draws the web view on the car's surface: surface -> VirtualDisplay -> Presentation -> WebView.
 * All callbacks arrive on the main thread.
 */
class SurfaceRenderer(
    private val carContext: CarContext,
    private val browser: YouTubeBrowser,
    private val screen: CarActions
) : SurfaceCallback {

    /** Things only the car screen can do. */
    interface CarActions {
        fun openSearch()
        fun openLibrary()
        fun pasteLink()
        fun openTextEntry(field: TextField)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var controls: ControlBar? = null
    private val checkTextFocus = Runnable {
        browser.takeTextFocus { field ->
            if (field.kind == TextField.Kind.SEARCH) {
                screen.openSearch()
            } else {
                screen.openTextEntry(field)
            }
        }
    }

    private val diagnostics = Diagnostics(carContext)
    private val report: Runnable = object : Runnable {
        override fun run() {
            browser.videoState { diagnostics.write("${diagnostics.phoneState()} $it") }
            handler.postDelayed(this, REPORT_MS)
        }
    }

    private val barActions = object : ControlBar.Actions {
        override fun back() = browser.goBack()
        override fun home() = browser.goHome()
        override fun search() = screen.openSearch()
        override fun library() = screen.openLibrary()
        override fun paste() = screen.pasteLink()
        override fun playPause() = browser.togglePlayback()
        override fun quality() = browser.quality
        override fun chooseQuality(quality: Quality) {
            browser.quality = quality
        }
    }

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: Presentation? = null
    private var root: FrameLayout? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var surfaceDpi = 0
    private var visibleArea: Rect? = null
    private val touch = TouchBridge { browser.touchTarget }

    /**
     * The car surface comes and goes when the driver switches apps. The virtual display and the
     * web view stay put and only the surface behind them is swapped: moving the web view to
     * another display makes it keep the phone's pixel density and draw the page too small.
     */
    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        val surface = surfaceContainer.surface ?: return
        val width = surfaceContainer.width
        val height = surfaceContainer.height
        val dpi = surfaceContainer.dpi
        if (width <= 0 || height <= 0 || dpi <= 0) return

        if (virtualDisplay != null && (width != surfaceWidth || height != surfaceHeight || dpi != surfaceDpi)) {
            // A differently sized screen needs a new display, and therefore a new web view.
            release()
            browser.discardView()
        }
        surfaceWidth = width
        surfaceHeight = height
        surfaceDpi = dpi

        val display = virtualDisplay?.also { it.surface = surface } ?: createDisplay(surface) ?: return
        virtualDisplay = display
        if (presentation?.isShowing != true) show(display)
        applyArea()
        diagnostics.write("car screen ${width}x$height dpi=$dpi")
        handler.removeCallbacks(report)
        handler.postDelayed(report, REPORT_MS)
    }

    private fun createDisplay(surface: Surface): VirtualDisplay? {
        val displays = carContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val config = VirtualDisplayConfig.Builder("cartube", surfaceWidth, surfaceHeight, surfaceDpi)
            .setSurface(surface)
            .setFlags(
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
            )
        // Redrawing half as often saves work; the video itself is also held to 30 a second.
        if (Settings(carContext).batterySaver) config.setRequestedRefreshRate(SAVER_FRAME_RATE)
        return displays.createVirtualDisplay(config.build())
    }

    private fun show(display: VirtualDisplay) {
        presentation?.dismiss()
        try {
            val window = object : Presentation(carContext, display.display) {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    this.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val container = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }
                    root = container
                    setContentView(container)
                    // The first web view of a cold start takes seconds to create. Doing it a
                    // moment later lets the car get its answer first, instead of showing
                    // "not responding".
                    handler.postDelayed({ if (root === container) fill(context, container) }, FILL_DELAY_MS)
                }
            }
            presentation = window
            window.show()
        } catch (e: WindowManager.InvalidDisplayException) {
            Log.e(TAG, "Car display disappeared before it could be used", e)
            release()
        }
    }

    private fun fill(context: Context, container: FrameLayout) {
        browser.attach(context, container)
        controls = ControlBar(context, barActions).also { container.addView(it) }
        applyArea()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        this.visibleArea = Rect(visibleArea)
        applyArea()
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        touch.cancel()
        virtualDisplay?.surface = null
        diagnostics.write("car screen hidden")
    }

    override fun onClick(x: Float, y: Float) {
        if (controls?.handleTap(x, y) == true) return
        // Any other tap goes to the page only: the bar opens from the host's eye button, so
        // that it never covers the page unasked.
        touch.click(x, y)
        handler.removeCallbacks(checkTextFocus)
        handler.postDelayed(checkTextFocus, FOCUS_DELAY_MS)
    }

    fun toggleControls() {
        controls?.toggle()
    }

    override fun onScroll(distanceX: Float, distanceY: Float) = touch.scroll(distanceX, distanceY)

    override fun onFling(velocityX: Float, velocityY: Float) = touch.fling(velocityX, velocityY)

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) = touch.scale(scaleFactor)

    /** Releases the display when the car session ends. */
    fun release() {
        touch.cancel()
        handler.removeCallbacks(checkTextFocus)
        handler.removeCallbacks(report)
        controls?.hide()
        controls = null
        browser.detach()
        presentation?.dismiss()
        presentation = null
        root = null
        virtualDisplay?.release()
        virtualDisplay = null
    }

    /** The page fills the whole screen; the host's buttons float on top of it. */
    private fun applyArea() {
        if (surfaceWidth == 0) return
        val visible = visibleArea?.takeIf { !it.isEmpty }
        val area = Area.forPage(
            surfaceWidth,
            surfaceHeight,
            visible?.let { Area(it.left, it.top, it.right, it.bottom) }
        )
        touch.area = area
        val container = root ?: return
        container.setPadding(area.left, area.top, surfaceWidth - area.right, surfaceHeight - area.bottom)
    }

    private companion object {
        const val TAG = "CartubeSurface"
        const val FOCUS_DELAY_MS = 600L
        const val FILL_DELAY_MS = 250L
        const val REPORT_MS = 15_000L
        const val SAVER_FRAME_RATE = 30f
    }
}
