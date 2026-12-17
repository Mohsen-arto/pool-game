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
import com.offlinepool.game.physics.Ball
import com.offlinepool.game.physics.PhysicsEngine
import com.offlinepool.game.physics.Vec2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * All drawing: felt + wooden rails + 6 pockets, procedurally drawn balls
 * (colors / stripes / Persian numerals), aim ghost-ball preview, cue stick,
 * power slider, fine-aim buttons, spin pad, HUD (Persian, RTL), popups and
 * the game-over overlay.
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
        color = 0xFFFFFFFF.toInt(); textAlign = Paint.Align.CENTER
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

    private val circlePath = Path()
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
        drawPopups(c, world, l)
        if (world.state == GameWorld.State.GAME_OVER) drawGameOver(c, world, l)
    }

    private fun buildShaders(l: Layout) {
        woodPaint.shader = LinearGradient(
            0f, l.feltTop - l.railW, 0f, l.feltBottom + l.railW,
            0xFF7A4E28.toInt(), 0xFF3E2410.toInt(), Shader.TileMode.CLAMP,
        )
        feltHiPaint.shader = RadialGradient(
            l.screenW * 0.5f, l.feltTop + l.feltH * 0.40f, l.feltW * 0.90f,
            intArrayOf(0x2EFFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP,
        )
    }

    // -------------------------------------------------------------- table

    private fun drawWood(c: Canvas, l: Layout) {
        val outer = l.outerRect()
        c.drawRoundRect(outer, l.railW * 0.9f, l.railW * 0.9f, woodPaint)
        c.drawRoundRect(outer, l.railW * 0.9f, l.railW * 0.9f, woodEdgePaint)
    }

    private fun drawFelt(c: Canvas, l: Layout) {
        val felt = RectF(l.feltLeft, l.feltTop, l.feltRight, l.feltBottom)
        c.drawRect(felt, feltPaint)
        c.drawRect(felt, feltHiPaint)
        // head string + spots
        c.drawLine(l.wx(0f), l.wy(150f), l.wx(PhysicsEngine.TABLE_W), l.wy(150f), headLinePaint)
        c.drawCircle(l.wx(50f), l.wy(55f), l.ss(1.4f), spotPaint)
        c.drawCircle(l.wx(50f), l.wy(150f), l.ss(1.4f), spotPaint)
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
        for (p in world.physics.pockets) {
            val cx = l.wx(p.x)
            val cy = l.wy(p.y)
            val r = l.ss(p.r)
            c.drawCircle(cx, cy, r * 1.10f, pocketRingPaint)
            c.drawCircle(cx, cy, r * 0.92f, holePaint)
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
        val kr = l.sliderW * 0.66f
        c.drawCircle(l.sliderCx, ky, kr, knobPaint)
        c.drawCircle(l.sliderCx, ky, kr, knobBorderPaint)
        labelPaint.textSize = 13f * l.u
        drawTextCentered(c, "قدرت", l.sliderCx, l.sliderTop - 16f * l.u, labelPaint)

        // ---- fine aim buttons (right)
        drawRoundButton(c, l.btnUpCx, l.btnUpCy, l.ctrlR, world.input.fineUpPressed, true, l)
        drawRoundButton(c, l.btnDownCx, l.btnDownCy, l.ctrlR, world.input.fineDownPressed, false, l)

        // ---- spin pad (right)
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
        labelPaint.textSize = 13f * l.u
        drawTextCentered(c, "اسپین", l.spinCx, l.spinCy + l.spinR + 16f * l.u, labelPaint)

        // ---- menu icon (top-left)
        c.drawRoundRect(l.menuIcon, 10f * l.u, 10f * l.u, menuBgPaint)
        val mx = (l.menuIcon.left + l.menuIcon.right) / 2f
        val iw = (l.menuIcon.right - l.menuIcon.left) * 0.52f
        var ly = l.menuIcon.centerY() - 7f * l.u
        for (i in 0..2) {
            c.drawLine(mx - iw, ly, mx + iw, ly, menuLinesPaint)
            ly += 7f * l.u
        }
    }

    private fun drawRoundButton(
        c: Canvas, cx: Float, cy: Float, r: Float,
        pressed: Boolean, up: Boolean, l: Layout,
    ) {
        c.drawCircle(cx, cy, r, if (pressed) btnPressedPaint else btnFillPaint)
        c.drawCircle(cx, cy, r, btnStrokePaint)
        trianglePath.reset()
        val s = if (up) 1f else -1f
        trianglePath.moveTo(cx, cy - s * r * 0.42f)
        trianglePath.lineTo(cx - r * 0.45f, cy + s * r * 0.30f)
        trianglePath.lineTo(cx + r * 0.45f, cy + s * r * 0.30f)
        trianglePath.close()
        c.drawPath(trianglePath, trianglePaint)
    }

    // ---------------------------------------------------------------- HUD

    private fun drawHud(c: Canvas, world: GameWorld, l: Layout) {
        c.drawRect(0f, 0f, l.screenW.toFloat(), l.topBarH, hudBgPaint)
        val m = world.mode

        scorePaint.textSize = 18f * l.u
        drawTextCentered(
            c, "امتیاز: ${FaNum.digits(m.score)}",
            l.screenW * 0.5f, l.topBarH * 0.36f, scorePaint,
        )

        val t = m.timeLeft
        val blink = t <= 10f && ((world.animClock * 2.0).toInt() % 2 == 0)
        timerPaint.textSize = 17f * l.u
        timerPaint.color = if (blink) 0xFFE57373.toInt() else 0xFFFFFFFF.toInt()
        drawTextCentered(
            c, "زمان: ${FaNum.digits(t)}",
            l.screenW - 14f * l.u, l.topBarH * 0.36f, timerPaint,
        )

        highPaint.textSize = 11f * l.u
        drawTextCentered(
            c, "رکورد: ${FaNum.digits(m.highScore)}",
            l.screenW * 0.5f, l.topBarH * 0.78f, highPaint,
        )
    }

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

        overTitlePaint.textSize = 27f * l.u
        drawTextCentered(c, "پایان بازی!", cx, p.top + h * 0.17f, overTitlePaint)

        overTextPaint.textSize = 22f * l.u
        drawTextCentered(c, "امتیاز شما: ${FaNum.digits(m.score)}", cx, p.top + h * 0.36f, overTextPaint)

        if (m.newRecord) {
            val blink = ((world.animClock * 2.0).toInt() % 2 == 0)
            overRecordPaint.color = if (blink) 0xFFFFD54F.toInt() else 0xFFFFF176.toInt()
            drawTextCentered(c, "رکورد جدید! تبریک", cx, p.top + h * 0.52f, overRecordPaint)
        } else {
            overRecordPaint.color = 0xFFB0BEC5.toInt()
            drawTextCentered(c, "رکورد: ${FaNum.digits(m.highScore)}", cx, p.top + h * 0.52f, overRecordPaint)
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
