package com.offlinepool.game.physics

/** Minimal 2D vector used across physics / input / rendering. */
class Vec2(var x: Float = 0f, var y: Float = 0f) {

    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(k: Float) = Vec2(x * k, y * k)

    fun dot(o: Vec2): Float = x * o.x + y * o.y
    fun lenSq(): Float = x * x + y * y
    fun len(): Float = kotlin.math.sqrt(lenSq())

    fun norm(): Vec2 {
        val l = len()
        return if (l > 1e-6f) Vec2(x / l, y / l) else Vec2()
    }

    fun set(nx: Float, ny: Float) { x = nx; y = ny }
    fun set(o: Vec2) { x = o.x; y = o.y }
    fun add(o: Vec2) { x += o.x; y += o.y }
    fun scale(k: Float) { x *= k; y *= k }
}
