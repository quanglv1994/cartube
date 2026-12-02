package com.cartube.app

/** Video quality choices. [level] is the name YouTube's player uses. */
enum class Quality(val level: String, val label: String, val shortLabel: String) {
    AUTO("auto", "Tự động", "HD"),
    P1080("hd1080", "1080p", "1080p"),
    P720("hd720", "720p", "720p"),
    P480("large", "480p", "480p"),
    P360("medium", "360p", "360p"),
    P240("small", "240p", "240p"),
    P144("tiny", "144p", "144p");

    companion object {
        fun fromLevel(level: String?): Quality = entries.firstOrNull { it.level == level } ?: AUTO

        /**
         * A choice made in YouTube's own menu. Levels above the ones offered here are kept as
         * the highest one; anything unknown is no choice at all.
         */
        fun fromPick(level: String): Quality? = when (level) {
            "highres", "hd2880", "hd2160", "hd1440" -> P1080
            else -> entries.firstOrNull { it.level == level }
        }
    }
}
