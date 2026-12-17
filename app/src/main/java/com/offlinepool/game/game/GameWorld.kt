package com.offlinepool.game.game

import android.content.Context
import com.offlinepool.game.GameActivity
import com.offlinepool.game.GameConfig
import com.offlinepool.game.physics.Ball
import com.offlinepool.game.physics.PhysicsEngine
import com.offlinepool.game.physics.Vec2
import com.offlinepool.game.render.Layout
import kotlin.math.atan2

/**
 * Central game state: balls, physics, current state machine, aim/power/spin
 * inputs, popups, banners and the active [GameMode].
 */
class GameWorld(context: Context, val config: GameConfig) : PhysicsEngine.Events {

    enum class State { AIMING, CHARGING, SHOOTING, SIMULATING, PLACING, GAME_OVER }

    val physics = PhysicsEngine(PhysicsEngine.TABLE_W, PhysicsEngine.TABLE_H)
    val balls = ArrayList<Ball>()
    val input = com.offlinepool.game.input.InputController(this)
    val popups = ArrayList<Popup>()

    private val appContext: Context = context.applicationContext

    var mode: GameMode = when (config.mode) {
        GameActivity.MODE_TWO -> VersusMode(this, config)
        else -> TimedMode(this, context)
    }
    var layout: Layout? = null

    var state = State.AIMING
    var aimAngle = -KPI / 2f          // radians; starts pointing up the table
    var power = 0f                    // 0..1 slider value
    val spin = Vec2()                 // x: side, y: vertical (+1 = top spin)
    var shootAnim = 0f                // counts down during the cue strike animation
    var animClock = 0f                // global clock for blinking / pulsing effects
    var gameOver = false

    /** Eye button: aim line + ghost ball visibility, persists across shots. */
    var aimVisible = true

    /** Snapshot of [aimVisible] taken when the shot was struck (BLIND trick). */
    var blindShot = true
        private set

    /** Spin panel overlay (dimmed table + big cue ball). */
    var spinPanelOpen = false

    /** True while the user is dragging the cue ball in ball-in-hand (magnifier). */
    var ballInHandDrag = false

    var cue: Ball? = null
        private set

    val placePos = Vec2(50f, PhysicsEngine.TABLE_H * Layout.CUE_START_FRAC)
    var placeValid = true
        private set

    var onExitToMenu: (() -> Unit)? = null

    private val pocketedThisShot = ArrayList<Ball>()
    private var pendingBallInHand = false

    init {
        rack()
    }

    // ---------------------------------------------------------------- update

