package com.offlinepool.game.game.rules

import com.offlinepool.game.FaNum
import com.offlinepool.game.game.ShotFacts
import com.offlinepool.game.physics.Ball

/**
 * 8-ball, hot-seat two players:
 *  - table open after the break; the first legal pocket assigns groups
 *  - a legal pocket keeps the turn, otherwise it switches
 *  - fouls (cue pocketed / wrong first contact / no rail & no pocket after
 *    contact) hand the opponent ball-in-hand
 *  - pocketing the 8 early, or on a shot with a foul, loses the game;
 *    clearing your group and then pocketing the 8 legally wins it
 */
class EightBallRules : RulesEngine {

    companion object {
        const val OPEN = 0
        const val SOLIDS = 1    // balls 1..7  «توپ‌های ساده»
        const val STRIPES = 2   // balls 9..15 «توپ‌های راه‌راه»
    }

    /** Player index (0/1) → OPEN / SOLIDS / STRIPES. */
    val groupOf = IntArray(2)

    var openTable = true
        private set

    private var onTableBefore = HashSet<Int>()

    fun groupText(player: Int): String? = when (groupOf[player]) {
        SOLIDS -> "توپ‌های ساده"
        STRIPES -> "توپ‌های راه‌راه"
        else -> null
    }

    fun reset() {
        groupOf[0] = OPEN
        groupOf[1] = OPEN
        openTable = true
        onTableBefore = HashSet()
    }

    private fun typeOf(id: Int): Int = when (id) {
        in 1..7 -> SOLIDS
        in 9..15 -> STRIPES
        else -> OPEN
    }

    private fun remainingOfType(balls: List<Ball>, type: Int): Int =
        balls.count { it.onTable && !it.isCue && typeOf(it.id) == type }

    override fun onShotStart(balls: List<Ball>) {
        onTableBefore = balls.filter { !it.isCue && it.onTable }.map { it.id }.toHashSet()
    }

    /** First contact must be own group (or the 8 once the group is cleared). */
    private fun contactLegal(shooter: Int, facts: ShotFacts, balls: List<Ball>): Boolean {
        val fc = facts.firstContactId ?: return false
        val g = groupOf[shooter]
        return when {
            g == OPEN -> fc != 8
            fc == 8 -> remainingOfType(balls, g) == 0
            else -> typeOf(fc) == g
        }
    }

    override fun resolve(shooter: Int, facts: ShotFacts, balls: List<Ball>): Ruling {
        val opp = 1 - shooter
        val pocketedIds = facts.pocketed.map { it.id }
        val eightIn = 8 in pocketedIds

        // ---------- the 8 went down: legal finish or instant loss ----------
        if (eightIn) {
            val clearedBefore = groupOf[shooter] != OPEN &&
                onTableBefore.none { typeOf(it) == groupOf[shooter] }
            return if (clearedBefore && contactLegal(shooter, facts, balls) && !facts.cuePocketed) {
                Ruling(
                    decided = true,
                    winner = shooter,
                    winText = "توپ ۸ قانونی وارد شد",
                    pocketText = "توپ ۸ وارد شد",
                    scoredIds = listOf(8),
                )
            } else {
                val why = when {
                    !clearedBefore -> "توپ ۸ زودتر از موقع وارد شد!"
                    facts.cuePocketed -> "همراه توپ ۸، توپ سفید هم وارد شد!"
                    else -> "همراه توپ ۸ خطا رخ داد!"
                }
                Ruling(decided = true, winner = opp, winText = why)
            }
        }

        // ---------- fouls ----------
        val foulText: String? = when {
            facts.cuePocketed -> "توپ سفید وارد شد!"
            facts.firstContactId == null -> "هیچ توپی لمس نشد!"
            !contactLegal(shooter, facts, balls) -> "برخورد اول با توپ اشتباه بود!"
            pocketedIds.isEmpty() && !facts.railAfterContact ->
                "پس از برخورد، هیچ توپی به لبه نرسید!"
            else -> null
        }

        // ---------- group assignment on the open table ----------
        var assigned: String? = null
        if (openTable && foulText == null && pocketedIds.isNotEmpty()) {
            val t = typeOf(pocketedIds.first())
            if (t != OPEN) {
                groupOf[shooter] = t
                groupOf[opp] = if (t == SOLIDS) STRIPES else SOLIDS
                openTable = false
                assigned = "بازیکن ${FaNum.digits(shooter + 1)}: " +
                    (if (t == SOLIDS) "توپ‌های ساده" else "توپ‌های راه‌راه")
            }
        }

        val g = groupOf[shooter]
        val scored = if (foulText == null) pocketedIds.filter { typeOf(it) == g } else emptyList()
        val continues = foulText == null && scored.isNotEmpty()

        return Ruling(
            foul = foulText != null,
            foulText = foulText,
            turnContinues = continues,
            assignedText = assigned,
            pocketText = if (foulText == null && scored.isNotEmpty())
                "توپ ${FaNum.digits(scored.first())} وارد شد" else null,
            scoredIds = scored,
        )
    }

    override fun hintText(player: Int, balls: List<Ball>): String {
        val g = groupOf[player]
        if (openTable || g == OPEN) return "میز آزاد است"
        if (remainingOfType(balls, g) == 0) return "توپ ۸ را وارد کنید"
        val lowest = balls.filter { it.onTable && !it.isCue && typeOf(it.id) == g }
            .minByOrNull { it.id }
        return "توپ ${FaNum.digits(lowest?.id ?: 8)} را بزنید"
    }
}
