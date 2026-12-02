package com.cartube.app

import android.content.ClipboardManager
import android.content.Context
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat

/**
 * The main car screen. The web page and the app's buttons are drawn on the surface behind the
 * template; the template itself only keeps the one button Android Auto requires.
 */
class PlayerScreen(carContext: CarContext, private val browser: YouTubeBrowser) :
    Screen(carContext), SurfaceRenderer.CarActions {

    /** Shows or hides the app's button bar. */
    var onToggleControls: () -> Unit = {}

    init {
        CarToast.makeText(carContext, R.string.parked_warning, CarToast.LENGTH_LONG).show()
    }

    override fun onGetTemplate(): Template {
        val template = NavigationTemplate.Builder().setActionStrip(
            ActionStrip.Builder()
                .addAction(button(R.drawable.ic_show) { onToggleControls() })
                .build()
        )
        if (carContext.carAppApiLevel >= 2) {
            // Without the PAN action the host does not deliver touch gestures to the app.
            template.setMapActionStrip(
                ActionStrip.Builder()
                    .addAction(Action.Builder(Action.PAN).setIcon(icon(R.drawable.ic_pan)).build())
                    .build()
            )
        }
        return template.build()
    }

    override fun openSearch() {
        if (screenManager.top === this) screenManager.push(SearchScreen(carContext, browser))
    }

    override fun openLibrary() {
        if (screenManager.top === this) screenManager.push(LibraryScreen(carContext, browser))
    }

    override fun openTextEntry(field: TextField) {
        if (screenManager.top === this) {
            screenManager.push(TextEntryScreen(carContext, browser, field))
        }
    }

    /**
     * Android 10 and later only let a focused app read the clipboard, so this can come back
     * empty. In that case the driver is told to use the Share button instead.
     */
    override fun pasteLink() {
        val clipboard = carContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(carContext)
            ?.toString()
        val url = text?.let { YouTubeUrls.fromText(it) }
        if (url != null) {
            browser.load(url)
        } else {
            CarToast.makeText(carContext, R.string.clipboard_empty, CarToast.LENGTH_LONG).show()
        }
    }

    private fun icon(resId: Int): CarIcon =
        CarIcon.Builder(IconCompat.createWithResource(carContext, resId)).build()

    private fun button(resId: Int, onClick: () -> Unit): Action =
        Action.Builder().setIcon(icon(resId)).setOnClickListener { onClick() }.build()
}
