package io.github.ccch1mneyyy.dsh_app.pet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class PetWanderTest {
    private val area = SafeArea(1080, 2400, left = 0, top = 96, right = 0, bottom = 63)
    private val reach = FramePx(-16, -8, 128, 140)

    @Test fun walksStayWholeInsideTheMargins() {
        val margin = 22
        val bounds = PetWander.bounds(area, margin, reach)
        assertTrue(bounds.maxX > bounds.minX && bounds.maxY > bounds.minY)
        for (x in listOf(bounds.minX, (bounds.minX + bounds.maxX) / 2, bounds.maxX)) {
            for (y in listOf(bounds.minY, (bounds.minY + bounds.maxY) / 2, bounds.maxY)) {
                val rest = WindowPos(x, y)
                assertTrue(bounds.holds(rest))
                val at = PetFrames.windowAt(rest, reach)
                assertTrue("$rest", at.x >= area.left + margin)
                assertTrue("$rest", at.y >= area.top + margin)
                assertTrue("$rest", at.x + reach.width <= area.screenW - area.right - margin)
                assertTrue("$rest", at.y + reach.height <= area.screenH - area.bottom - margin)
            }
        }
        // At rest on the dock, the window keeps all of reach on screen.
        for (side in Side.values()) for (f in listOf(0f, 0.5f, 1f)) {
            val rest = EdgeSnap.position(Dock(side, f), reach, area, margin)
            assertTrue("$side@$f", bounds.holds(rest))
        }
    }

    @Test fun aWalkIsAtLeastTheMinimumAndWithinBounds() {
        val bounds = WanderBounds(100, 900, 200, 1800)
        val from = WindowPos(500, 1000)
        val random = Random(7)
        val wander = PetWander(random)
        repeat(200) {
            val to = wander.pick(from, bounds, 40, 220)!!
            assertTrue("$to in $bounds", bounds.holds(to))
            val distance = hypot((to.x - from.x).toDouble(), (to.y - from.y).toDouble())
            assertTrue("$to distance $distance", distance >= 40 - 0.5 && distance <= 220 + 1.0)
        }
    }

    @Test fun aPetBoxedInDoesNotWalk() {
        val bounds = WanderBounds(0, 20, 0, 20)
        assertNull(PetWander(Random(1)).pick(WindowPos(10, 10), bounds, 40, 200))
    }

    @Test fun waitsUseTheChatPagesCadence() {
        val random = Random(3)
        val wander = PetWander(random)
        repeat(500) {
            val wait = wander.nextWaitMs()
            assertTrue("$wait", wait in PetWander.MIN_WAIT_MS..PetWander.MAX_WAIT_MS)
        }
        repeat(100) {
            val first = wander.firstWaitMs()
            assertTrue("$first", first in PetWander.FIRST_WAIT_MIN_MS..PetWander.FIRST_WAIT_MAX_MS)
        }
    }

    @Test fun durationFollowsThePace() {
        val from = WindowPos(100, 100)
        val to = WindowPos(380, 100)
        // 280 px at 0.028 px/ms is 10 s; 0 distance still takes the minimum.
        assertEquals(10_000L, PetWander.durationMs(from, to, 0.028f))
        assertEquals(600L, PetWander.durationMs(from, from, 0.028f))
        assertEquals(from, PetWander.between(from, to, 0f))
        assertEquals(to, PetWander.between(from, to, 1f))
        assertEquals(WindowPos(240, 100), PetWander.between(from, to, 0.5f))
    }
}
