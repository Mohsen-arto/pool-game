package com.offlinepool.game.render

import android.graphics.RectF
import com.offlinepool.game.physics.PhysicsEngine
import com.offlinepool.game.physics.Vec2

/**
 * Shared screen-space geometry, used by BOTH the renderer and the input
 * controller so hit areas always match what is drawn.
 *
 * Proportions measured from the Plato reference screenshots (u = W/360):
 *  - tall HUD bar (~100u) with avatars r≈18u, badges, turn pill
 *  - small round controls in a mid-screen right column:
 *    eye r≈14u @ 0.50H, spin ball r≈16u @ 0.56H, fine-aim r≈15u @ 0.72/0.80H
 *  - narrow power slider (17u) on the left, 0.52H → 0.85H
 *  - mini-ball columns (r≈7u, step 22u) in the gutters beside the felt
 */
class Layout(val screenW: Int, val screenH: Int) {

    /** dp-ish unit (design reference width 360dp). */
    val u: Float = screenW / 360f

    val topBarH = 100f * u
    val railW = screenW * 0.035f

    // felt rect (screen px)
    var feltW: Float = screenW * 0.68f
    var feltH: Float = feltW * 2f
    var feltLeft: Float
    var feltTop: Float
    val feltRight: Float get() = feltLeft + feltW
    val feltBottom: Float get() = feltTop + feltH
    val feltCx: Float get() = feltLeft + feltW / 2f

    /** screen px per table unit (getter: feltW may shrink in init to fit height). */
    val scale: Float get() = feltW / PhysicsEngine.TABLE_W

    // power slider (left side, mid-screen like Plato)
    val sliderCx = screenW * 0.075f
    val sliderW = 17f * u
    val sliderLeft = sliderCx - sliderW / 2f
    val sliderRight = sliderCx + sliderW / 2f
    val sliderTop = screenH * 0.52f
    val sliderBottom = screenH * 0.85f
    val sliderH = sliderBottom - sliderTop

    // right-side controls (small, vertically centred)
    val ctrlCx = screenW * 0.930f
    val ctrlR = 15f * u
    val eyeCx = ctrlCx;      val eyeCy = screenH * 0.495f
    val eyeR = 14f * u
    val spinCx = ctrlCx;     val spinCy = screenH * 0.560f
    val spinR = 16f * u
    val aimLabelY = screenH * 0.655f
    val btnUpCx = ctrlCx;    val btnUpCy = screenH * 0.725f
    val btnDownCx = ctrlCx;  val btnDownCy = screenH * 0.805f

    // gutter mini-ball columns
    val miniR = 7f * u
    val miniStep = 22f * u
    val leftColX: Float get() = feltLeft - railW - 20f * u
    val rightColX: Float get() = feltRight + railW + 20f * u
    val colTopY: Float get() = feltTop + 4f * u

    // small menu (exit) button, top-left inside the HUD bar
    val menuIcon = RectF(10f * u, topBarH * 0.29f, 10f * u + 42f * u, topBarH * 0.29f + 42f * u)

    // HUD (versus) top bar — Plato-like proportions
    val avatarR = 18f * u
    val p1AvatarX = screenW * 0.79f
    val p2AvatarX = screenW * 0.21f
    val avatarCy = topBarH * 0.56f
    val badgeW = 30f * u
    val badgeH = 19f * u
    val turnPillW = 106f * u
    val turnPillH = 21f * u
    val turnPillY = topBarH * 0.885f

    // game-over overlay
    val panelRect = RectF(
        screenW * 0.10f, screenH * 0.26f,
        screenW * 0.90f, screenH * 0.70f,
    )
    val restartBtn = RectF(screenW * 0.52f, screenH * 0.575f, screenW * 0.86f, screenH * 0.645f)
    val menuBtn = RectF(screenW * 0.14f, screenH * 0.575f, screenW * 0.48f, screenH * 0.645f)

    // spin panel overlay
    val spinPanelRect = RectF(
        screenW * 0.06f, screenH * 0.22f,
        screenW * 0.94f, screenH * 0.78f,
    )
    val spinBigCx: Float get() = screenW * 0.5f
    val spinBigCy: Float get() = spinPanelRect.top + spinPanelRect.height() * 0.32f
    val spinBigR: Float get() = screenW * 0.19f
    val presetsY: Float get() = spinPanelRect.top + spinPanelRect.height() * 0.66f
    val presetR: Float get() = screenW * 0.052f
    val closeBtn = RectF(
        screenW * 0.30f, spinPanelRect.bottom - 16f * u - 36f * u,
        screenW * 0.70f, spinPanelRect.bottom - 16f * u,
    )

    init {
        val availH = screenH - topBarH - screenH * 0.045f
        if (feltH > availH) {
            feltH = availH
            feltW = feltH / 2f
        }
        feltLeft = (screenW - feltW) / 2f
        feltTop = topBarH + (availH - feltH) / 2f + screenH * 0.010f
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

    companion object {
        /** Packs a short Persian hint into ≤3 lines that fit the side gutter. */
        fun wrapHint(text: String, maxChars: Int = 9): List<String> {
            val words = text.split(" ").filter { it.isNotEmpty() }
            val lines = ArrayList<String>()
            var cur = ""
            for (w in words) {
                val cand = if (cur.isEmpty()) w else "$cur $w"
                if (cand.length <= maxChars) cur = cand
                else {
                    if (cur.isNotEmpty()) lines.add(cur)
                    cur = w
                }
            }
            if (cur.isNotEmpty()) lines.add(cur)
            return lines
        }
    }
}
