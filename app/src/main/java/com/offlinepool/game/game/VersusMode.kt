package com.offlinepool.game.game

import android.content.Context
import com.offlinepool.game.FaNum
import com.offlinepool.game.GameConfig
import com.offlinepool.game.game.rules.EightBallRules
import com.offlinepool.game.game.rules.NineBallRules
import com.offlinepool.game.game.rules.RulesEngine
import com.offlinepool.game.game.rules.Ruling
import com.offlinepool.game.game.rules.TrickEvaluator
import com.offlinepool.game.game.rules.TrickScores
import com.offlinepool.game.physics.Ball

/**
 * Two players on one phone (hot-seat), 8-ball or 9-ball. The rule-book lives
 * in `game.rules` ([EightBallRules] / [NineBallRules]); this class drives
 * turns, scoring, banners, toasts, the hint text and the win popup.
 *
 * Two scoring layers share the same rules pipeline:
 *  - NORMAL: +100 per legally pocketed ball, win bonus, fouls switch turns
 *  - TRICKSHOT: tricks judged by [TrickEvaluator] off the shot recorder —
 *    a legal pocket without a trick passes the turn, fouls and opponent
 *    balls cost points, and the HIGHEST score wins when the game ends
 */
class VersusMode(
    private val world: GameWorld,
    private val config: GameConfig,
) : GameMode {

    val isNine: Boolean = config.variant == 9

    /** True when the Trickshot scoring layer is active. */
    val trickMode: Boolean = config.scoring == GameConfig.SCORING_TRICK

    var rules: RulesEngine = if (isNine) NineBallRules() else EightBallRules()
        private set

    val names = arrayOf("بازیکن ۱", "بازیکن ۲")

    /** Avatar + score-badge colors: P1 blue, P2 red. */
    val playerColors = intArrayOf(0xFF2E6FD8.toInt(), 0xFFD8342C.toInt())

    var scores = IntArray(2)
        private set

    var currentPlayer = 0
        private set

    private var breaker = 0   // player index that breaks the current rack

    // ------------------------------------------------------------ GameMode

    override val score: Int get() = scores[currentPlayer]
    override val timeLeft: Float get() = 0f
    override val highScore: Int get() = 0
    override val newRecord: Boolean get() = false

    private var _overTitle: String = ""
    override val overTitle: String get() = _overTitle

    private var _overTitleColor: Int = 0xFFFFD54F.toInt()
    override val overTitleColor: Int get() = _overTitleColor

    private var _overSubtitle: String = ""
    override val overSubtitle: String get() = _overSubtitle

    private var _overExtra: String? = null
    override val overExtra: String? get() = _overExtra

    override fun update(dt: Float) {
        updateBanners(dt)
        updateToasts(dt)
    }

    override fun onShotStart() {
        rules.onShotStart(world.balls)
    }

    override fun onBallPocketed(ball: Ball) {
        // scoring and messages are judged once the whole shot settles
    }

    override fun onShotEnd(facts: ShotFacts): ShotCall {
        val ruling = rules.resolve(currentPlayer, facts, world.balls)
        if (trickMode) return resolveTrickShot(facts, ruling)

        for (id in ruling.respot) world.respotBall(id)

        ruling.pocketText?.let { showBanner(it) }
        ruling.assignedText?.let { showBanner(it) }

        if (ruling.scoredIds.isNotEmpty()) {
            val gain = ruling.scoredIds.size * 100
            scores[currentPlayer] += gain
            world.spawnPopup("+${FaNum.digits(gain)}", 50f, 118f, TimedMode.COLOR_GOLD, true)
        }

        if (ruling.decided) {
            scores[ruling.winner] += 300
            _overTitle = "${names[ruling.winner]} برنده شد!"
            _overTitleColor = playerColors[ruling.winner]
            _overSubtitle = ruling.winText ?: ""
            _overExtra = scoreLine()
            world.endGame()
            return ShotCall(foul = false)
        }

        if (ruling.foul) {
            showBanner("خطا! ${ruling.foulText}")
            showBanner("توپ در دست — ${names[1 - currentPlayer]}")
        }
        if (!ruling.turnContinues) currentPlayer = 1 - currentPlayer
        return ShotCall(foul = ruling.foul)
    }

    // ------------------------------------------------------- trickshot layer

    /** Bottom-left corner of the playfield (penalty toasts). */
    private val penaltyX = 10f
    private val penaltyY = 186f

    private fun resolveTrickShot(facts: ShotFacts, ruling: Ruling): ShotCall {
        val endBall = if (isNine) 9 else 8
        val endBallIn = facts.pocketed.any { it.id == endBall }

        // foul: -30, scores may go negative, turn passes with ball-in-hand
        if (ruling.foul) {
            scores[currentPlayer] += TrickScores.FOUL_PENALTY
            showToastAt(TrickScores.foulToast(), penaltyX, penaltyY)
        }

        // opponent ball down: -10 each (8-ball with assigned groups)
        var opponentPenalty = 0
        if (!isNine) {
            val ebr = rules as? EightBallRules
            if (ebr != null && !ebr.openTable) {
                val oppGroup = ebr.groupOf[1 - currentPlayer]
                for (b in facts.pocketed) {
                    if (b.id == endBall) continue
                    val t = when (b.id) {
                        in 1..7 -> EightBallRules.SOLIDS
                        in 9..15 -> EightBallRules.STRIPES
                        else -> EightBallRules.OPEN
                    }
                    if (t == oppGroup) opponentPenalty += TrickScores.OPPONENT_BALL_PENALTY
                }
            }
        }
        if (opponentPenalty != 0) {
            scores[currentPlayer] += opponentPenalty
            showToastAt(TrickScores.opponentToast(), penaltyX, penaltyY)
        }

        // game-ending ball pocketed — or nothing left: highest score wins
        if (endBallIn || world.balls.none { !it.isCue && it.onTable }) {
            endByHighestScore()
            return ShotCall(foul = ruling.foul)
        }

        // tricks, judged on legally pocketed balls only
        val rec = facts.recorder
        val hits = if (rec != null) {
            TrickEvaluator.evaluate(rec, facts.blindShot)
                .filter { it.ballId in ruling.scoredIds }
        } else {
            emptyList()
        }
        val awarded = TrickEvaluator.awardable(hits)
        for (h in awarded) {
            scores[currentPlayer] += h.points
            showToastAt(TrickScores.label(h.trick), h.pocketX, h.pocketY)
        }
        val scoredTrick = awarded.isNotEmpty()

        if (ruling.foul) {
            showBanner("خطا! ${ruling.foulText}")
            showBanner("توپ در دست — ${names[1 - currentPlayer]}")
        } else if (!scoredTrick && ruling.scoredIds.isNotEmpty()) {
            // legal ball down but no trick: no points, turn passes
            showBanner(TrickScores.FAILED_BANNER)
        }

        // trick scored → turn continues; legal pocket without trick → passes
        val continues = ruling.turnContinues && (scoredTrick || ruling.scoredIds.isEmpty())
        if (!continues) currentPlayer = 1 - currentPlayer
        return ShotCall(foul = ruling.foul)
    }

    /** Ends the game; the player with the HIGHEST score wins (tie → draw). */
    private fun endByHighestScore() {
        val max = scores.maxOrNull() ?: 0
        val winners = scores.indices.filter { scores[it] == max }
        _overTitle = if (winners.size == 1) "${names[winners[0]]} برنده شد!" else "مساوی!"
        _overTitleColor = if (winners.size == 1) playerColors[winners[0]] else 0xFFFFD54F.toInt()
        _overSubtitle = if (winners.size == 1) "بالاترین امتیاز برنده است" else "امتیاز دو بازیکن برابر است"
        _overExtra = scoreLine()
        world.endGame()
    }

    private fun scoreLine(): String =
        "امتیاز ${names[0]}: ${FaNum.digits(scores[0])}" +
            " — امتیاز ${names[1]}: ${FaNum.digits(scores[1])}"

    override fun onTableEmptied() {
        // versus games end through the rules, never by re-racking
    }

    override fun onGameOver(context: Context) {
        // nothing persisted yet (future: per-player win tally)
    }

    override fun reset() {
        scores = IntArray(2)
        rules = if (isNine) NineBallRules() else EightBallRules()
        breaker = 1 - breaker      // rematch: the other player breaks
        currentPlayer = breaker
        banners.clear()
        toasts.clear()
        _overTitle = ""
        _overSubtitle = ""
        _overExtra = null
    }

    override fun rackOrder(): IntArray = if (isNine) {
        intArrayOf(1, 2, 3, 4, 9, 5, 6, 7, 8)   // diamond, 9 in the centre
    } else {
        intArrayOf(1, 11, 5, 2, 8, 10, 9, 3, 14, 6, 7, 12, 4, 15, 13) // 8 in the centre
    }

    override fun rackDiamond(): Boolean = isNine

    // -------------------------------------------------------------- HUD API

    fun groupLabel(player: Int): String? = (rules as? EightBallRules)?.groupText(player)

    fun hintText(): String = rules.hintText(currentPlayer, world.balls)

    fun ballInHandNow(): Boolean = world.state == GameWorld.State.PLACING

    // -------------------------------------------------------------- banners

    class Banner internal constructor(val text: String) {
        var age = 0f
            internal set

        companion object { const val LIFE = 2.5f }
    }

    private var banners = ArrayList<Banner>()

    fun showBanner(text: String) {
        banners.add(Banner(text))
        if (banners.size > 4) banners.removeAt(0)
    }

    /** The newest banner still alive (the renderer draws one at a time). */
    fun activeBanner(): Banner? = banners.lastOrNull()

    fun updateBanners(dt: Float) {
        val it = banners.iterator()
        while (it.hasNext()) {
            val b = it.next()
            b.age += dt
            if (b.age >= Banner.LIFE) it.remove()
        }
    }

    // --------------------------------------------------------------- toasts

    /**
     * Dark pill placed next to a pocket (trick points) or at the bottom-left
     * (penalties), e.g. «شات کیس! +۵۰», «پنالتی! -۳۰». World coordinates.
     */
    class Toast internal constructor(val text: String, val wx: Float, val wy: Float) {
        var age = 0f
            internal set

        companion object { const val LIFE = 2.2f }
    }

    private var toasts = ArrayList<Toast>()

    fun showToastAt(text: String, wx: Float, wy: Float) {
        toasts.add(
            Toast(text, wx.coerceIn(12f, 88f), wy.coerceIn(10f, 190f))
        )
        if (toasts.size > 4) toasts.removeAt(0)
    }

    fun activeToasts(): List<Toast> = toasts

    fun updateToasts(dt: Float) {
        val it = toasts.iterator()
        while (it.hasNext()) {
            val t = it.next()
            t.age += dt
            if (t.age >= Toast.LIFE) it.remove()
        }
    }

    // -------------------------------------------------------------- setup

    init {
        breaker = when (config.breaker) {
            1 -> 0
            2 -> 1
            else -> (0..1).random()
        }
        currentPlayer = breaker
    }
}
