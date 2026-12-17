package com.offlinepool.game.game

import android.content.Context
import com.offlinepool.game.FaNum
import com.offlinepool.game.GameConfig
import com.offlinepool.game.game.rules.EightBallRules
import com.offlinepool.game.game.rules.NineBallRules
import com.offlinepool.game.game.rules.RulesEngine
import com.offlinepool.game.physics.Ball

/**
 * Two players on one phone (hot-seat), 8-ball or 9-ball. The rule-book lives
 * in `game.rules` ([EightBallRules] / [NineBallRules]); this class drives
 * turns, scoring, banners, the hint text and the win popup — so a Trickshot
 * scoring layer can later wrap the same pipeline.
 */
class VersusMode(
    private val world: GameWorld,
    private val config: GameConfig,
) : GameMode {

    val isNine: Boolean = config.variant == 9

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
    }

    override fun onShotStart() {
        rules.onShotStart(world.balls)
    }

    override fun onBallPocketed(ball: Ball) {
        // scoring and messages are judged once the whole shot settles
    }

    override fun onShotEnd(facts: ShotFacts): ShotCall {
        val ruling = rules.resolve(currentPlayer, facts, world.balls)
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
            _overExtra = "امتیاز ${names[0]}: ${FaNum.digits(scores[0])}" +
                " — امتیاز ${names[1]}: ${FaNum.digits(scores[1])}"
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
