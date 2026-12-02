package com.cartube.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The app's own buttons, drawn in the middle of the car screen over the page. Android Auto
 * places its buttons in fixed corners, so these are ordinary views on the car display; taps
 * reach them through [handleTap]. The bar hides itself after a few seconds without a tap.
 */
@SuppressLint("ViewConstructor")
class ControlBar(context: Context, private val actions: Actions) : LinearLayout(context) {

    interface Actions {
        fun back()
        fun home()
        fun search()
        fun library()
        fun paste()
        fun playPause()
        fun quality(): Quality
        fun chooseQuality(quality: Quality)
    }

    private val handler = Handler(Looper.getMainLooper())
    private val hideLater = Runnable { hide() }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(8), dp(8), dp(8))
        background = rounded(Color.argb(190, 20, 20, 20), dp(40))
        layoutParams = FrameLayout.LayoutParams(
            LayoutParams.WRAP_CONTENT,
            LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        visibility = View.GONE
    }

    val shown: Boolean get() = visibility == View.VISIBLE

    fun show() {
        if (!shown) showButtons()
        visibility = View.VISIBLE
        bringToFront()
        restartTimer()
    }

    fun hide() {
        handler.removeCallbacks(hideLater)
        visibility = View.GONE
    }

    fun toggle() = if (shown) hide() else show()

    /** [x] and [y] are positions in the parent view. Returns true if the bar used the tap. */
    fun handleTap(x: Float, y: Float): Boolean {
        if (!shown || x < left || x >= right || y < top || y >= bottom) return false
        restartTimer()
        val hit = Rect()
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            child.getHitRect(hit)
            if (hit.contains((x - left).toInt(), (y - top).toInt())) {
                child.performClick()
                break
            }
        }
        return true
    }

    private fun restartTimer() {
        handler.removeCallbacks(hideLater)
        handler.postDelayed(hideLater, HIDE_AFTER_MS)
    }

    private fun showButtons() {
        removeAllViews()
        val count = 8
        addIcon(R.drawable.ic_back, R.string.button_back, count) { actions.back() }
        addIcon(R.drawable.ic_home, R.string.button_home, count) { actions.home() }
        addIcon(R.drawable.ic_search, R.string.button_search, count) {
            hide()
            actions.search()
        }
        addIcon(R.drawable.ic_library, R.string.button_library, count) {
            hide()
            actions.library()
        }
        addIcon(R.drawable.ic_play_pause, R.string.button_play_pause, count) { actions.playPause() }
        addText(actions.quality().shortLabel, buttonSize(count), false) { showQualities() }
        addIcon(R.drawable.ic_paste, R.string.button_paste, count) { actions.paste() }
        addIcon(R.drawable.ic_hide, R.string.button_hide, count) { hide() }
    }

    private fun showQualities() {
        removeAllViews()
        val count = Quality.entries.size + 1
        addIcon(R.drawable.ic_back, R.string.button_back, count) { showButtons() }
        Quality.entries.forEach { option ->
            addText(option.label, buttonSize(count), option == actions.quality()) {
                actions.chooseQuality(option)
                showButtons()
            }
        }
    }

    /** Buttons shrink when needed so the bar also fits the narrow split screen pane. */
    private fun buttonSize(count: Int): Int {
        val parentView = parent as? View ?: return dp(MAX_BUTTON_DP)
        val room = parentView.width - parentView.paddingLeft - parentView.paddingRight - dp(16)
        return if (room <= 0) dp(MAX_BUTTON_DP) else minOf(dp(MAX_BUTTON_DP), room / count)
    }

    private fun addIcon(icon: Int, description: Int, count: Int, onClick: () -> Unit) {
        val size = buttonSize(count)
        val button = ImageView(context).apply {
            setImageResource(icon)
            contentDescription = context.getString(description)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(size / 4, size / 4, size / 4, size / 4)
            setOnClickListener { onClick() }
        }
        addView(button, LayoutParams(size, size))
    }

    private fun addText(label: String, size: Int, selected: Boolean, onClick: () -> Unit) {
        val button = TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            maxLines = 1
            textSize = if (size < dp(MAX_BUTTON_DP)) 12f else 15f
            setTextColor(Color.WHITE)
            if (selected) background = rounded(Color.rgb(211, 47, 47), size / 2)
            setOnClickListener { onClick() }
        }
        addView(button, LayoutParams(size, size))
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val HIDE_AFTER_MS = 3000L
        const val MAX_BUTTON_DP = 72
    }
}
