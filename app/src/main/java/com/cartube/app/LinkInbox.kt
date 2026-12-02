package com.cartube.app

/**
 * Passes links shared on the phone to the car screen. A link shared before the car session
 * exists is kept until it starts. Use from the main thread only.
 */
object LinkInbox {
    private var listener: ((String) -> Unit)? = null
    private var pending: String? = null

    /** Returns true if the car screen took the link now, false if it was queued. */
    fun send(url: String): Boolean {
        val current = listener
        if (current == null) {
            pending = url
            return false
        }
        current(url)
        return true
    }

    fun attach(newListener: (String) -> Unit) {
        listener = newListener
        pending?.let(newListener)
        pending = null
    }

    fun detach(oldListener: (String) -> Unit) {
        if (listener === oldListener) listener = null
    }
}
