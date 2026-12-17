package com.offlinepool.game.input

import android.view.MotionEvent
import com.offlinepool.game.game.GameWorld
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Touch router. Regions (portrait):
 *  - spin panel open -> only the overlay reacts (big ball, presets, close)
 *  - LEFT vertical strip  -> power slider (pull down & release to shoot)
 *  - RIGHT column         -> eye toggle, spin ball, fine-aim up/down buttons
 *  - top-left icon        -> exit to menu
 *  - everywhere else      -> drag to aim
 *  - while ball-in-hand   -> drag/tap to place the cue ball (magnifier shown)
 */
class InputController(private val world: GameWorld) {

    private var aimPointer = -1
    private var sliderPointer = -1
    private var spinPanelPointer = -1
    private var placePointer = -1
    private var finePointer = -1

    var fineUpPressed = false
        private set
    var fineDownPressed = false
        private set

    /** Continuous fine adjustment while a button is held. */
    fun update(dt: Float) {
        if (finePointer == -1) return
        val s = world.state
        if (s != GameWorld.State.AIMING && s != GameWorld.State.CHARGING) return
        if (fineUpPressed) world.aimAngle += FINE_RATE * dt
        else if (fineDownPressed) world.aimAngle -= FINE_RATE * dt
    }

    fun onTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> down(e.getPointerId(0), e.getX(0), e.getY(0))
            MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                down(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    move(e.getPointerId(i), e.getX(i), e.getY(i))
                }
            }
            MotionEvent.ACTION_POINTER_UP -> up(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_UP -> up(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_CANCEL -> cancelAll()
        }
        return true
    }

    private fun down(id: Int, x: Float, y: Float) {
        val l = world.layout ?: return

        if (world.spinPanelOpen) {
            when {
                inCircle(l.spinBigCx, l.spinBigCy, l.spinBigR + 12f, x, y) && spinPanelPointer == -1 -> {
                    spinPanelPointer = id
                    setSpinFromPanel(l, x, y)
                }
                l.closeBtn.contains(x, y) -> world.closeSpinPanel()
                !l.spinPanelRect.contains(x, y) -> world.closeSpinPanel()  // tap on the dim
                else -> pickPreset(l, x, y)
            }
            return
        }

        if (world.state == GameWorld.State.GAME_OVER) {
            when {
                l.restartBtn.contains(x, y) -> world.restart()
                l.menuBtn.contains(x, y) -> world.exitToMenu()
            }
            return
        }
        if (l.menuIcon.contains(x, y)) {
            world.exitToMenu()
            return
        }

        when (world.state) {
            GameWorld.State.PLACING -> {
                if (placePointer == -1) {
                    placePointer = id
                    world.ballInHandDrag = true
                    world.setPlaceTarget(x, y)
                }
            }
            GameWorld.State.AIMING, GameWorld.State.CHARGING -> {
                when {
                    inCircle(l.eyeCx, l.eyeCy, l.eyeR + 6f * l.u, x, y) -> world.aimVisible = !world.aimVisible
                    inCircle(l.itemsCx, l.itemsCy, l.itemsR + 10f * l.u, x, y) -> {
                        // items star: no items in this build — just consume the tap
                    }
                    inSlider(l, x, y) && sliderPointer == -1 -> {
                        sliderPointer = id
                        world.startCharging()
                        setPower(l, y)
                    }
                    l.btnUpRect.contains(x, y) && finePointer == -1 -> {
                        finePointer = id
                        fineUpPressed = true
                        nudge(+1)
                    }
                    l.btnDownRect.contains(x, y) && finePointer == -1 -> {
                        finePointer = id
                        fineDownPressed = true
                        nudge(-1)
                    }
                    inCircle(l.spinCx, l.spinCy, l.spinR + 8f * l.u, x, y) -> world.openSpinPanel()
                    aimPointer == -1 -> {
                        aimPointer = id
                        aimTo(l, x, y)
                    }
                }
            }
            else -> {} // SHOOTING / SIMULATING: ignore table touches
        }
    }

    private fun move(id: Int, x: Float, y: Float) {
        val l = world.layout ?: return
        when (id) {
            sliderPointer -> setPower(l, y)
            spinPanelPointer -> setSpinFromPanel(l, x, y)
            placePointer -> world.setPlaceTarget(x, y)
            aimPointer -> aimTo(l, x, y)
        }
    }

    private fun up(id: Int) {
        if (id == sliderPointer) { sliderPointer = -1; world.releaseSlider() }
        if (id == spinPanelPointer) spinPanelPointer = -1
        if (id == placePointer) {
            placePointer = -1
            world.ballInHandDrag = false
            world.commitPlace()
        }
        if (id == finePointer) {
            finePointer = -1
            fineUpPressed = false
            fineDownPressed = false
        }
        if (id == aimPointer) aimPointer = -1
    }

    private fun cancelAll() {
        sliderPointer = -1; spinPanelPointer = -1; placePointer = -1
        finePointer = -1; aimPointer = -1
        fineUpPressed = false; fineDownPressed = false
        world.ballInHandDrag = false
        world.cancelSlider()
        world.commitPlace()
    }

    // ------------------------------------------------------------- helpers

    /** Preset spin dots: centre, top, bottom, left, right. */
    private fun pickPreset(l: com.offlinepool.game.render.Layout, x: Float, y: Float) {
        if (kotlin.math.abs(y - l.presetsY) > l.presetR + 18f) return
        val r = l.presetR
        val span = l.spinPanelRect.width() - 2f * 30f * l.u
        val step = span / 4f
        val startX = l.spinPanelRect.left + 30f * l.u
        val idx = ((x - startX + step / 2f) / step).toInt()
        if (idx !in 0..4) return
        when (idx) {
            0 -> world.spin.set(0f, 0f)
            1 -> world.spin.set(0f, 1f)
            2 -> world.spin.set(0f, -1f)
            3 -> world.spin.set(-1f, 0f)
            4 -> world.spin.set(1f, 0f)
        }
    }

    private fun setSpinFromPanel(l: com.offlinepool.game.render.Layout, x: Float, y: Float) {
        val maxR = l.spinBigR * 0.78f
        var nx = (x - l.spinBigCx) / maxR
        var ny = (y - l.spinBigCy) / maxR
        val len = hypot(nx, ny)
        if (len > 1f) { nx /= len; ny /= len }
        world.spin.x = nx
        world.spin.y = -ny   // screen-up = top spin
    }

    private fun aimTo(l: com.offlinepool.game.render.Layout, x: Float, y: Float) {
        val cue = world.cue ?: return
        val p = l.toWorld(x, y)
        val dx = p.x - cue.pos.x
        val dy = p.y - cue.pos.y
        if (hypot(dx, dy) > 7f) world.aimAngle = atan2(dy, dx)
    }

    private fun setPower(l: com.offlinepool.game.render.Layout, y: Float) {
        world.power = ((y - l.sliderTop) / l.sliderH).coerceIn(0f, 1f)
    }

    private fun nudge(dir: Int) {
        world.aimAngle += dir * FINE_STEP
    }

    private fun inSlider(l: com.offlinepool.game.render.Layout, x: Float, y: Float): Boolean =
        x >= l.sliderLeft - 22f && x <= l.sliderRight + 22f &&
            y >= l.sliderTop - 32f && y <= l.sliderBottom + 32f

    private fun inCircle(cx: Float, cy: Float, r: Float, x: Float, y: Float): Boolean {
        val dx = x - cx
        val dy = y - cy
        return dx * dx + dy * dy <= r * r
    }

    companion object {
        const val FINE_RATE = 0.20f    // rad/s while held (~11 deg/s)
        const val FINE_STEP = 0.0065f  // rad per tap (~0.37 deg)
    }
}
