package com.cartube.app

import org.json.JSONException
import org.json.JSONObject

/**
 * A text box the page has focused. [origin] is the site it belongs to, so that typed text,
 * a password above all, is never written into a different site.
 */
data class TextField(val kind: Kind, val origin: String) {
    enum class Kind { SEARCH, EMAIL, PASSWORD, TEXT }

    companion object {
        /** Reads the answer of the page script; null means no text box that needs typing. */
        fun parse(json: String): TextField? = try {
            val data = JSONObject(json)
            val kind = Kind.entries.firstOrNull { it.name.lowercase() == data.optString("kind") }
            val origin = data.optString("origin")
            if (kind != null && origin.startsWith("https://")) TextField(kind, origin) else null
        } catch (e: JSONException) {
            null
        }
    }
}