    fun update(dt: Float) {
        animClock += dt
        input.update(dt)
        if (state != State.GAME_OVER) mode.update(dt)

        when (state) {
            State.SHOOTING -> {
                shootAnim -= dt
                if (shootAnim <= 0f) strike()
            }
            State.SIMULATING -> {
                physics.step(balls, dt, this)
                for (b in balls) {
                    if (b.sinkAnim > 0f) b.sinkAnim = (b.sinkAnim - dt * 2.2f).coerceAtLeast(0f)
                }
                var moving = false
                for (b in balls) {
                    if (b.onTable && b.vel.lenSq() > 0f) { moving = true; break }
                }
                if (!moving) resolveShot()
            }
            else -> {}
        }

        val it = popups.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.update(dt)
            if (p.ttl <= 0f) it.remove()
        }
    }

    // ------------------------------------------------------------ shot flow

    fun startCharging() {
        if (state == State.AIMING) state = State.CHARGING
    }

    fun releaseSlider() {
        if (state != State.CHARGING) return
        if (power > 0.035f) {
            state = State.SHOOTING
            shootAnim = 0.10f
        } else {
            state = State.AIMING
            power = 0f
        }
    }

    fun cancelSlider() {
        if (state == State.CHARGING) {
            state = State.AIMING
            power = 0f
        }
    }

    fun openSpinPanel() {
        if (state == State.AIMING || state == State.CHARGING) spinPanelOpen = true
    }

    fun closeSpinPanel() {
        spinPanelOpen = false
    }

    private fun strike() {
        val c = cue ?: return
        val speed = PhysicsEngine.shotSpeed(power)
        val dirX = kotlin.math.cos(aimAngle)
        val dirY = kotlin.math.sin(aimAngle)
        c.vel.set(dirX * speed, dirY * speed)
        c.sideSpin = spin.x
        c.vertSpin = spin.y
        c.spinLife = 1.0f
        spin.set(0f, 0f)
        power = 0f
        spinPanelOpen = false
        blindShot = !aimVisible
        pocketedThisShot.clear()
        physics.beginShot()
        state = State.SIMULATING
        mode.onShotStart()
    }

    private fun resolveShot() {
        val pocketed = pocketedThisShot.filter { !it.isCue }
        val cueFoul = pocketedThisShot.any { it.isCue }
        val facts = ShotFacts(
            pocketed = pocketed,
            cuePocketed = cueFoul,
            firstContactId = physics.firstContactId,
            railAfterContact = physics.railAfterContact,
            recorder = physics.recorder,
            blindShot = blindShot,
        )
        val call = mode.onShotEnd(facts)
        pendingBallInHand = call.foul

        // the timed mode re-racks an emptied table itself
        if (balls.none { !it.isCue && it.onTable }) mode.onTableEmptied()

        if (gameOver) return

        if (pendingBallInHand || cueFoul || cue?.onTable != true) {
            enterPlacing()
        } else {
            state = State.AIMING
        }
    }

    private fun enterPlacing() {
        state = State.PLACING
        val c = cue
        if (c != null && c.onTable) placePos.set(c.pos)
        else placePos.set(50f, PhysicsEngine.TABLE_H * Layout.CUE_START_FRAC)
        var guard = 0
        while (!placementFree(placePos) && guard < 30) {
            placePos.y += 6f
            if (placePos.y > 185f) placePos.y = 15f
            guard++
        }
        placeValid = placementFree(placePos)
    }

    // ------------------------------------------------------- ball in hand

    /** Screen coords -> clamped table position + overlap validity. */
    fun setPlaceTarget(screenX: Float, screenY: Float) {
        val l = layout ?: return
        val p = l.toWorld(screenX, screenY)
        val r = PhysicsEngine.BALL_R
        placePos.set(
            p.x.coerceIn(r + 0.3f, physics.width - r - 0.3f),
            p.y.coerceIn(r + 0.3f, physics.height - r - 0.3f),
        )
        placeValid = placementFree(placePos)
    }

    fun commitPlace() {
        if (state != State.PLACING || !placeValid) return
        val c = cue ?: return
        c.onTable = true
        c.pos.set(placePos)
        c.vel.set(0f, 0f)
        c.sinkAnim = 0f
        aimAngle = atan2(50f - c.pos.y, 50f - c.pos.x)
        state = State.AIMING
    }

    private fun placementFree(p: Vec2): Boolean {
        val c = cue ?: return true
        val minD = (PhysicsEngine.BALL_R * 2f + 0.1f)
        val minD2 = minD * minD
        for (b in balls) {
            if (b === c || !b.onTable) continue
            val dx = b.pos.x - p.x
            val dy = b.pos.y - p.y
            if (dx * dx + dy * dy < minD2) return false
        }
        return true
    }

    // --------------------------------------------------------------- events

    override fun onPocketed(ball: Ball) {
        pocketedThisShot.add(ball)
        mode.onBallPocketed(ball)
    }

    /** Puts a pocketed ball back on the foot spot (9-ball foul rule). */
    fun respotBall(id: Int) {
        val b = balls.firstOrNull { it.id == id } ?: return
        b.onTable = true
        b.vel.set(0f, 0f)
        b.sinkAnim = 0f
        b.sideSpin = 0f; b.vertSpin = 0f; b.spinLife = 0f
        b.pos.set(50f, PhysicsEngine.TABLE_H * Layout.RACK_APEX_FRAC)   // foot spot
        var guard = 0
        while (!placementFreeFor(b, b.pos) && guard < 40) {
            b.pos.y += 6f
            if (b.pos.y > 185f) { b.pos.y = 15f; guard++ }
            guard++
        }
    }

    fun endGame() {
        if (gameOver) return
        gameOver = true
        state = State.GAME_OVER
        mode.onGameOver(appContext)
    }

    fun exitToMenu() {
        onExitToMenu?.invoke()
    }

    fun restart() {
        gameOver = false
        pendingBallInHand = false
        cue = null
        pocketedThisShot.clear()
        spinPanelOpen = false
        ballInHandDrag = false
        rack()
        state = State.AIMING
        aimAngle = -KPI / 2f
        power = 0f
        spin.set(0f, 0f)
        popups.clear()
        mode.reset()
    }

    // ------------------------------------------------------------------ rack

    /** Builds a fresh rack in the shape the mode wants; keeps/respots the cue ball. */
    fun rack() {
        balls.clear()
        val order = mode.rackOrder()
        if (mode.rackDiamond()) rackDiamond(order) else rackTriangle(order)

        val existing = cue
        val c: Ball = if (existing == null) {
            Ball(0, PhysicsEngine.BALL_R).also { cue = it }
        } else {
            existing
        }
        c.vel.set(0f, 0f)
        c.sideSpin = 0f; c.vertSpin = 0f; c.spinLife = 0f; c.sinkAnim = 0f
        if (c.onTable) {
            var guard = 0
            while (!placementFreeFor(c, c.pos) && guard < 40) {
                c.pos.y += 6f
                if (c.pos.y > 185f) c.pos.y = 145f
                guard++
            }
            if (!placementFreeFor(c, c.pos)) c.pos.set(50f, PhysicsEngine.TABLE_H * Layout.CUE_START_FRAC)
        } else {
            c.onTable = true
            c.pos.set(50f, PhysicsEngine.TABLE_H * Layout.CUE_START_FRAC)
        }
        balls.add(c)
    }

    private fun rackTriangle(order: IntArray) {
        val gap = PhysicsEngine.BALL_R * 2f + 0.2f
        val apexX = 50f
        val apexY = PhysicsEngine.TABLE_H * Layout.RACK_APEX_FRAC   // 0.25 of felt height
        var i = 0
        for (row in 0..4) {
            for (k in 0..row) {
                val b = Ball(order[i], PhysicsEngine.BALL_R)
                b.pos.set(apexX + (k - row / 2f) * gap, apexY + row * gap * 0.866f)
                balls.add(b)
                i++
            }
        }
    }

    private fun rackDiamond(order: IntArray) {
        val gap = PhysicsEngine.BALL_R * 2f + 0.2f
        val rowH = gap * 0.866f
        val apexX = 50f
        val apexY = PhysicsEngine.TABLE_H * Layout.RACK_APEX_FRAC   // 0.25 of felt height
        val rows = intArrayOf(1, 2, 3, 2, 1)
        var i = 0
        for (r in rows.indices) {
            val n = rows[r]
            for (k in 0 until n) {
                val b = Ball(order[i], PhysicsEngine.BALL_R)
                b.pos.set(apexX + (k - (n - 1) / 2f) * gap, apexY + r * rowH)
                balls.add(b)
                i++
            }
        }
    }

    private fun placementFreeFor(ignored: Ball, p: Vec2): Boolean {
        val minD = PhysicsEngine.BALL_R * 2f + 0.1f
        val minD2 = minD * minD
        for (b in balls) {
            if (b === ignored || !b.onTable) continue
            val dx = b.pos.x - p.x
            val dy = b.pos.y - p.y
            if (dx * dx + dy * dy < minD2) return false
        }
        return true
    }

    // --------------------------------------------------------------- popups

    fun spawnPopup(text: String, wx: Float, wy: Float, color: Int, big: Boolean = false) {
        popups.add(Popup(text, wx, wy, color, big))
    }

    companion object {
        val KPI = kotlin.math.PI.toFloat()
    }
}
