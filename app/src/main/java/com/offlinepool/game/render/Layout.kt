package com.offlinepool.game.render

import android.graphics.RectF
import com.offlinepool.game.physics.PhysicsEngine
import com.offlinepool.game.physics.Vec2
import kotlin.math.min

/**
 * Shared screen-space geometry, used by BOTH the renderer and the input
 * controller so hit areas always match what is drawn.
 *
 * EVERYTHING on the table screen derives from W = the green felt width,
 * through the named constants below (reference screen 1080x2400, W = 666).
 * Set [Companion.DEBUG_LAYOUT] to true to draw red outlines of every zone.
 */
class Layout(val screenW: Int, val screenH: Int) {

    companion object {
        // -------------------------------------------------- debug
        /** true → red outlines of all zones (verify no overlaps). */
        const val DEBUG_LAYOUT = false

        // -------------------------------------------------- table band (× screen height)
        const val TABLE_TOP_FRAC = 0.232f      // frame top edge (ref: y=557/2400)
        const val TABLE_BOTTOM_FRAC = 0.850f   // frame bottom edge

        // -------------------------------------------------- felt + frame (× W)
        const val FELT_W_FRAC = 0.6167f        // W vs screen width (frame = 1.216W)
        const val FELT_H_MULT = 2.02f          // felt height = 2.02W
        const val RAIL_SIDE_MULT = 0.108f      // left/right rail thickness
        const val RAIL_CAP_MULT = 0.092f       // top/bottom rail thickness
        const val CORNER_PLATE_W = 0.150f      // light-metal plate at each corner
        const val CORNER_PLATE_H = 0.135f

        // -------------------------------------------------- pockets (× W) — capture == visual
        const val POCKET_CORNER_R = 0.070f     // centred exactly on the felt corner
        const val POCKET_SIDE_R = 0.050f
        const val POCKET_SIDE_OUT = 0.040f     // centre outside the felt edge

        // -------------------------------------------------- head string / rack (× felt height)
        const val HEAD_STRING_FRAC = 0.75f     // faint line across the felt
        const val RACK_APEX_FRAC = 0.25f       // apex row (physics world y)
        const val CUE_START_FRAC = 0.77f       // cue ball start (centre line)

        // -------------------------------------------------- power bar (× screen)
        const val POWER_X0_FRAC = 0.03f
        const val POWER_X1_FRAC = 0.09f
        const val POWER_Y0_FRAC = 0.53f
        const val POWER_Y1_FRAC = 0.83f

        // -------------------------------------------------- items star (left gutter)
        const val ITEMS_CY_FRAC = 0.50f
        const val ITEMS_R_MULT = 0.048f        // × W

        // -------------------------------------------------- right column (× screen / × W)
        const val COL_CX_FRAC = 0.930f         // column centre x
        const val EYE_R_MULT = 0.068f          // × W
        const val EYE_CY_FRAC = 0.50f
        const val SPIN_R_MULT = 0.080f
        const val SPIN_CY_FRAC = 0.56f
        const val AIM_LABEL_CY_FRAC = 0.645f   // «هدف دقیق»
        const val FINE_Y0_FRAC = 0.68f         // buttons zone top
        const val FINE_Y1_FRAC = 0.83f         // buttons zone bottom
        const val FINE_W_MULT = 0.120f         // button width  (80 px @ ref)
        const val FINE_H_MULT = 0.2327f        // button height (155 px @ ref)

        // -------------------------------------------------- hint (right gutter, above eye)
        const val HINT_SIZE_MULT = 0.030f      // × W
        const val HINT_LINE1_CY_FRAC = 0.435f
        const val HINT_LINE2_CY_FRAC = 0.462f
        const val HINT_RIGHT_FRAC = 0.985f     // right-align edge
        const val HINT_MAX_CHARS = 11

        // -------------------------------------------------- mini-ball trays
        const val MINI_D_MULT = 0.040f         // icon diameter × W
        const val MINI_STEP_MULT = 0.052f      // vertical pitch × W
        const val TRAY_TOP_MULT = 0.050f       // first icon below the frame top × W

        // -------------------------------------------------- top bar
        const val AVATAR_D_MULT = 0.15f        // × W
        const val AVATAR_CY_FRAC = 0.075f      // × screen height
        const val P1_X_FRAC = 0.79f            // right (RTL first player)
        const val P2_X_FRAC = 0.21f
        const val BADGE_W_MULT = 0.105f
        const val BADGE_H_MULT = 0.062f
        const val PILL_W_MULT = 0.42f
        const val PILL_H_MULT = 0.085f
        const val MENU_ICON_MULT = 0.15f       // × W, square, top-left

        /** Packs a short Persian hint into ≤2 lines that fit the side gutter. */
        fun wrapHint(text: String, maxChars: Int = HINT_MAX_CHARS): List<String> {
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
            return lines.take(2)
        }
    }

    /** dp-ish unit for text sizes (design width 360). */
    val u: Float = screenW / 360f

    // ------------------------------------------------------------- table frame
    val W: Float = min(
        screenW * FELT_W_FRAC,
        (screenH * (TABLE_BOTTOM_FRAC - TABLE_TOP_FRAC)) / (FELT_H_MULT + 2 * RAIL_CAP_MULT),
    )
    val railW = RAIL_SIDE_MULT * W          // left/right rails (legacy name)
    val railCapW = RAIL_CAP_MULT * W        // top/bottom rails

