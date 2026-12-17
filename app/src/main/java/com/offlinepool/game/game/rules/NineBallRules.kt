package com.offlinepool.game.game.rules

import com.offlinepool.game.FaNum
import com.offlinepool.game.game.ShotFacts
import com.offlinepool.game.physics.Ball

/**
 * 9-ball, hot-seat two players:
 *  - the cue ball must always touch the LOWEST-numbered ball first
 *  - any legal pocket keeps the turn
 *  - pocketing the 9 on a legal shot wins instantly
 *  - fouls (cue pocketed / wrong first contact / no rail & no pocket after
 *    contact) hand the opponent ball-in-hand; a 9 pocketed on a foul is
 *    re-spotted on the foot spot
 */
class NineBallRules : RulesEngine {

    private fun lowestOnTable(balls: List<Ball>): Int? =
        balls.filter { it.onTable && !it.isCue }.minByOrNull { it.id }?.id

    override fun onShotStart(balls: List<Ball>) {}

    override fun resolve(shooter: Int, facts: ShotFacts, balls: List<Ball>): Ruling {
        val pocketedIds = facts.pocketed.map { it.id }
        val nineIn = 9 in pocketedIds

        // lowest ball before the shot = what is still up, plus what fell
        val lowestBefore = (balls.filter { it.onTable && !it.isCue }.map { it.id } + pocketedIds)
            .minOrNull()
        val contactOk = facts.firstContactId != null && facts.firstContactId == lowestBefore

        // ---------- the 9 went down ----------
        if (nineIn) {
            return if (contactOk && !facts.cuePocketed) {
                Ruling(
                    decided = true,
                    winner = shooter,
                    winText = "توپ ۹ قانونی وارد شد",
                    pocketText = "توپ ۹ وارد شد",
                    scoredIds = listOf(9),
                )
            } else {
                val why = when {
                    facts.cuePocketed -> "توپ سفید وارد شد!"
                    else -> "برخورد اول با توپ اشتباه بود!"
                }
                Ruling(
                    foul = true,
                    foulText = why,
                    respot = listOf(9),
                    pocketText = "توپ ۹ دوباره روی میز گذاشته شد",
                    scoredIds = emptyList(),
                )
            }
        }

        // ---------- fouls ----------
        val foulText: String? = when {
            facts.cuePocketed -> "توپ سفید وارد شد!"
            facts.firstContactId == null -> "هیچ توپی لمس نشد!"
            !contactOk -> "برخورد اول باید با کم‌شماره‌ترین توپ باشد!"
            pocketedIds.isEmpty() && !facts.railAfterContact ->
                "پس از برخورد، هیچ توپی به لبه نرسید!"
            else -> null
        }

        val scored = if (foulText == null) pocketedIds else emptyList()
        return Ruling(
            foul = foulText != null,
            foulText = foulText,
            turnContinues = foulText == null && pocketedIds.isNotEmpty(),
            pocketText = if (foulText == null && pocketedIds.isNotEmpty())
                "توپ ${FaNum.digits(pocketedIds.first())} وارد شد" else null,
            scoredIds = scored,
        )
    }

    override fun hintText(player: Int, balls: List<Ball>): String {
        val n = lowestOnTable(balls) ?: return ""
        return "توپ ${FaNum.digits(n)} را بزنید"
    }
}
