package com.offlinepool.game

/**
 * Launch configuration for one game session, passed
 * Menu → Setup → [GameActivity] → [GameView] → world/mode.
 */
data class GameConfig(
    val mode: String,               // GameActivity.MODE_TIMED / MODE_TWO
    val variant: Int = 8,           // two players: 8-ball or 9-ball
    val breaker: Int = 0,           // 1 / 2 / 0 = random
    val scoring: String = SCORING_NORMAL,
) {
    companion object {
        const val SCORING_NORMAL = "normal"
        const val SCORING_TRICK = "trick"
    }
}
