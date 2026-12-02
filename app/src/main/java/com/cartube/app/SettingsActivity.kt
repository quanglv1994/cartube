package com.cartube.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/** The phone screen: settings for how pages are shown in the car. */
class SettingsActivity : Activity() {

    private lateinit var account: GoogleSection

    @Deprecated("The platform Activity has no other way to receive the consent screen's answer.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        account.onResult(requestCode, data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = Settings(this)
        val padding = dp(20)

        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
        }
        list.addView(text(R.string.app_name, 24f))
        list.addView(text(R.string.parked_warning, 16f))

        // These two only change the mobile layout, so they are greyed out for the other one.
        val fillScreen = toggle(R.string.setting_fill_screen, settings.fillScreen) {
            settings.fillScreen = it
        }
        val tablet = toggle(R.string.setting_tablet, settings.tabletMode) { settings.tabletMode = it }
        fun showMobileOptions(mobile: Boolean) {
            fillScreen.isEnabled = mobile
            tablet.isEnabled = mobile
        }

        list.addView(text(R.string.setting_layout, 18f))
        list.addView(layoutChoice(settings.desktopMode) { desktop ->
            settings.desktopMode = desktop
            showMobileOptions(!desktop)
        })
        list.addView(fillScreen)
        list.addView(tablet)
        showMobileOptions(!settings.desktopMode)

        list.addView(toggle(R.string.setting_saver, settings.batterySaver) {
            settings.batterySaver = it
        })
        list.addView(toggle(R.string.setting_adblock, settings.adBlock) { settings.adBlock = it })
        list.addView(toggle(R.string.setting_sponsorblock, settings.sponsorBlock) {
            settings.sponsorBlock = it
        })
        account = GoogleSection(this)
        account.addTo(list)
        list.addView(text(R.string.settings_help, 14f))

        val scroll = ScrollView(this).apply { addView(list) }
        // Android 15 draws apps behind the system bars, so keep the content clear of them.
        scroll.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(scroll)
    }

    private fun layoutChoice(desktop: Boolean, onChange: (Boolean) -> Unit): RadioGroup {
        val group = RadioGroup(this)
        val computer = choice(R.string.layout_desktop)
        val mobile = choice(R.string.layout_mobile)
        group.addView(computer)
        group.addView(mobile)
        group.check(if (desktop) computer.id else mobile.id)
        group.setOnCheckedChangeListener { _, checked -> onChange(checked == computer.id) }
        return group
    }

    private fun choice(resId: Int) = RadioButton(this).apply {
        id = View.generateViewId()
        setText(resId)
        textSize = 18f
        minHeight = dp(56)
    }

    private fun text(resId: Int, size: Float) = TextView(this).apply {
        setText(resId)
        textSize = size
        setPadding(0, dp(6), 0, dp(6))
    }

    // The platform Switch avoids pulling in AppCompat for a few switches.
    @Suppress("UseSwitchCompatOrMaterialCode")
    private fun toggle(resId: Int, initial: Boolean, onChange: (Boolean) -> Unit) =
        Switch(this).apply {
            setText(resId)
            textSize = 18f
            isChecked = initial
            minHeight = dp(56)
            setOnCheckedChangeListener { _, checked -> onChange(checked) }
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
