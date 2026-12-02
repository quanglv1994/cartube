package com.cartube.app

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template

/**
 * The car keyboard for a text box on the page, such as the sign-in form. The typed text goes
 * into the box and nowhere else; the page's own button is then tapped to continue. Android
 * Auto offers no hidden password keyboard, so passwords are readable while typing.
 */
class TextEntryScreen(
    carContext: CarContext,
    private val browser: YouTubeBrowser,
    private val field: TextField
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val callback = object : SearchTemplate.SearchCallback {
            override fun onSearchSubmitted(searchText: String) {
                browser.fill(field, searchText)
                screenManager.pop()
            }
        }
        val hint = when (field.kind) {
            TextField.Kind.EMAIL -> R.string.hint_email
            TextField.Kind.PASSWORD -> R.string.hint_password
            else -> R.string.hint_text
        }
        return SearchTemplate.Builder(callback)
            .setHeaderAction(Action.BACK)
            .setSearchHint(carContext.getString(hint))
            .setShowKeyboardByDefault(true)
            .build()
    }
}
