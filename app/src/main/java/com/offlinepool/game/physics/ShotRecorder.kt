package com.offlinepool.game.physics

import java.util.ArrayList

/**
 * Records everything that happens during ONE shot, in order — the raw feed
 * the Trickshot evaluator judges after the balls stop:
 *
 *  - every ball-ball collision (who touched whom, chronologically)
 *  - rail hits, per ball (and whether the cue ball reached a rail BEFORE its
 *    first object contact → KICK)
 *  - pockets, with the pocket position (toast placement, BANK/KISS/COMBO chains)
 *  - first contact of the cue ball (also consumed by the base rules)
 *
 * Kept in the physics package: it is pure recording, zero rule logic.
 */
class ShotRecorder {

    class Collision(val a: Int, val b: Int, val order: Int) {
        fun involves(id: Int): Boolean = a == id || b == id
        fun other(id: Int): Int = if (a == id) b else a
        fun involvesCue(): Boolean = a == Ball.CUE_ID || b == Ball.CUE_ID
    }

    class PocketEvent(val id: Int, val pocketX: Float, val pocketY: Float, val order: Int)

    val collisions = ArrayList<Collision>()
    val railHits = HashMap<Int, Int>()
    val pockets = ArrayList<PocketEvent>()

    var firstContactId: Int? = null
        private set

    /** True once any ball reached a cushion AFTER the cue's first contact. */
    var railAfterContact: Boolean = false
        private set

    /** Cue ball touched a rail BEFORE touching any object ball (KICK). */
    var cueRailBeforeContact: Boolean = false
        private set

    private var clock = 0

    fun reset() {
        collisions.clear()
        railHits.clear()
        pockets.clear()
        firstContactId = null
        railAfterContact = false
        cueRailBeforeContact = false
        clock = 0
    }

    /** Contact without a real impact (resting/slide touch) — first contact only. */
    fun noteContact(a: Int, b: Int) {
        if (firstContactId == null && (a == Ball.CUE_ID || b == Ball.CUE_ID)) {
            firstContactId = if (a == Ball.CUE_ID) b else a
        }
    }

    /** Real impact (approach speed > 0), recorded chronologically. */
    fun onImpact(a: Int, b: Int) {
        noteContact(a, b)
        collisions.add(Collision(a, b, clock++))
    }

    fun onRail(id: Int) {
        railHits[id] = (railHits[id] ?: 0) + 1
        if (firstContactId != null) {
            railAfterContact = true
        } else if (id == Ball.CUE_ID) {
            cueRailBeforeContact = true
        }
    }

    fun onPocket(id: Int, pocketX: Float, pocketY: Float) {
        pockets.add(PocketEvent(id, pocketX, pocketY, clock++))
    }

    /** Object-ball ids that fell, in fall order (cue excluded). */
    fun pocketedObjectIds(): List<Int> = pockets.filter { it.id != Ball.CUE_ID }.map { it.id }

    /** Pocket position a given ball fell into (null if it did not fall). */
    fun pocketOf(id: Int): PocketEvent? = pockets.lastOrNull { it.id == id }
}
