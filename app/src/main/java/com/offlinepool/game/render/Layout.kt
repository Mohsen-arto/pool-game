package com.offlinepool.game.render

import android.graphics.RectF
import com.offlinepool.game.physics.PhysicsEngine
import com.offlinepool.game.physics.Vec2
import kotlin.math.min

/**
 * Shared screen-space geometry, used by BOTH the renderer and the input
 * controller so hit areas always match what is drawn.
 */
class Layout(val screenW: Int, val screenH: Int) {

    /** dp-ish unit (design reference width 360dp). */
    val u: Float = screenW / 360f

    val topBarH = 50f * u
    val railW = screenW * 0.035f

    // felt rect (screen px)
    var feltW: Float = screenW * 0.68f
    var feltH: Float = feltW * 2f
    var feltLeft: Float
    var feltTop: Float
    val feltRight: Float get() = feltLeft + feltW
    val feltBottom: Float get() = feltTop + feltH

    /** screen px per table unit (getter: feltW may shrink in init to fit height). */
    val scale: Float get() = feltW / PhysicsEngine.TABLE_W

    // power slider (left side)
    val sliderCx = screenW * 0.070f
    val sliderW = screenW * 0.068f
    val sliderLeft = sliderCx - sliderW / 2f
    val sliderRight = sliderCx + sliderW / 2f
    val sliderTop = screenH * 0.24f
    val sliderBottom = screenH * 0.88f
    val sliderH = sliderBottom - sliderTop

    // right-side controls
    val ctrlCx = screenW * 0.930f
    val ctrlR = screenW * 0.062f
    val btnUpCx = ctrlCx;  val btnUpCy = screenH * 0.315f
    val btnDownCx = ctrlCx; val btnDownCy = screenH * 0.645f
    val spinCx = ctrlCx;   val spinCy = screenH * 0.48f
    val spinR = screenW * 0.078f

    // small menu (exit) button, top-left inside the HUD bar
    val menuIcon = RectF(10f * u, topBarH * 0.14f, 10f * u + 34f * u, topBarH * 0.14f + 34f * u)

    // game-over overlay
    val panelRect = RectF(
        screenW * 0.10f, screenH * 0.26f,
        screenW * 0.90f, screenH * 0.70f,
    )
    val restartBtn = RectF(screenW * 0.52f, screenH * 0.575f, screenW * 0.86f, screenH * 0.645f)
    val menuBtn = RectF(screenW * 0.14f, screenH * 0.575f, screenW * 0.48f, screenH * 0.645f)

    init {
        val availH = screenH - topBarH - screenH * 0.055f
        if (feltH > availH) {
            feltH = availH
            feltW = feltH / 2f
        }
        feltLeft = (screenW - feltW) / 2f
        feltTop = topBarH + (availH - feltH) / 2f + screenH * 0.012f
    }

    // ------------------------------------------------------- conversions

    fun wx(x: Float): Float = feltLeft + x * scale
    fun wy(y: Float): Float = feltTop + y * scale
    fun ss(len: Float): Float = len * scale

    fun toWorld(screenX: Float, screenY: Float): Vec2 =
        Vec2((screenX - feltLeft) / scale, (screenY - feltTop) / scale)

    /** Felt rect padded by the wooden rails. */
    fun outerRect(): RectF = RectF(
        feltLeft - railW, feltTop - railW,
        feltRight + railW, feltBottom + railW,
    )
}
