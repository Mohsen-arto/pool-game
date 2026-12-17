package com.offlinepool.game.game

import android.content.Context
import com.offlinepool.game.GameActivity
import com.offlinepool.game.physics.Ball
import com.offlinepool.game.physics.PhysicsEngine
import com.offlinepool.game.physics.Vec2
import com.offlinepool.game.render.Layout
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Central game state: balls, physics, current state machine, aim/power/spin
 * inputs, popups, and the active [GameMode].
 */
class GameWorld(context: Context, modeId: String) : PhysicsEngine.Events {

    enum class State { AIMING, CHARGING, SHOOTING, SIMULATING, PLACING, GAME_OVER }

    val physics = PhysicsEngine(PhysicsEngine.TABLE_W, PhysicsEngine.TABLE_H)
    val balls = ArrayList<Ball>()
    val input = com.offlinepool.game.input.InputController(this)
    val popups = ArrayList<Popup>()

    private val appContext: Context = context.applicationContext

    var mode: GameMode = TimedMode(this, context.applicationContext) // factory point for future modes
    var layout: Layout? = null

    var state = State.AIMING
    var aimAngle = -KPI / 2f          // radians; starts pointing up the table
    var power = 0f                    // 0..1 slider value
    val spin = Vec2()                 // x: side, y: vertical (+1 = top spin)
    var shootAnim = 0f                // counts down during the cue strike animation
    var animClock = 0f                // global clock for blinking / pulsing effects
    var gameOver = false

    var cue: Ball? = null
        private set

    val placePos = Vec2(50f, 150f)
    var placeValid = true
        private set

    var onExitToMenu: (() -> Unit)? = null

    private val pocketedThisShot = ArrayList<Ball>()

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
        pocketedThisShot.clear()
        state = State.SIMULATING
        mode.onShotStart()
    }

    private fun resolveShot() {
        val pocketed = pocketedThisShot.filter { !it.isCue }
        val cueFoul = pocketedThisShot.any { it.isCue }
        mode.onShotEnd(pocketed, cueFoul)

        // fresh rack when every object ball is gone
        if (balls.none { !it.isCue && it.onTable }) {
            rack()
            spawnPopup("چینش جدید!", 50f, 125f, TimedMode.COLOR_GOLD, true)
        }

        if (gameOver) return

        if (cueFoul || cue?.onTable != true) {
            // ball in hand
            state = State.PLACING
            placePos.set(50f, 150f)
            var guard = 0
            while (!placementFree(placePos) && guard < 30) {
                placePos.y += 6f
                if (placePos.y > 185f) placePos.y = 15f
                guard++
            }
            placeValid = placementFree(placePos)
        } else {
            state = State.AIMING
        }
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
        cue = null
        pocketedThisShot.clear()
        rack()
        state = State.AIMING
        aimAngle = -KPI / 2f
        power = 0f
        spin.set(0f, 0f)
        popups.clear()
        mode.reset()
    }

    // ------------------------------------------------------------------ rack

    /** Builds a fresh 15-ball triangle (apex up top) and keeps/respots the cue ball. */
    private fun rack() {
        balls.clear()
        val order = intArrayOf(1, 11, 5, 2, 8, 10, 9, 3, 14, 6, 7, 12, 4, 15, 13)
        val gap = PhysicsEngine.BALL_R * 2f + 0.2f
        val apexX = 50f
        val apexY = 55f
        var i = 0
        for (row in 0..4) {
            for (k in 0..row) {
                val b = Ball(order[i], PhysicsEngine.BALL_R)
                b.pos.set(apexX + (k - row / 2f) * gap, apexY + row * gap * 0.866f)
                balls.add(b)
                i++
            }
        }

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
            if (!placementFreeFor(c, c.pos)) c.pos.set(50f, 150f)
        } else {
            c.onTable = true
            c.pos.set(50f, 150f)
        }
        balls.add(c)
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
