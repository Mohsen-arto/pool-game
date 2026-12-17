package com.offlinepool.game.game.rules

import com.offlinepool.game.FaNum
import com.offlinepool.game.physics.ShotRecorder

/**
 * Trickshot scoring — every constant in one place so tuning is trivial.
 */
object TrickScores {
    /** Aim lines were OFF at the moment of shooting (eye button). */
    const val BLIND = 10

    /** Cue → A, A → B, B pocketed. */
    const val COMBO = 20

    /** Pocketed object ball touched a rail after being struck, before falling. */
    const val BANK = 30

    /** Cue ball reached a rail BEFORE its first object contact, ball pocketed. */
    const val KICK = 40

    /** Cue hit A, bounced off, hit B; B pocketed. */
    const val KISS = 50

    /** false → when one shot matches several tricks only the highest counts. */
    const val STACK_TRICKS = false

    /** Foul (cue pocketed / wrong first contact). */
    const val FOUL_PENALTY = -30

    /** Pocketing an opponent ball (8-ball, group assigned). */
    const val OPPONENT_BALL_PENALTY = -10

    /** Banner shown when a legal ball drops without any trick. */
    const val FAILED_BANNER = "ضربه‌ی ترفندی نزدید"

    fun foulToast(): String = "پنالتی! ${FaNum.digits(FOUL_PENALTY)}"

    fun opponentToast(): String = "توپ حریف! ${FaNum.digits(OPPONENT_BALL_PENALTY)}"

    fun label(trick: Trick): String = when (trick) {
        Trick.BLIND -> "شات کور! +${FaNum.digits(BLIND)}"
        Trick.COMBO -> "شات کمبو! +${FaNum.digits(COMBO)}"
        Trick.BANK -> "شات بانک! +${FaNum.digits(BANK)}"
        Trick.KICK -> "شات کیک! +${FaNum.digits(KICK)}"
        Trick.KISS -> "شات کیس! +${FaNum.digits(KISS)}"
    }

    fun points(trick: Trick): Int = when (trick) {
        Trick.BLIND -> BLIND
        Trick.COMBO -> COMBO
        Trick.BANK -> BANK
        Trick.KICK -> KICK
        Trick.KISS -> KISS
    }
}

enum class Trick { BLIND, COMBO, BANK, KICK, KISS }

/** One matched trick on one legally pocketed ball, with pocket position for the toast. */
class TrickHit(
    val trick: Trick,
    val ballId: Int,
    val pocketX: Float,
    val pocketY: Float,
) {
    val points: Int get() = TrickScores.points(trick)
}

/**
 * Judges the recorded shot. Pure function over [ShotRecorder] — no game state,
 * so it is trivially unit-testable and reusable for future modes.
 */
object TrickEvaluator {

    fun evaluate(rec: ShotRecorder, blindShot: Boolean): List<TrickHit> {
        val hits = ArrayList<TrickHit>()
        for (pe in rec.pockets) {
            val b = pe.id
            if (b == com.offlinepool.game.physics.Ball.CUE_ID) continue

            // --- KISS: B's last impact partner was the cue, and the cue had
            //     already impacted at least one OTHER object ball before that.
            val bCols = rec.collisions.filter { it.involves(b) }
            val lastB = bCols.lastOrNull()
            val cueObjectImpacts = rec.collisions.filter { it.involvesCue() }
            if (lastB != null && lastB.other(b) == com.offlinepool.game.physics.Ball.CUE_ID &&
                cueObjectImpacts.size >= 2
            ) {
                hits.add(TrickHit(Trick.KISS, b, pe.pocketX, pe.pocketY))
            }

            // --- COMBO: first impact was cue → A, and A impacted B, B pocketed.
            val first = rec.collisions.firstOrNull()
            if (first != null && first.involvesCue()) {
                val a = first.other(com.offlinepool.game.physics.Ball.CUE_ID)
                if (a != b && rec.collisions.any { it.involves(a) && it.involves(b) }) {
                    hits.add(TrickHit(Trick.COMBO, b, pe.pocketX, pe.pocketY))
                }
            }

            // --- BANK: this ball touched a rail after being struck, before falling.
            if ((rec.railHits[b] ?: 0) > 0) {
                hits.add(TrickHit(Trick.BANK, b, pe.pocketX, pe.pocketY))
            }

            // --- KICK: the cue reached a rail before its first object contact.
            if (rec.cueRailBeforeContact) {
                hits.add(TrickHit(Trick.KICK, b, pe.pocketX, pe.pocketY))
            }

            // --- BLIND: shot played with the aim lines off.
            if (blindShot) {
                hits.add(TrickHit(Trick.BLIND, b, pe.pocketX, pe.pocketY))
            }
        }
        return hits
    }

    /** Applies STACK_TRICKS: everything, or only the single highest hit. */
    fun awardable(hits: List<TrickHit>): List<TrickHit> =
        if (TrickScores.STACK_TRICKS || hits.isEmpty()) hits
        else listOf(hits.maxByOrNull { it.points }!!)
}
