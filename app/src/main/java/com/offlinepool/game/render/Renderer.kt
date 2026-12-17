package com.offlinepool.game.render

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.offlinepool.game.FaNum
import com.offlinepool.game.game.GameWorld
import com.offlinepool.game.game.VersusMode
import com.offlinepool.game.physics.Ball
import com.offlinepool.game.physics.PhysicsEngine
import com.offlinepool.game.physics.Vec2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * All drawing: felt + wooden rails + 6 pockets, procedurally drawn balls
 * (colors / stripes / Persian numerals), aim ghost-ball preview (togglable
 * with the eye button), cue stick, power slider, fine-aim buttons, spin pad,
 * HUD (Persian, RTL) — timed bar or versus avatars + badges + turn pill —,
 * mini-ball columns, hint text, event banner, spin panel, ball-in-hand
 * magnifier, popups and the game-over / win overlay.
 */
class Renderer {

    // ------------------------------------------------------------ paints
    private val woodPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val woodEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFF1C1108.toInt(); strokeWidth = 3f
    }
    private val feltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF237A47.toInt() }
    private val feltHiPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val headLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); alpha = 26; strokeWidth = 2f
    }
    private val spotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); alpha = 70 }
    private val sightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFE9B8.toInt() }

    private val pocketRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1A120B.toInt() }
    private val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0B0B09.toInt() }

    // light-metal corner plates on the wooden frame
    private val metalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFC9CED6.toInt() }
    private val metalEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFF8A919C.toInt(); strokeWidth = 2f
    }

    // items star button (inert in this build)
    private val itemsBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x51000000.toInt() }
    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD54F.toInt() }
    private val starPath = Path()

    // rectangular fine-aim buttons (dark, chevron)
    private val rectBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF215151B.toInt() }
    private val rectBtnPressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF13A3A46.toInt() }
    private val rectBtnStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFF3C3C48.toInt(); strokeWidth = 1.5f
    }
    private val chevronPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        color = 0xFFE8E8EE.toInt(); strokeWidth = 4f
    }
    private val chevronPath = Path()

    // layout debug overlay
    private val debugPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFFFF1744.toInt(); strokeWidth = 2f
    }

    private val ballShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x5A000000.toInt() }
    private val ballWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF7F3E8.toInt() }
    private val numberDiscPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF7F3E8.toInt() }
    private val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); alpha = 120 }
    private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF151515.toInt()
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val fillCache = HashMap<Int, Paint>()

    private val aimLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xE6FFFFFF.toInt(); strokeWidth = 2.4f
        pathEffect = DashPathEffect(floatArrayOf(9f, 8f), 0f)
    }
    private val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xB3FFFFFF.toInt(); strokeWidth = 2.2f
    }
    private val objLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFEB3B.toInt(); strokeWidth = 2.6f
    }
    private val deflectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x96FFFFFF.toInt(); strokeWidth = 2f
    }
    private val cueShaftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8A5A2B.toInt(); strokeCap = Paint.Cap.ROUND
    }
    private val cueFrontPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD9B380.toInt(); strokeCap = Paint.Cap.ROUND
    }
    private val cueFerrulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF2EFE4.toInt(); strokeCap = Paint.Cap.ROUND
    }
    private val cueTipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF5C7FB8.toInt(); strokeCap = Paint.Cap.ROUND
    }

    private val sliderTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3C000000.toInt() }
    private val sliderBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0x66FFFFFF.toInt(); strokeWidth = 2f
    }
    private val sliderGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xB3FFD54F.toInt(); strokeWidth = 4f
    }
    private val sliderFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF66BB6A.toInt() }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F5F5.toInt() }
    private val knobBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFF546E7A.toInt(); strokeWidth = 2.5f
    }

    private val btnFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B5E20.toInt() }
    private val btnPressedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF4CAF50.toInt() }
    private val btnStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFFA5D6A7.toInt(); strokeWidth = 2.5f
    }
    private val trianglePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val trianglePath = Path()

    private val spinPadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF2EFE4.toInt() }
    private val spinPadBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFF90A4AE.toInt(); strokeWidth = 2.5f
    }
    private val spinCrossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF37474F.toInt(); alpha = 45; strokeWidth = 1.5f
    }
    private val spinDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE53935.toInt() }

    // eye button
    private val eyeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.6f; strokeCap = Paint.Cap.ROUND
        color = 0xFFE8F2EC.toInt()
    }
    private val eyePupilPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8F2EC.toInt() }
    private val eyeOffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.6f; strokeCap = Paint.Cap.ROUND
        color = 0xFF78908A.toInt()
    }
    private val eyeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x51000000.toInt() }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD7E8DC.toInt(); textAlign = Paint.Align.CENTER
    }
    private val hudBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD9041A14.toInt() }
    private val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFD54F.toInt(); textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val timerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.RIGHT
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val highPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFB0BEC5.toInt(); alpha = 210; textAlign = Paint.Align.CENTER
    }
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        setShadowLayer(5f, 0f, 2f, 0x99000000)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFD7E8DC.toInt(); textAlign = Paint.Align.CENTER
        setShadowLayer(4f, 0f, 1f, 0x88000000)
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f; color = 0xFFA5D6A7.toInt()
    }
    private val ghostFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x59FFFFFF.toInt()
    }
    private val menuBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xAA000000.toInt() }
    private val menuLinesPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); strokeWidth = 2.5f; strokeCap = Paint.Cap.ROUND
    }

    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3000000.toInt() }
    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF20D2A1C.toInt() }
    private val panelStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFFFFD54F.toInt(); strokeWidth = 3f
    }
    private val overTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFD54F.toInt(); textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val overTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val overRecordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFB0BEC5.toInt(); textAlign = Paint.Align.CENTER
    }
    private val restartBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2E7D32.toInt() }
    private val menuBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF37474F.toInt() }

    // versus HUD
    private val avatarFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val avatarStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFFFFFFFF.toInt(); strokeWidth = 2.2f
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val avatarTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val turnPillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val turnTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    // banner (dark pill, top-centre of the table)
    private val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6000000.toInt() }
    private val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    // mini-ball columns
    private val miniDimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1A231E.toInt() }
    private val miniDimRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xFF39493F.toInt(); strokeWidth = 1.5f
    }

    // ball-in-hand magnifier
    private val magnifierRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = 0xAAFFFFFF.toInt(); strokeWidth = 2.5f
    }

    private val circlePath = Path()
    private val ovalPath = RectF()
    private var shaderKey = 0L

    // ------------------------------------------------------------- draw

    fun draw(c: Canvas, world: GameWorld) {
        val l = world.layout ?: return
        val key = l.screenW * 100000L + l.screenH
        if (key != shaderKey) {
            buildShaders(l)
            shaderKey = key
        }

        c.drawColor(0xFF0A1712.toInt())
        drawWood(c, l)
        drawFelt(c, l)
        drawSights(c, l)
        drawPockets(c, world, l)
        drawSinkingBalls(c, world, l)
        drawBalls(c, world, l)
        drawAimAndCue(c, world, l)
        drawPlacing(c, world, l)
        drawControls(c, world, l)
        drawHud(c, world, l)
        drawVersusSideInfo(c, world, l)
        drawPopups(c, world, l)
        drawBanner(c, world, l)
        drawToasts(c, world, l)
        if (Layout.DEBUG_LAYOUT) drawDebugLayout(c, world, l)
        if (world.spinPanelOpen) drawSpinPanel(c, world, l)
        if (world.state == GameWorld.State.GAME_OVER) drawGameOver(c, world, l)
    }

    private fun buildShaders(l: Layout) {
        woodPaint.shader = LinearGradient(
            0f, l.frameTop, 0f, l.frameBottom,
            0xFF7A4E28.toInt(), 0xFF3E2410.toInt(), Shader.TileMode.CLAMP,
        )
        // VERY subtle lighter centre — no visible rings
        feltHiPaint.shader = RadialGradient(
            l.feltCx, l.feltTop + l.feltH * 0.5f, l.feltW * 0.75f,
            intArrayOf(0x12FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP,
        )
    }

    // -------------------------------------------------------------- table

    private fun drawWood(c: Canvas, l: Layout) {
        val outer = l.outerRect()
        c.drawRoundRect(outer, l.railW * 0.9f, l.railW * 0.9f, woodPaint)
        c.drawRoundRect(outer, l.railW * 0.9f, l.railW * 0.9f, woodEdgePaint)

        // thin light-metal plate at each frame corner
        val pw = Layout.CORNER_PLATE_W * l.W
        val ph = Layout.CORNER_PLATE_H * l.W
        val corners = arrayOf(
            l.frameLeft to l.frameTop, l.frameRight - pw to l.frameTop,
            l.frameLeft to l.frameBottom - ph, l.frameRight - pw to l.frameBottom - ph,
        )
        for ((x, y) in corners) {
            val r = RectF(x, y, x + pw, y + ph)
            c.drawRoundRect(r, 6f * l.u, 6f * l.u, metalPaint)
            c.drawRoundRect(r, 6f * l.u, 6f * l.u, metalEdgePaint)
        }
    }

    private fun drawFelt(c: Canvas, l: Layout) {
        val felt = RectF(l.feltLeft, l.feltTop, l.feltRight, l.feltBottom)
        c.drawRect(felt, feltPaint)
        c.drawRect(felt, feltHiPaint)
        // head string + foot spot
        c.drawLine(
            l.wx(0f), l.wy(PhysicsEngine.TABLE_H * Layout.HEAD_STRING_FRAC),
            l.wx(PhysicsEngine.TABLE_W), l.wy(PhysicsEngine.TABLE_H * Layout.HEAD_STRING_FRAC),
            headLinePaint,
        )
        c.drawCircle(l.wx(50f), l.wy(PhysicsEngine.TABLE_H * Layout.RACK_APEX_FRAC), l.ss(1.4f), spotPaint)
        c.drawCircle(l.wx(50f), l.wy(PhysicsEngine.TABLE_H * Layout.HEAD_STRING_FRAC), l.ss(1.4f), spotPaint)
    }

    private fun drawSights(c: Canvas, l: Layout) {
        val r = 1.1f * l.u
        val longFractions = floatArrayOf(0.125f, 0.25f, 0.375f, 0.625f, 0.75f, 0.875f)
        val shortFractions = floatArrayOf(0.25f, 0.5f, 0.75f)
        for (f in longFractions) {
            val sy = l.wy(PhysicsEngine.TABLE_H * f)
            c.drawCircle(l.feltLeft - l.railW * 0.5f, sy, r, sightPaint)
            c.drawCircle(l.feltRight + l.railW * 0.5f, sy, r, sightPaint)
        }
        for (f in shortFractions) {
            val sx = l.wx(PhysicsEngine.TABLE_W * f)
            c.drawCircle(sx, l.feltTop - l.railW * 0.5f, r, sightPaint)
            c.drawCircle(sx, l.feltBottom + l.railW * 0.5f, r, sightPaint)
        }
    }

    private fun drawPockets(c: Canvas, world: GameWorld, l: Layout) {
        // drawn radius == physics capture radius (POCKET_*_R × W)
        for (p in world.physics.pockets) {
            val cx = l.wx(p.x)
            val cy = l.wy(p.y)
            val r = l.ss(p.r)
            c.drawCircle(cx, cy, r * 1.07f, pocketRingPaint)
            c.drawCircle(cx, cy, r * 0.97f, holePaint)
        }
    }

    // -------------------------------------------------------------- balls

    private fun drawSinkingBalls(c: Canvas, world: GameWorld, l: Layout) {
        for (b in world.balls) {
            if (b.onTable || b.sinkAnim <= 0f) continue
            drawBallBody(c, b, l, b.sinkAnim)
        }
    }

    private fun drawBalls(c: Canvas, world: GameWorld, l: Layout) {
        for (b in world.balls) {
            if (!b.onTable) continue
            drawBallBody(c, b, l, 1f)
        }
    }

    private fun fillFor(color: Int): Paint =
        fillCache.getOrPut(color) { Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color } }

    private fun drawBallBody(c: Canvas, b: Ball, l: Layout, scaleK: Float) {
        val cx = l.wx(b.pos.x)
        val cy = l.wy(b.pos.y)
        val r = l.ss(b.radius) * (0.35f + 0.65f * scaleK)
        if (r < 1f) return

        if (scaleK >= 1f) {
            c.drawCircle(cx + r * 0.14f, cy + r * 0.20f, r * 1.04f, ballShadowPaint)
        }

        if (b.isStripe || b.isCue) {
            c.drawCircle(cx, cy, r, ballWhitePaint)
        } else {
            c.drawCircle(cx, cy, r, fillFor(b.baseColor))
        }

        if (b.isStripe) {
            c.save()
            circlePath.reset()
            circlePath.addCircle(cx, cy, r * 0.995f, Path.Direction.CW)
            c.clipPath(circlePath)
            val deg = Math.toDegrees(b.rot.toDouble()).toFloat() % 360f
            c.rotate(deg, cx, cy)
            val bandH = r * 1.20f
            c.drawRect(cx - r, cy - bandH / 2f, cx + r, cy + bandH / 2f, fillFor(b.baseColor))
            c.restore()
        }

        if (!b.isCue) {
            val nr = r * 0.46f
            c.drawCircle(cx, cy, nr, numberDiscPaint)
            numberPaint.textSize = r * 0.64f
            drawTextCentered(c, FaNum.digits(b.id), cx, cy, numberPaint)
        }

        c.drawCircle(cx - r * 0.34f, cy - r * 0.38f, r * 0.24f, glossPaint)
    }

    // -------------------------------------------------------- aim + cue stick

    private fun drawAimAndCue(c: Canvas, world: GameWorld, l: Layout) {
        val st = world.state
        if (st != GameWorld.State.AIMING && st != GameWorld.State.CHARGING &&
            st != GameWorld.State.SHOOTING
        ) return
        val cueB = world.cue ?: return
        if (!cueB.onTable) return

        val dirX = cos(world.aimAngle)
        val dirY = sin(world.aimAngle)
        val dir = Vec2(dirX, dirY)
        val cast = world.physics.castRay(cueB.pos, dir, cueB, world.balls)

        val cx = l.wx(cueB.pos.x)
        val cy = l.wy(cueB.pos.y)

        // aim line + ghost ball (eye button can hide these; cue stick stays)
        if (world.aimVisible) {
            val gx = l.wx(cast.gx)
            val gy = l.wy(cast.gy)
            c.drawLine(cx, cy, gx, gy, aimLinePaint)
            c.drawCircle(gx, gy, l.ss(PhysicsEngine.BALL_R), ghostPaint)

            if (cast.hit != null) {
                val objLen = l.ss(30f)
                c.drawLine(gx, gy, gx + cast.odx * objLen, gy + cast.ody * objLen, objLinePaint)
                // cue-ball deflection (tangent line)
                val dot = dirX * cast.odx + dirY * cast.ody
                var tx = dirX - cast.odx * dot
                var ty = dirY - cast.ody * dot
                val tl = sqrt(tx * tx + ty * ty)
                if (tl > 0.12f) {
                    tx /= tl; ty /= tl
                    val defLen = l.ss(18f)
                    c.drawLine(gx, gy, gx + tx * defLen, gy + ty * defLen, deflectPaint)
                }
            }
        }

        // ---- cue stick (drawn behind the cue ball, pulls back with power)
        val basePull = PhysicsEngine.BALL_R * 1.3f + 3f
        val pull = if (st == GameWorld.State.SHOOTING) {
            basePull + world.power * 58f * (world.shootAnim / 0.10f).coerceIn(0f, 1f)
        } else {
            basePull + world.power * 58f
        }
        val tipX = cueB.pos.x - dirX * pull
        val tipY = cueB.pos.y - dirY * pull

        seg(c, l, tipX, tipY, dirX, dirY, 0f, 5f, cueTipPaint, 2.6f)
        seg(c, l, tipX, tipY, dirX, dirY, 5f, 10f, cueFerrulePaint, 2.4f)
        seg(c, l, tipX, tipY, dirX, dirY, 10f, 36f, cueFrontPaint, 2.2f)
        seg(c, l, tipX, tipY, dirX, dirY, 36f, 118f, cueShaftPaint, 3.2f)
    }

    private fun seg(
        c: Canvas, l: Layout,
        tipX: Float, tipY: Float, dirX: Float, dirY: Float,
        from: Float, to: Float, p: Paint, widthUnits: Float,
    ) {
        val x0 = l.wx(tipX - dirX * from)
        val y0 = l.wy(tipY - dirY * from)
        val x1 = l.wx(tipX - dirX * to)
        val y1 = l.wy(tipY - dirY * to)
        p.strokeWidth = l.ss(widthUnits)
        c.drawLine(x0, y0, x1, y1, p)
    }

    // ------------------------------------------------------------ placing

    private fun drawPlacing(c: Canvas, world: GameWorld, l: Layout) {
        if (world.state != GameWorld.State.PLACING) return
        val pulse = 1f + 0.10f * sin(world.animClock * 6f)
        val cx = l.wx(world.placePos.x)
        val cy = l.wy(world.placePos.y)
        val r = l.ss(PhysicsEngine.BALL_R) * pulse
        c.drawCircle(cx, cy, l.ss(PhysicsEngine.BALL_R), ghostFillPaint)
        ringPaint.color = if (world.placeValid) 0xFFA5D6A7.toInt() else 0xFFE57373.toInt()
        c.drawCircle(cx, cy, r, ringPaint)

        hintPaint.textSize = 14f * l.u
        hintPaint.alpha = (150 + 80 * sin(world.animClock * 4f).toDouble()).toInt().coerceIn(0, 255)
        drawTextCentered(
            c, "جای توپ سفید را انتخاب کنید", l.screenW * 0.5f, l.screenH * 0.925f, hintPaint,
        )

        // magnified cue ball while dragging (above the table, clear of pill/banner)
        if (world.ballInHandDrag) {
            val mx = l.screenW * 0.5f
            val mr = 24f * l.u
            val my = (l.frameTop - l.railCapW - 16f * l.u)
                .coerceAtLeast(l.turnPillY + l.turnPillH / 2f + mr + 6f * l.u)
            c.drawCircle(mx, my, mr, ballWhitePaint)
            c.drawCircle(mx - mr * 0.34f, my - mr * 0.38f, mr * 0.24f, glossPaint)
            c.drawCircle(mx, my, mr, magnifierRingPaint)
            trianglePath.reset()
            trianglePath.moveTo(mx, my + mr + 4f * l.u)
            trianglePath.lineTo(mx - 6f * l.u, my + mr + 12f * l.u)
            trianglePath.lineTo(mx + 6f * l.u, my + mr + 12f * l.u)
            trianglePath.close()
            c.drawPath(trianglePath, magnifierRingPaint)
        }
    }

    // ----------------------------------------------------------- controls

    private fun drawControls(c: Canvas, world: GameWorld, l: Layout) {
        val charging = world.state == GameWorld.State.CHARGING

        // ---- power slider (left)
        val track = RectF(l.sliderLeft, l.sliderTop, l.sliderRight, l.sliderBottom)
        val rad = l.sliderW / 2f
        c.drawRoundRect(track, rad, rad, sliderTrackPaint)
        if (charging) c.drawRoundRect(track, rad, rad, sliderGlowPaint)
        if (world.power > 0.003f) {
            val knobY = l.sliderTop + world.power * l.sliderH
            val fill = RectF(l.sliderLeft, l.sliderTop, l.sliderRight, knobY)
            sliderFillPaint.color = colorLerp(0xFF66BB6A.toInt(), 0xFFE53935.toInt(), world.power)
            if (knobY - l.sliderTop > rad) {
                c.drawRoundRect(fill, rad, rad, sliderFillPaint)
            } else {
                c.drawRect(fill, sliderFillPaint)
            }
        }
        c.drawRoundRect(track, rad, rad, sliderBorderPaint)
        val ky = l.sliderTop + world.power * l.sliderH
        val kr = l.sliderW * 0.72f
        c.drawCircle(l.sliderCx, ky, kr, knobPaint)
        c.drawCircle(l.sliderCx, ky, kr, knobBorderPaint)
        // («قدرت» label omitted: it would overlap the items star at y=50%)

        // ---- items star button (left gutter, inert)
        drawItemsStar(c, l)

        // ---- eye button (right, above the spin ball)
        drawEyeButton(c, world, l)

        // ---- fine aim buttons (dark rounded rectangles with chevrons)
        drawRectButton(c, l.btnUpRect, world.input.fineUpPressed, true, l)
        drawRectButton(c, l.btnDownRect, world.input.fineDownPressed, false, l)
        labelPaint.textSize = Layout.HINT_SIZE_MULT * 1.05f * l.W
        drawTextCentered(c, "هدف دقیق", l.ctrlCx, l.aimLabelY, labelPaint)

        // ---- spin pad (right) — opens the spin panel
        c.drawCircle(l.spinCx, l.spinCy, l.spinR, spinPadPaint)
        c.drawCircle(l.spinCx, l.spinCy, l.spinR, spinPadBorderPaint)
        c.drawLine(
            l.spinCx - l.spinR * 0.78f, l.spinCy,
            l.spinCx + l.spinR * 0.78f, l.spinCy, spinCrossPaint,
        )
        c.drawLine(
            l.spinCx, l.spinCy - l.spinR * 0.78f,
            l.spinCx, l.spinCy + l.spinR * 0.78f, spinCrossPaint,
        )
        val dotR = l.spinR * 0.24f
        val dx = world.spin.x * l.spinR * 0.62f
        val dy = -world.spin.y * l.spinR * 0.62f
        c.drawCircle(l.spinCx + dx, l.spinCy + dy, dotR, spinDotPaint)

        // ---- menu icon (top-left)
        c.drawRoundRect(l.menuIcon, 10f * l.u, 10f * l.u, menuBgPaint)
        val mx = (l.menuIcon.left + l.menuIcon.right) / 2f
        val iw = (l.menuIcon.right - l.menuIcon.left) * 0.52f
        var ly = l.menuIcon.centerY() - 8f * l.u
        for (i in 0..2) {
            c.drawLine(mx - iw, ly, mx + iw, ly, menuLinesPaint)
            ly += 8f * l.u
        }
    }

    /** Five-point gold star in a dark disc (no behaviour in this build). */
    private fun drawItemsStar(c: Canvas, l: Layout) {
        val cx = l.itemsCx
        val cy = l.itemsCy
        val r = l.itemsR
        c.drawCircle(cx, cy, r, itemsBgPaint)
        starPath.reset()
        for (i in 0 until 10) {
            val ang = Math.PI / 2 * 3 + i * Math.PI / 5
            val rad = if (i % 2 == 0) r * 0.72f else r * 0.32f
            val px = cx + rad * kotlin.math.cos(ang).toFloat()
            val py = cy + rad * kotlin.math.sin(ang).toFloat()
            if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
        }
        starPath.close()
        c.drawPath(starPath, starPaint)
    }

    private fun drawEyeButton(c: Canvas, world: GameWorld, l: Layout) {
        val on = world.aimVisible
        val cx = l.eyeCx
        val cy = l.eyeCy
        val r = l.eyeR
        c.drawCircle(cx, cy, r, eyeBgPaint)
        val stroke = if (on) eyeStrokePaint else eyeOffPaint
        ovalPath.set(cx - r * 0.82f, cy - r * 0.52f, cx + r * 0.82f, cy + r * 0.52f)
        c.drawOval(ovalPath, stroke)
        c.drawCircle(cx, cy, r * 0.26f, if (on) eyePupilPaint else eyeOffPaint)
        if (!on) {
            c.drawLine(cx - r * 0.8f, cy + r * 0.62f, cx + r * 0.8f, cy - r * 0.62f, eyeOffPaint)
        }
    }

    private fun drawRectButton(c: Canvas, rf: RectF, pressed: Boolean, up: Boolean, l: Layout) {
        c.drawRoundRect(rf, 8f * l.u, 8f * l.u, if (pressed) rectBtnPressedPaint else rectBtnPaint)
        c.drawRoundRect(rf, 8f * l.u, 8f * l.u, rectBtnStrokePaint)
        val cx = rf.centerX()
        val cy = rf.centerY()
        val s = rf.height() * 0.16f
        chevronPath.reset()
        if (up) {
            chevronPath.moveTo(cx - s, cy + s * 0.5f)
            chevronPath.lineTo(cx, cy - s * 0.5f)
            chevronPath.lineTo(cx + s, cy + s * 0.5f)
        } else {
            chevronPath.moveTo(cx - s, cy - s * 0.5f)
            chevronPath.lineTo(cx, cy + s * 0.5f)
            chevronPath.lineTo(cx + s, cy - s * 0.5f)
        }
        c.drawPath(chevronPath, chevronPaint)
    }

    // ---------------------------------------------------------------- HUD

    private fun drawHud(c: Canvas, world: GameWorld, l: Layout) {
        when (val m = world.mode) {
            is VersusMode -> drawVersusHud(c, m, l)
            else -> drawTimedHud(c, world, l)
        }
    }

    private fun drawTimedHud(c: Canvas, world: GameWorld, l: Layout) {
        c.drawRect(0f, 0f, l.screenW.toFloat(), l.topBarH, hudBgPaint)
        val m = world.mode

        scorePaint.textSize = 20f * l.u
        drawTextCentered(
            c, "امتیاز: ${FaNum.digits(m.score)}",
            l.screenW * 0.5f, l.topBarH * 0.42f, scorePaint,
        )

        val t = m.timeLeft
        val blink = t <= 10f && ((world.animClock * 2.0).toInt() % 2 == 0)
        timerPaint.textSize = 19f * l.u
        timerPaint.color = if (blink) 0xFFE57373.toInt() else 0xFFFFFFFF.toInt()
        drawTextCentered(
            c, "زمان: ${FaNum.digits(t)}",
            l.screenW - 14f * l.u, l.topBarH * 0.42f, timerPaint,
        )

        highPaint.textSize = 12f * l.u
        drawTextCentered(
            c, "رکورد: ${FaNum.digits(m.highScore)}",
            l.screenW * 0.5f, l.topBarH * 0.82f, highPaint,
        )
    }

    /** Top bar with two avatars + score badges + the «نوبت …» pill. */
    private fun drawVersusHud(c: Canvas, m: VersusMode, l: Layout) {
        c.drawRect(0f, 0f, l.screenW.toFloat(), l.topBarH, hudBgPaint)

        // P1 on the right, P2 on the left (RTL)
        drawAvatar(c, l.p1AvatarX, l.avatarCy, l.avatarR, m.playerColors[0], "۱", m.scores[0], true, l)
        drawAvatar(c, l.p2AvatarX, l.avatarCy, l.avatarR, m.playerColors[1], "۲", m.scores[1], false, l)

        scorePaint.textSize = 0.052f * l.W
        scorePaint.color = 0xFFFFD54F.toInt()
        drawTextCentered(c, "VS", l.screenW * 0.5f, l.avatarCy, scorePaint)

        // turn pill under the ACTIVE player
        val cur = m.currentPlayer
        val px = (if (cur == 0) l.p1AvatarX else l.p2AvatarX)
        val pw = l.turnPillW
        val ph = l.turnPillH
        val left = (px - pw / 2f).coerceIn(6f * l.u, l.screenW - pw - 6f * l.u)
        val top = l.turnPillY - ph / 2f
        turnPillPaint.color = darken(m.playerColors[cur], 0.80f)
        c.drawRoundRect(RectF(left, top, left + pw, top + ph), ph / 2f, ph / 2f, turnPillPaint)
        turnTextPaint.textSize = 0.045f * l.W
        drawTextCentered(c, "نوبت ${m.names[cur]}", left + pw / 2f, l.turnPillY, turnTextPaint)
    }

    private fun drawAvatar(
        c: Canvas, x: Float, cy: Float, r: Float, color: Int,
        initial: String, score: Int, badgeOnLeft: Boolean, l: Layout,
    ) {
        avatarFillPaint.color = darken(color, 0.45f)
        c.drawCircle(x, cy, r, avatarFillPaint)
        c.drawCircle(x, cy, r, avatarStrokePaint)
        avatarTextPaint.textSize = r * 1.05f
        drawTextCentered(c, initial, x, cy, avatarTextPaint)

        // score badge toward the centre of the bar
        val bx = if (badgeOnLeft) x - r - l.badgeW / 2f - 2f * l.u
        else x + r + l.badgeW / 2f + 2f * l.u
        val bLeft = bx - l.badgeW / 2f
        val bTop = cy - l.badgeH / 2f
        badgePaint.color = color
        c.drawRoundRect(
            RectF(bLeft, bTop, bLeft + l.badgeW, bTop + l.badgeH),
            l.badgeH / 2f, l.badgeH / 2f, badgePaint,
        )
        badgePaint.color = color
        avatarTextPaint.textSize = 0.052f * l.W
        drawTextCentered(c, FaNum.digits(score), bx, cy, avatarTextPaint)
    }

    // ------------------------------------------------- versus side columns

    /** Mini-ball columns in both gutters + the hint text under the right one. */
    private fun drawVersusSideInfo(c: Canvas, world: GameWorld, l: Layout) {
        val m = world.mode as? VersusMode ?: return
        if (world.state == GameWorld.State.GAME_OVER) return

        val onTable = HashSet<Int>()
        for (b in world.balls) if (b.onTable && !b.isCue) onTable.add(b.id)

        val left: List<Int> = if (m.isNine) listOf(1, 2, 3, 4, 5) else listOf(1, 2, 3, 4, 5, 6, 7)
        val right: List<Int> = if (m.isNine) listOf(6, 7, 8, 9) else listOf(9, 10, 11, 12, 13, 14, 15, 8)

        var y = l.colTopY + l.miniR
        for (id in left) {
            drawMiniBall(c, l.leftColX, y, l.miniR, id, id !in onTable)
            y += l.miniStep
        }
        y = l.colTopY + l.miniR
        for (id in right) {
            drawMiniBall(c, l.rightColX, y, l.miniR, id, id !in onTable)
            y += l.miniStep
        }

        // hint text in the right gutter ABOVE the eye button, right-aligned, ≤2 lines
        val lines = Layout.wrapHint(m.hintText())
        if (lines.isEmpty()) return
        hintPaint.textSize = l.hintSize
        hintPaint.alpha = 235
        hintPaint.textAlign = Paint.Align.RIGHT
        if (lines.size >= 1) drawTextRight(c, lines[0], l.hintRightX, l.hintLine1Y, hintPaint)
        if (lines.size >= 2) drawTextRight(c, lines[1], l.hintRightX, l.hintLine2Y, hintPaint)
        hintPaint.textAlign = Paint.Align.CENTER
    }

    private fun drawMiniBall(c: Canvas, cx: Float, cy: Float, r: Float, id: Int, dimmed: Boolean) {
        if (dimmed) {
            c.drawCircle(cx, cy, r, miniDimPaint)
            c.drawCircle(cx, cy, r, miniDimRingPaint)
            return
        }
        val color = Ball.ballColor(id)
        if (id >= 9) {
            c.drawCircle(cx, cy, r, ballWhitePaint)
            c.save()
            circlePath.reset()
            circlePath.addCircle(cx, cy, r * 0.99f, Path.Direction.CW)
            c.clipPath(circlePath)
            c.drawRect(cx - r, cy - r * 0.55f, cx + r, cy + r * 0.55f, fillFor(color))
            c.restore()
        } else {
            c.drawCircle(cx, cy, r, fillFor(color))
        }
        val nr = r * 0.52f
        c.drawCircle(cx, cy, nr, numberDiscPaint)
        numberPaint.textSize = r * 0.72f
        drawTextCentered(c, FaNum.digits(id), cx, cy, numberPaint)
        c.drawCircle(cx - r * 0.34f, cy - r * 0.38f, r * 0.22f, glossPaint)
    }

    // -------------------------------------------------------------- banner

    /**
     * Dark rounded pill centred on the table's top rail (Plato position),
     * fades in/out (~2.5 s).
     */
    private fun drawBanner(c: Canvas, world: GameWorld, l: Layout) {
        val m = world.mode as? VersusMode ?: return
        val b = m.activeBanner() ?: return
        val life = VersusMode.Banner.LIFE
        val aIn = min(b.age / 0.25f, 1f)
        val aOut = min((life - b.age) / 0.45f, 1f)
        val a = min(aIn, aOut).coerceIn(0f, 1f)

        bannerTextPaint.textSize = 11.5f * l.u
        val tw = bannerTextPaint.measureText(b.text)
        val pad = 14f * l.u
        val w = tw + pad * 2f
        val h = 24f * l.u
        val cy = l.feltTop - l.railCapW * 0.45f
        val left = (l.feltCx - w / 2f).coerceIn(4f * l.u, l.screenW - w - 4f * l.u)
        val top = cy - h / 2f

        val bg = Paint(bannerBgPaint)
        bg.alpha = (bannerBgPaint.alpha * a).toInt()
        c.drawRoundRect(RectF(left, top, left + w, top + h), h / 2f, h / 2f, bg)

        bannerTextPaint.alpha = (255 * a).toInt()
        drawTextCentered(c, b.text, left + w / 2f, cy, bannerTextPaint)
        bannerTextPaint.alpha = 255
    }

    // -------------------------------------------------------------- toasts

    /**
     * Trick/penalty toasts: dark pills next to the pocket where the ball fell
     * («شات کیس! +۵۰») or at the table's bottom-left («پنالتی! -۳۰»).
     */
    private fun drawToasts(c: Canvas, world: GameWorld, l: Layout) {
        val m = world.mode as? VersusMode ?: return
        for (t in m.activeToasts()) {
            val life = VersusMode.Toast.LIFE
            val aIn = min(t.age / 0.20f, 1f)
            val aOut = min((life - t.age) / 0.40f, 1f)
            val a = min(aIn, aOut).coerceIn(0f, 1f)

            bannerTextPaint.textSize = 11f * l.u
            val tw = bannerTextPaint.measureText(t.text)
            val pad = 13f * l.u
            val w = tw + pad * 2f
            val h = 22f * l.u
            val cx = l.wx(t.wx)
            val cy = l.wy(t.wy)
            val left = (cx - w / 2f).coerceIn(4f * l.u, l.screenW - w - 4f * l.u)
            val top = (cy - h / 2f).coerceIn(2f * l.u, l.screenH - h - 2f * l.u)

            val bg = Paint(bannerBgPaint)
            bg.alpha = (bannerBgPaint.alpha * a).toInt()
            c.drawRoundRect(RectF(left, top, left + w, top + h), h / 2f, h / 2f, bg)

            bannerTextPaint.alpha = (255 * a).toInt()
            drawTextCentered(c, t.text, left + w / 2f, top + h / 2f, bannerTextPaint)
            bannerTextPaint.alpha = 255
        }
    }

    // ---------------------------------------------------------- spin panel

    private fun drawSpinPanel(c: Canvas, world: GameWorld, l: Layout) {
        c.drawRect(0f, 0f, l.screenW.toFloat(), l.screenH.toFloat(), dimPaint)

        val p = l.spinPanelRect
        c.drawRoundRect(p, 20f * l.u, 20f * l.u, panelPaint)
        c.drawRoundRect(p, 20f * l.u, 20f * l.u, panelStrokePaint)

        // title
        overTextPaint.textSize = 16f * l.u
        drawTextCentered(c, "تنظیم اسپین", l.screenW * 0.5f, p.top + 24f * l.u, overTextPaint)

        // big cue ball with the draggable red dot
        val bx = l.spinBigCx
        val by = l.spinBigCy
        val br = l.spinBigR
        c.drawCircle(bx, by, br, spinPadPaint)
        c.drawCircle(bx, by, br, spinPadBorderPaint)
        c.drawLine(bx - br * 0.9f, by, bx + br * 0.9f, by, spinCrossPaint)
        c.drawLine(bx, by - br * 0.9f, bx, by + br * 0.9f, spinCrossPaint)
        val dotR = br * 0.17f
        c.drawCircle(bx + world.spin.x * br * 0.78f, by - world.spin.y * br * 0.78f, dotR, spinDotPaint)

        // presets row: centre, top, bottom, left, right
        labelPaint.textSize = 12f * l.u
        drawTextCentered(c, "پیش تنظیم", l.screenW * 0.5f, l.presetsY - l.presetR - 16f * l.u, labelPaint)
        val presets = arrayOf(
            0f to 0f, 0f to 1f, 0f to -1f, -1f to 0f, 1f to 0f,
        )
        val names = arrayOf("وسط", "بالا", "پایین", "چپ", "راست")
        val span = p.width() - 2f * 30f * l.u
        val step = span / 4f
        val startX = p.left + 30f * l.u
        for (i in presets.indices) {
            val cx = startX + step * i
            c.drawCircle(cx, l.presetsY, l.presetR, spinPadPaint)
            c.drawCircle(cx, l.presetsY, l.presetR, spinPadBorderPaint)
            val (sx, sy) = presets[i]
            c.drawCircle(cx + sx * l.presetR * 0.52f, l.presetsY - sy * l.presetR * 0.52f,
                l.presetR * 0.20f, spinDotPaint)
            labelPaint.textSize = 10f * l.u
            drawTextCentered(c, names[i], cx, l.presetsY + l.presetR + 14f * l.u, labelPaint)
        }

        // close button
        c.drawRoundRect(l.closeBtn, 12f * l.u, 12f * l.u, restartBtnPaint)
        overTextPaint.textSize = 15f * l.u
        drawTextCentered(
            c, "بستن", l.closeBtn.centerX(), l.closeBtn.centerY(), overTextPaint,
        )
    }

    // ------------------------------------------------------------- popups

    private fun drawPopups(c: Canvas, world: GameWorld, l: Layout) {
        for (p in world.popups) {
            popupPaint.color = p.color
            popupPaint.textSize = (if (p.big) 22f else 15f) * l.u
            popupPaint.alpha = (255 * p.alpha()).toInt()
            val sy = l.wy(p.wy - p.rise())
            drawTextCentered(c, p.text, l.wx(p.wx), sy, popupPaint)
        }
    }

    // --------------------------------------------------------- game over

    private fun drawGameOver(c: Canvas, world: GameWorld, l: Layout) {
        c.drawRect(0f, 0f, l.screenW.toFloat(), l.screenH.toFloat(), dimPaint)
        val p = l.panelRect
        c.drawRoundRect(p, 22f * l.u, 22f * l.u, panelPaint)
        c.drawRoundRect(p, 22f * l.u, 22f * l.u, panelStrokePaint)

        val cx = p.centerX()
        val h = p.height()
        val m = world.mode

        overTitlePaint.color = m.overTitleColor
        overTitlePaint.textSize = 27f * l.u
        drawTextCentered(c, m.overTitle, cx, p.top + h * 0.17f, overTitlePaint)

        overTextPaint.textSize = 19f * l.u
        drawTextCentered(c, m.overSubtitle, cx, p.top + h * 0.36f, overTextPaint)

        val extra = m.overExtra
        if (extra != null) {
            overRecordPaint.color = 0xFFB0BEC5.toInt()
            overRecordPaint.textSize = 14f * l.u
            drawTextCentered(c, extra, cx, p.top + h * 0.52f, overRecordPaint)
        }

        c.drawRoundRect(l.restartBtn, 14f * l.u, 14f * l.u, restartBtnPaint)
        overTextPaint.textSize = 16f * l.u
        drawTextCentered(c, "دوباره بازی", l.restartBtn.centerX(), l.restartBtn.centerY(), overTextPaint)

        c.drawRoundRect(l.menuBtn, 14f * l.u, 14f * l.u, menuBtnPaint)
        drawTextCentered(c, "منو", l.menuBtn.centerX(), l.menuBtn.centerY(), overTextPaint)
    }

    // ------------------------------------------------------------- utils

    private fun drawTextCentered(c: Canvas, text: String, cx: Float, cy: Float, paint: Paint) {
        val fm = paint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        c.drawText(text, cx, baseline, paint)
    }

    private fun drawTextRight(c: Canvas, text: String, rightX: Float, cy: Float, paint: Paint) {
        val fm = paint.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        c.drawText(text, rightX, baseline, paint)
    }

    // ------------------------------------------------------- debug overlay

    /** Red outlines of every layout zone (set Layout.DEBUG_LAYOUT = true). */
    private fun drawDebugLayout(c: Canvas, world: GameWorld, l: Layout) {
        debugPaint.style = Paint.Style.STROKE
        c.drawRect(l.outerRect(), debugPaint)                 // frame
        c.drawRect(l.feltLeft, l.feltTop, l.feltRight, l.feltBottom, debugPaint)  // felt
        for (p in world.physics.pockets) {                    // pockets (capture == visual)
            c.drawCircle(l.wx(p.x), l.wy(p.y), l.ss(p.r), debugPaint)
        }
        // cue-ball start zone
        c.drawCircle(
            l.wx(50f), l.wy(PhysicsEngine.TABLE_H * Layout.CUE_START_FRAC),
            l.ss(PhysicsEngine.BALL_R), debugPaint,
        )
        c.drawLine(                                           // head string
            l.wx(0f), l.wy(PhysicsEngine.TABLE_H * Layout.HEAD_STRING_FRAC),
            l.wx(PhysicsEngine.TABLE_W), l.wy(PhysicsEngine.TABLE_H * Layout.HEAD_STRING_FRAC),
            debugPaint,
        )
        // power bar + knob zone
        c.drawRect(l.sliderLeft, l.sliderTop, l.sliderRight, l.sliderBottom, debugPaint)
        // items star
        c.drawCircle(l.itemsCx, l.itemsCy, l.itemsR, debugPaint)
        // right column
        c.drawCircle(l.eyeCx, l.eyeCy, l.eyeR, debugPaint)
        c.drawCircle(l.spinCx, l.spinCy, l.spinR, debugPaint)
        c.drawLine(l.ctrlCx - l.eyeR, l.aimLabelY, l.ctrlCx + l.eyeR, l.aimLabelY, debugPaint)
        c.drawRect(l.btnUpRect, debugPaint)
        c.drawRect(l.btnDownRect, debugPaint)
        // hint zone (above the eye button)
        c.drawLine(l.feltRight, l.hintLine1Y - l.hintSize, l.hintRightX, l.hintLine1Y - l.hintSize, debugPaint)
        // tray columns
        val trayBottom = l.colTopY + 8 * l.miniStep
        c.drawRect(l.leftColX - l.miniR - 4f, l.colTopY, l.leftColX + l.miniR + 4f, trayBottom, debugPaint)
        c.drawRect(l.rightColX - l.miniR - 4f, l.colTopY, l.rightColX + l.miniR + 4f, trayBottom, debugPaint)
        // HUD
        c.drawCircle(l.p1AvatarX, l.avatarCy, l.avatarR, debugPaint)
        c.drawCircle(l.p2AvatarX, l.avatarCy, l.avatarR, debugPaint)
        c.drawRect(
            l.p1AvatarX - l.turnPillW / 2f, l.turnPillY - l.turnPillH / 2f,
            l.p1AvatarX + l.turnPillW / 2f, l.turnPillY + l.turnPillH / 2f, debugPaint,
        )
        c.drawRect(l.menuIcon, debugPaint)
    }

    private fun darken(color: Int, k: Float): Int {
        val ar = ((color shr 16) and 0xFF)
        val ag = ((color shr 8) and 0xFF)
        val ab = (color and 0xFF)
        val r = (ar * k).toInt()
        val g = (ag * k).toInt()
        val b = (ab * k).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun colorLerp(a: Int, b: Int, t: Float): Int {
        val ar = (a shr 16) and 0xFF
        val ag = (a shr 8) and 0xFF
        val ab = a and 0xFF
        val br = (b shr 16) and 0xFF
        val bg = (b shr 8) and 0xFF
        val bb = b and 0xFF
        val r = (ar + (br - ar) * t).toInt()
        val g = (ag + (bg - ag) * t).toInt()
        val bl = (ab + (bb - ab) * t).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }
}
