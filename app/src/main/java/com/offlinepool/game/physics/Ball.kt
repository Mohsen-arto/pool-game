package com.offlinepool.game.physics

/** A pool ball: solid 1-7, 8-ball, stripes 9-15, cue = 0. */
class Ball(val id: Int, val radius: Float) {

    val pos = Vec2()
    val vel = Vec2()

    /** Cue-ball english: x = side spin (-1..1), y = vertical spin (+1 top / -1 back). */
    var sideSpin = 0f
    var vertSpin = 0f
    var spinLife = 0f          // seconds of remaining spin influence

    var rot = 0f               // accumulated rolling angle (radians) for rendering
    var onTable = true
    var sinkAnim = 0f          // 1 -> 0 while falling into a pocket

    val isCue: Boolean get() = id == CUE_ID
    val isEight: Boolean get() = id == 8
    val isStripe: Boolean get() = id in 9..15
    val baseColor: Int = ballColor(id)

    companion object {
        const val CUE_ID = 0

        fun ballColor(id: Int): Int = when (id) {
            0      -> 0xFFF7F3E8.toInt()
            1, 9   -> 0xFFF6C445.toInt()   // yellow
            2, 10  -> 0xFF2E6FD8.toInt()   // blue
            3, 11  -> 0xFFD8342C.toInt()   // red
            4, 12  -> 0xFF7B3FB8.toInt()   // purple
            5, 13  -> 0xFFE87A1E.toInt()   // orange
            6, 14  -> 0xFF2E9E4F.toInt()   // green
            7, 15  -> 0xFF8A4B32.toInt()   // maroon
            else   -> 0xFF232323.toInt()   // 8-ball
        }
    }
}
