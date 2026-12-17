package com.offlinepool.game.game

import android.content.Context
import com.offlinepool.game.physics.Ball

/**
 * Facts about a completed shot, assembled by [GameWorld] out of physics
 * tracking (first contact, rail contact, pocketed balls) plus the raw event
 * recorder consumed by Trickshot scoring.
 */
class ShotFacts(
    val pocketed: List<Ball>,       // object balls pocketed this shot, in order
    val cuePocketed: Boolean,
    val firstContactId: Int?,       // null → the cue ball touched nothing
    val railAfterContact: Boolean,  // some ball reached a cushion after first contact
    val recorder: com.offlinepool.game.physics.ShotRecorder? = null, // raw event feed
    val blindShot: Boolean = false, // aim lines were OFF when the shot was struck
)

/** Short verdict the renderer may show right after a shot. */
class ShotCall(
    val foul: Boolean = false,      // true → ball-in-hand for the next player
)

/**
 * A playable mode. Implemented today: [TimedMode] (single player) and
 * [VersusMode] (two players, hot-seat). Adding another variant (e.g.
 * Trickshot scoring) means implementing this interface plus, for rule-heavy
 * variants, a RulesEngine in `game.rules`.
 */
interface GameMode {
    val score: Int
    val timeLeft: Float
    val highScore: Int
    val newRecord: Boolean

    // game-over overlay content (rendered generically by the Renderer)
    val overTitle: String
    val overTitleColor: Int get() = 0xFFFFD54F.toInt()
    val overSubtitle: String
    val overExtra: String?

    fun update(dt: Float)
    fun onShotStart() {}
    fun onBallPocketed(ball: Ball) {}
    fun onShotEnd(facts: ShotFacts): ShotCall = ShotCall()

    /** The table emptied: TimedMode re-racks, versus modes do nothing. */
    fun onTableEmptied() {}

    fun onGameOver(context: Context) {}
    fun reset()

    // rack shape requested by this mode
    fun rackOrder(): IntArray
    fun rackDiamond(): Boolean = false
}
