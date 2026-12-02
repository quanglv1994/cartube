package com.cartube.app

/** A rectangle in car surface pixels. Plain Kotlin so it can be unit tested on the PC. */
data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top

    /** Converts a surface point to the page's own coordinates, or null if it is outside. */
    fun toLocal(x: Float, y: Float): Point? =
        if (x < left || y < top || x >= right || y >= bottom) null else Point(x - left, y - top)

    companion object {
        /**
         * Where to draw the page. It covers the whole surface, under the host's floating
         * buttons. Only in split screen, where the host shows less than three quarters of the
         * width, is the page limited to the [visible] part.
         */
        fun forPage(surfaceWidth: Int, surfaceHeight: Int, visible: Area?): Area {
            val full = Area(0, 0, surfaceWidth, surfaceHeight)
            if (visible == null) return full
            val clipped = within(surfaceWidth, surfaceHeight, visible)
            return if (clipped.width * 4 < surfaceWidth * 3) clipped else full
        }

        /** Clips [requested] to the surface; falls back to the whole surface if unusable. */
        fun within(surfaceWidth: Int, surfaceHeight: Int, requested: Area?): Area {
            val full = Area(0, 0, surfaceWidth, surfaceHeight)
            if (requested == null) return full
            val clipped = Area(
                requested.left.coerceIn(0, surfaceWidth),
                requested.top.coerceIn(0, surfaceHeight),
                requested.right.coerceIn(0, surfaceWidth),
                requested.bottom.coerceIn(0, surfaceHeight)
            )
            return if (clipped.width > 0 && clipped.height > 0) clipped else full
        }
    }
}

data class Point(val x: Float, val y: Float)

enum class Phase { DOWN, MOVE, UP }

data class Step(val phase: Phase, val x: Float, val y: Float)

/**
 * Turns the car's relative scroll distances into one continuous finger drag.
 * The drag starts in the middle of the page and restarts there when it reaches an edge.
 */
class DragPlanner {
    private var position: Point? = null

    val active: Boolean get() = position != null

    /** Distances follow Android's convention: previous finger position minus current one. */
    fun move(distanceX: Float, distanceY: Float, width: Int, height: Int): List<Step> {
        if (width <= 2 || height <= 2) return emptyList()
        val steps = mutableListOf<Step>()
        val center = Point(width / 2f, height / 2f)
        var from = position ?: center.also { steps += Step(Phase.DOWN, it.x, it.y) }
        var x = from.x - distanceX
        var y = from.y - distanceY

        if (x < 1f || y < 1f || x > width - 1f || y > height - 1f) {
            if (from != center) {
                steps += Step(Phase.UP, from.x, from.y)
                steps += Step(Phase.DOWN, center.x, center.y)
                from = center
                x = from.x - distanceX
                y = from.y - distanceY
            }
            x = x.coerceIn(1f, width - 1f)
            y = y.coerceIn(1f, height - 1f)
        }
        steps += Step(Phase.MOVE, x, y)
        position = Point(x, y)
        return steps
    }

    fun end(): Step? {
        val last = position ?: return null
        position = null
        return Step(Phase.UP, last.x, last.y)
    }
}
