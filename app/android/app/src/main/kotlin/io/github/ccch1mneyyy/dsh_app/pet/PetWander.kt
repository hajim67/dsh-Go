package io.github.ccch1mneyyy.dsh_app.pet

import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.random.Random

/** Where the rest frame's top-left may be while the pet walks on its own: a rectangle on screen. */
data class WanderBounds(val minX: Int, val maxX: Int, val minY: Int, val maxY: Int) {
    fun clamp(p: WindowPos): WindowPos = WindowPos(p.x.coerceIn(minX, maxX), p.y.coerceIn(minY, maxY))

    fun holds(p: WindowPos): Boolean = p.x in minX..maxX && p.y in minY..maxY
}

/**
 * The out-of-app pet's own walks over other apps (docs/design/pets.md §2.7): now and then, while
 * nothing else is going on, it sets off for a random place on the screen and gets there in a
 * straight line at a steady pace. Pure, for the JVM tests; [PetOverlay] does the moving.
 */
internal class PetWander(private val random: Random = Random.Default) {

    /** How long until the next walk once the pet is free to go: [MIN_WAIT_MS] plus an exponential tail. */
    fun nextWaitMs(): Long = wait(MIN_WAIT_MS, MEAN_WAIT_MS, MAX_WAIT_MS)

    /** The first walk after the pet comes out or the switch is turned on: soon, so it shows. */
    fun firstWaitMs(): Long = random.nextLong(FIRST_WAIT_MIN_MS, FIRST_WAIT_MAX_MS + 1)

    private fun wait(min: Long, mean: Long, max: Long): Long {
        val extra = -(mean - min) * ln(1.0 - random.nextDouble().coerceAtMost(0.999999))
        return (min + extra).toLong().coerceAtMost(max)
    }

    /**
     * A place to walk to from [from]: [minDistance]…[maxDistance] px away in a random direction,
     * inside [bounds]. Null when nothing that far away fits (the pet stays where it is).
     */
    fun pick(from: WindowPos, bounds: WanderBounds, minDistance: Int, maxDistance: Int): WindowPos? {
        if (maxDistance < minDistance || minDistance < 0) return null
        val span = maxDistance - minDistance
        repeat(TRIES) {
            val distance = minDistance + random.nextDouble() * span
            val away = if (random.nextBoolean()) 1 else -1
            // Mostly side to side at about her height; now and then a swim across the screen.
            val across = random.nextFloat() < VERTICAL_SHARE
            val dx = if (across) distance * random.nextDouble(0.2, 0.8) * away else distance * away
            val dy = if (across) distance * random.nextDouble(0.2, 0.8) * away
                else (random.nextDouble() - 0.5) * distance * 0.35
            val to = bounds.clamp(
                WindowPos((from.x + dx).roundToInt(), (from.y + dy).roundToInt()),
            )
            if (hypot((to.x - from.x).toDouble(), (to.y - from.y).toDouble()) >= minDistance) return to
        }
        return null
    }

    companion object {
        /** Between walks: 45 s – 5 min, about 2 min on average (the chat page's cadence). */
        const val MIN_WAIT_MS = 45_000L
        const val MEAN_WAIT_MS = 120_000L
        const val MAX_WAIT_MS = 300_000L

        /** The first walk after the pet comes out, or after anything kept her from walking. */
        const val FIRST_WAIT_MIN_MS = 3_000L
        const val FIRST_WAIT_MAX_MS = 6_000L

        /** Walking pace, dp per second: the chat page's `PetMetrics.walkSpeed`. */
        const val SPEED_DP_PER_S = 28f

        /** A walk goes at least this far (dp) and at most this share of the screen's shorter side. */
        const val MIN_DISTANCE_DP = 24f
        const val MAX_DISTANCE_SHARE = 0.5f

        private const val TRIES = 8
        private const val MIN_DURATION_MS = 600L
        /** The share of walks that may go mostly up or down rather than side to side. */
        private const val VERTICAL_SHARE = 0.2f

        /** The places the rest frame's top-left may be so that all of [reach] stays on screen, clear of the bars. */
        fun bounds(area: SafeArea, margin: Int, reach: FramePx): WanderBounds = WanderBounds(
            EdgeSnap.minX(area, margin) - reach.left,
            EdgeSnap.maxX(area, reach.width, margin) - reach.left,
            EdgeSnap.minY(area, margin) - reach.top,
            EdgeSnap.maxY(area, reach.height, margin) - reach.top,
        )

        /** How long a walk from [from] to [to] takes at [speedPxPerMs]. */
        fun durationMs(from: WindowPos, to: WindowPos, speedPxPerMs: Float): Long {
            val distance = hypot((to.x - from.x).toDouble(), (to.y - from.y).toDouble())
            return ceil(distance / speedPxPerMs).toLong().coerceAtLeast(MIN_DURATION_MS)
        }

        /** Where the rest frame is [fraction] of the way from [from] to [to]. */
        fun between(from: WindowPos, to: WindowPos, fraction: Float): WindowPos = WindowPos(
            (from.x + (to.x - from.x) * fraction).roundToInt(),
            (from.y + (to.y - from.y) * fraction).roundToInt(),
        )
    }
}
