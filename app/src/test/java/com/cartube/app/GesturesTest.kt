package com.cartube.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GesturesTest {

    private val area = Area(100, 50, 900, 450)

    @Test
    fun surfacePointBecomesPagePoint() {
        assertEquals(Point(20f, 30f), area.toLocal(120f, 80f))
        assertEquals(Point(0f, 0f), area.toLocal(100f, 50f))
    }

    @Test
    fun pointOutsideTheAreaIsIgnored() {
        assertNull(area.toLocal(99f, 80f))
        assertNull(area.toLocal(120f, 49f))
        assertNull(area.toLocal(900f, 80f))
        assertNull(area.toLocal(120f, 450f))
    }

    @Test
    fun requestedAreaIsClippedToTheSurface() {
        assertEquals(Area(0, 0, 800, 480), Area.within(800, 480, Area(-10, -5, 900, 500)))
        assertEquals(Area(0, 0, 800, 480), Area.within(800, 480, null))
        assertEquals(Area(0, 0, 800, 480), Area.within(800, 480, Area(900, 0, 950, 100)))
    }

    @Test
    fun pageCoversTheScreenWhileTheButtonsShowOrHide() {
        val full = Area(0, 0, 800, 400)
        assertEquals(full, Area.forPage(800, 400, null))
        assertEquals(full, Area.forPage(800, 400, Area(12, 12, 788, 388)))
        assertEquals(full, Area.forPage(800, 400, Area(12, 88, 712, 388)))
    }

    @Test
    fun pageStaysInItsPaneInSplitScreen() {
        val pane = Area(22, 34, 464, 376)
        assertEquals(pane, Area.forPage(800, 400, pane))
    }

    @Test
    fun firstScrollPressesInTheMiddleThenMovesWithTheFinger() {
        val steps = DragPlanner().move(10f, 20f, 800, 400)
        assertEquals(
            listOf(Step(Phase.DOWN, 400f, 200f), Step(Phase.MOVE, 390f, 180f)),
            steps
        )
    }

    @Test
    fun laterScrollsContinueTheSameDrag() {
        val planner = DragPlanner()
        planner.move(0f, 20f, 800, 400)
        assertEquals(listOf(Step(Phase.MOVE, 400f, 160f)), planner.move(0f, 20f, 800, 400))
    }

    @Test
    fun dragRestartsInTheMiddleWhenItReachesAnEdge() {
        val planner = DragPlanner()
        planner.move(0f, 150f, 800, 400)
        assertEquals(
            listOf(
                Step(Phase.UP, 400f, 50f),
                Step(Phase.DOWN, 400f, 200f),
                Step(Phase.MOVE, 400f, 100f)
            ),
            planner.move(0f, 100f, 800, 400)
        )
    }

    @Test
    fun oversizedScrollStaysInsideThePage() {
        val steps = DragPlanner().move(0f, 5000f, 800, 400)
        assertEquals(Step(Phase.MOVE, 400f, 1f), steps.last())
    }

    @Test
    fun endLiftsTheFingerOnce() {
        val planner = DragPlanner()
        planner.move(0f, 20f, 800, 400)
        assertTrue(planner.active)
        assertEquals(Step(Phase.UP, 400f, 180f), planner.end())
        assertFalse(planner.active)
        assertNull(planner.end())
    }
}
