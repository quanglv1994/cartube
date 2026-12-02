package com.cartube.app

/** Builds the browser identity sent to YouTube. */
object UserAgents {
    private val chromeVersion = Regex("""Chrome/([\d.]+)""")

    /**
     * Desktop mode presents Chrome on a computer, which gives YouTube's full layout.
     * Tablet mode presents an Android tablet running Chrome, which gives a wider layout.
     * Otherwise the phone's own identity is used without the web view marker.
     */
    fun build(deviceDefault: String, tablet: Boolean, desktop: Boolean = false): String {
        val plain = deviceDefault.replace("; wv)", ")").replace("Version/4.0 ", "")
        if (!tablet && !desktop) return plain
        val version = chromeVersion.find(deviceDefault)?.groupValues?.get(1) ?: return plain
        val system = if (desktop) "X11; Linux x86_64" else "Linux; Android 15; SM-X710"
        return "Mozilla/5.0 ($system) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/$version Safari/537.36"
    }
}