    val feltW = W
    val feltH = FELT_H_MULT * W
    val feltLeft = (screenW - W) / 2f
    val feltRight = feltLeft + feltW
    val feltCx = feltLeft + feltW / 2f

    val frameLeft = feltLeft - railW
    val frameRight = feltRight + railW
    val frameH = feltH + 2 * railCapW
    private val bandTop = screenH * TABLE_TOP_FRAC
    private val bandH = screenH * (TABLE_BOTTOM_FRAC - TABLE_TOP_FRAC)
    val frameTop = bandTop + (bandH - frameH) / 2f
    val frameBottom = frameTop + frameH
    val feltTop = frameTop + railCapW
    val feltBottom = feltTop + feltH

    /** Dark HUD backdrop ends where the table begins. */
    val topBarH = bandTop

    /** screen px per table unit. */
    val scale: Float get() = feltW / PhysicsEngine.TABLE_W

    // ------------------------------------------------------------- controls
    val sliderCx = screenW * (POWER_X0_FRAC + POWER_X1_FRAC) / 2f
    val sliderW = screenW * (POWER_X1_FRAC - POWER_X0_FRAC)
    val sliderLeft = screenW * POWER_X0_FRAC
    val sliderRight = screenW * POWER_X1_FRAC
    val sliderTop = screenH * POWER_Y0_FRAC
    val sliderBottom = screenH * POWER_Y1_FRAC
    val sliderH = sliderBottom - sliderTop

    val itemsCx = sliderCx
    val itemsCy = screenH * ITEMS_CY_FRAC
    val itemsR = ITEMS_R_MULT * W

    val ctrlCx = screenW * COL_CX_FRAC
    val eyeCx = ctrlCx
    val eyeCy = screenH * EYE_CY_FRAC
    val eyeR = EYE_R_MULT * W
    val spinCx = ctrlCx
    val spinCy = screenH * SPIN_CY_FRAC
    val spinR = SPIN_R_MULT * W
    val aimLabelY = screenH * AIM_LABEL_CY_FRAC

    private val fineH = FINE_H_MULT * W
    private val fineW = FINE_W_MULT * W
    val btnUpRect = RectF(
        ctrlCx - fineW / 2f, screenH * FINE_Y0_FRAC,
        ctrlCx + fineW / 2f, screenH * FINE_Y0_FRAC + fineH,
    )
    val btnDownRect = RectF(
        ctrlCx - fineW / 2f, screenH * FINE_Y1_FRAC - fineH,
        ctrlCx + fineW / 2f, screenH * FINE_Y1_FRAC,
    )
    val btnUpCx = btnUpRect.centerX()
    val btnUpCy = btnUpRect.centerY()
    val btnDownCx = btnDownRect.centerX()
    val btnDownCy = btnDownRect.centerY()

    val hintSize = HINT_SIZE_MULT * W
    val hintLine1Y = screenH * HINT_LINE1_CY_FRAC
    val hintLine2Y = screenH * HINT_LINE2_CY_FRAC
    val hintRightX = screenW * HINT_RIGHT_FRAC

    // ------------------------------------------------------------- trays
    val miniR = MINI_D_MULT * W / 2f
    val miniStep = MINI_STEP_MULT * W
    val colTopY = frameTop + TRAY_TOP_MULT * W
    val leftColX = frameLeft / 2f
    val rightColX = screenW - (screenW - frameRight) / 2f

    // ------------------------------------------------------------- HUD
    val avatarR = AVATAR_D_MULT * W / 2f
    val p1AvatarX = screenW * P1_X_FRAC
    val p2AvatarX = screenW * P2_X_FRAC
    val avatarCy = screenH * AVATAR_CY_FRAC
    val badgeW = BADGE_W_MULT * W
    val badgeH = BADGE_H_MULT * W
    val turnPillW = PILL_W_MULT * W
    val turnPillH = PILL_H_MULT * W
    val turnPillY = avatarCy + avatarR + turnPillH * 0.85f

    val menuIcon = RectF(
        2f * u, avatarCy - MENU_ICON_MULT * W / 2f,
        2f * u + MENU_ICON_MULT * W, avatarCy + MENU_ICON_MULT * W / 2f,
    )

    // ------------------------------------------------------------- overlays
    val panelRect = RectF(
        screenW * 0.10f, screenH * 0.26f,
        screenW * 0.90f, screenH * 0.70f,
    )
    val restartBtn = RectF(screenW * 0.52f, screenH * 0.575f, screenW * 0.86f, screenH * 0.645f)
    val menuBtn = RectF(screenW * 0.14f, screenH * 0.575f, screenW * 0.48f, screenH * 0.645f)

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

    // ------------------------------------------------------------- conversions
    fun wx(x: Float): Float = feltLeft + x * scale
    fun wy(y: Float): Float = feltTop + y * scale
    fun ss(len: Float): Float = len * scale

    fun toWorld(screenX: Float, screenY: Float): Vec2 =
        Vec2((screenX - feltLeft) / scale, (screenY - feltTop) / scale)

    /** Felt rect padded by the wooden rails (side/cap differ). */
    fun outerRect(): RectF = RectF(frameLeft, frameTop, frameRight, frameBottom)
}
