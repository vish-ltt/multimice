package com.multimice.app.input

import kotlin.math.sqrt

/**
 * Turns finger movement into whole-pixel cursor moves.
 * Fractions are kept between events, so slow movement is never lost,
 * and tiny sensor noise is ignored.
 */
object TrackpadMapper {
    private const val NOISE_PX = 0.15f     // movements below this are sensor noise
    private const val BASE_GAIN = 1.2f     // precise at slow speed
    private const val MAX_GAIN = 3.0f      // travel further at fast speed
    private const val ACCEL = 0.12f        // how quickly gain grows with speed
    private const val SCROLL_STEP = 14f    // finger pixels per wheel notch
    private const val MAX_SCROLL = 20

    private var remX = 0f
    private var remY = 0f
    private var scrollRem = 0f

    /** Call at the start of every new touch so old fractions don't leak in. */
    fun reset() {
        remX = 0f
        remY = 0f
        scrollRem = 0f
    }

    fun moveDelta(dxRaw: Float, dyRaw: Float): Pair<Int, Int> {
        val speed = sqrt(dxRaw * dxRaw + dyRaw * dyRaw)
        if (speed < NOISE_PX) return 0 to 0

        val gain = (BASE_GAIN + ACCEL * speed).coerceAtMost(MAX_GAIN)
        val x = remX + dxRaw * gain
        val y = remY + dyRaw * gain
        val ix = x.toInt()
        val iy = y.toInt()
        remX = x - ix
        remY = y - iy
        return ix to iy
    }

    fun scrollAmount(deltaY: Float): Int {
        scrollRem += deltaY
        val notches = (scrollRem / SCROLL_STEP).toInt()
        scrollRem -= notches * SCROLL_STEP
        return notches.coerceIn(-MAX_SCROLL, MAX_SCROLL)
    }
}