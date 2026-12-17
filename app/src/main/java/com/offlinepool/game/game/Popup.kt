package com.offlinepool.game.game

/** Floating text that rises and fades (score gains, time bonuses, notices). */
class Popup(
    val text: String,
    val wx: Float,
    val wy: Float,
    val color: Int,
    val big: Boolean = false,
) {
    var ttl = DURATION
        private set

    fun update(dt: Float) { ttl -= dt }

    fun alpha(): Float = (ttl / DURATION).coerceIn(0f, 1f)

    /** World-unit offset the popup has risen so far. */
    fun rise(): Float = (DURATION - ttl) * 24f

    companion object { const val DURATION = 1.6f }
}
