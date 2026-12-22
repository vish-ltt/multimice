package com.multimice.app.input

import kotlin.math.roundToInt

object TrackpadMapper {
    fun moveDelta(dx: Float, dy: Float): Pair<Int, Int> = dx.roundToInt() to dy.roundToInt()
    fun scrollAmount(deltaY: Float): Int = (-deltaY / 24f).roundToInt().coerceIn(-127, 127)
}
