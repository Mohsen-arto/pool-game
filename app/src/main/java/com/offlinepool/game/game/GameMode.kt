package com.offlinepool.game.game

import android.content.Context
import com.offlinepool.game.physics.Ball

/**
 * A playable mode. Implemented today: [TimedMode].
 * Future: TwoPlayerMode, TrickshotMode — just implement this interface and
 * register it in GameWorld's mode factory.
 */
interface GameMode {
    val score: Int
    val timeLeft: Float
    val highScore: Int
    val newRecord: Boolean

    fun update(dt: Float)
    fun onShotStart()
    fun onBallPocketed(ball: Ball)
    fun onShotEnd(pocketed: List<Ball>, cueFoul: Boolean)
    fun onGameOver(context: Context)
    fun reset()
}
