package com.offlinepool.game.game.rules

import com.offlinepool.game.physics.Ball

/** Verdict of a completed shot, produced by a [RulesEngine]. */
class Ruling(
    val foul: Boolean = false,
    val foulText: String? = null,        // Persian reason, shown in the banner
    val turnContinues: Boolean = false,  // legal pocket → same player again
    val decided: Boolean = false,        // the game ended with this shot
    val winner: Int = 0,                 // player index, meaningful when decided
    val winText: String? = null,         // reason line for the win popup
    val assignedText: String? = null,    // group assignment (8-ball open table)
    val pocketText: String? = null,      // «توپ ۶ وارد شد» style banner
    val respot: List<Int> = emptyList(), // ball ids to put back (9-ball foul)
    val scoredIds: List<Int> = emptyList(), // legally pocketed → +100 each
)

/**
 * Rule-book for a two-player variant. Kept strictly separate from physics,
 * rendering and input; [VersusMode][com.offlinepool.game.game.VersusMode]
 * only relays between the table and the engine, so new rule sets (Trickshot
 * scoring, rotations…) plug in without touching the game loop.
 */
interface RulesEngine {

    /** Snapshot the table right before a shot is struck. */
    fun onShotStart(balls: List<Ball>)

    /** Judge a finished shot for [shooter] (0-based). */
    fun resolve(shooter: Int, facts: com.offlinepool.game.game.ShotFacts, balls: List<Ball>): Ruling

    /** Short instruction for the active [player], e.g. «توپ ۶ را بزنید». */
    fun hintText(player: Int, balls: List<Ball>): String
}
