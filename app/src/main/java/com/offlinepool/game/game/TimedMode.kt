package com.offlinepool.game.game

import android.content.Context
import com.offlinepool.game.FaNum
import com.offlinepool.game.GameActivity
import com.offlinepool.game.HighScoreStore
import com.offlinepool.game.physics.Ball

/**
 * Single-player timed mode:
 *  - starts at 180 s, every pocketed ball +20 s
 *  - cue ball pocketed: -40 s and ball-in-hand
 *  - scoring: 100 per ball, 200 for the 8-ball, shot multiplier x2 / x3
 *  - fresh re-rack when all 15 are gone; high score in SharedPreferences
 */
class TimedMode(
    private val world: GameWorld,
    context: Context,
) : GameMode {

    override var score: Int = 0
        private set

    override var timeLeft: Float = START_TIME
        private set

    override var highScore: Int = HighScoreStore.get(context)
        private set

    override var newRecord: Boolean = false
        private set

    private val appContext: Context = context.applicationContext

    override fun update(dt: Float) {
        if (world.gameOver) return
        timeLeft -= dt
        if (timeLeft <= 0f) {
            timeLeft = 0f
            world.endGame()
        }
    }

    override fun onShotStart() {}

    override fun onBallPocketed(ball: Ball) {
        if (ball.isCue) {
            timeLeft = (timeLeft - CUE_PENALTY).coerceAtLeast(0f)
            world.spawnPopup("۴۰ ثانیه از دست رفت!", ball.pos.x, ball.pos.y, COLOR_RED, true)
            if (timeLeft <= 0f) world.endGame()
        } else {
            timeLeft += TIME_BONUS
            world.spawnPopup("+۲۰ ثانیه", ball.pos.x, ball.pos.y, COLOR_GREEN, false)
        }
    }

    override fun onShotEnd(pocketed: List<Ball>, cueFoul: Boolean) {
        if (pocketed.isEmpty()) return
        var base = 0
        for (b in pocketed) base += if (b.isEight) 200 else 100
        val mult = when (pocketed.size) {
            1 -> 1
            2 -> 2
            else -> 3
        }
        val gained = base * mult
        score += gained
        world.spawnPopup("+${FaNum.digits(gained)}", 50f, 118f, COLOR_GOLD, true)
        if (mult > 1) {
            world.spawnPopup("ضریب ×${FaNum.digits(mult)}!", 50f, 103f, COLOR_ORANGE, false)
        }
    }

    override fun onGameOver(context: Context) {
        if (score > highScore) {
            highScore = score
            newRecord = true
            HighScoreStore.put(appContext, score)
        }
    }

    override fun reset() {
        score = 0
        timeLeft = START_TIME
        newRecord = false
    }

    companion object {
        const val START_TIME = 180f
        const val TIME_BONUS = 20f
        const val CUE_PENALTY = 40f

        val COLOR_GOLD = 0xFFFFD54F.toInt()
        val COLOR_GREEN = 0xFF81C784.toInt()
        val COLOR_RED = 0xFFE57373.toInt()
        val COLOR_ORANGE = 0xFFFFB74D.toInt()
    }
}
