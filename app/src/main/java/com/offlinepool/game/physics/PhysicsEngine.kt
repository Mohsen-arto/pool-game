package com.offlinepool.game.physics

/**
 * Custom 2D pool physics engine (table units: playfield 100 x 200, 1:2 portrait).
 *
 * Features:
 *  - adaptive sub-stepping (no tunneling even at break speed)
 *  - elastic ball-ball collisions with restitution + tiny tangential friction
 *  - cushion segments with pocket gaps, jaw points at segment ends (radial normal)
 *  - rolling friction with quadratic term, stop threshold
 *  - cue spin: follow/draw along motion, side-spin curve, cushion english
 *  - pocket capture (circle) + throat capture (beyond playfield edge) + funnel pull
 */
class PhysicsEngine(val width: Float, val height: Float) {

    class Pocket(val x: Float, val y: Float, val r: Float, val corner: Boolean)

    class Segment(val ax: Float, val ay: Float, val bx: Float, val by: Float)

    /** Result of an aim ray cast: ghost ball position + object-ball direction. */
    class Cast(val gx: Float, val gy: Float, val hit: Ball?, val odx: Float, val ody: Float)

    interface Events {
        fun onPocketed(ball: Ball)
    }

    // ------------------------------------------------------- shot bookkeeping
    // Rules-engine inputs, recorded by [GameWorld] into a ShotFacts at rest.

    /** Raw per-shot event feed (collisions, rail hits, pockets) for tricks. */
    val recorder = ShotRecorder()

    /** Id of the first ball the cue ball touched this shot (null = none yet). */
    val firstContactId: Int? get() = recorder.firstContactId

    /** True once any ball reached a cushion AFTER the first contact. */
    val railAfterContact: Boolean get() = recorder.railAfterContact

    /** Call when a new shot is struck. */
    fun beginShot() {
        recorder.reset()
    }

    val pockets: List<Pocket> = listOf(
        Pocket(-CORNER_OFF, -CORNER_OFF, CORNER_R, true),
        Pocket(width + CORNER_OFF, -CORNER_OFF, CORNER_R, true),
        Pocket(-CORNER_OFF, height + CORNER_OFF, CORNER_R, true),
        Pocket(width + CORNER_OFF, height + CORNER_OFF, CORNER_R, true),
        Pocket(-SIDE_OFF, height / 2f, SIDE_R, false),
        Pocket(width + SIDE_OFF, height / 2f, SIDE_R, false),
    )

    /** Cushion noses. Endpoints double as pocket jaws (radial reflection). */
    val segments: List<Segment> = listOf(
        // top rail (y = 0)
        Segment(GAP_C, 0f, width - GAP_C, 0f),
        // bottom rail (y = height)
        Segment(GAP_C, height, width - GAP_C, height),
        // left rail (x = 0), split by side pocket
        Segment(0f, GAP_C, 0f, height / 2f - GAP_S),
        Segment(0f, height / 2f + GAP_S, 0f, height - GAP_C),
        // right rail (x = width), split by side pocket
        Segment(width, GAP_C, width, height / 2f - GAP_S),
        Segment(width, height / 2f + GAP_S, width, height - GAP_C),
    )

    /** One fixed physics step, internally subdivided for continuous collision safety. */
    fun step(balls: List<Ball>, dt: Float, events: Events?) {
        var maxV = 0f
        for (b in balls) if (b.onTable) maxV = max(maxV, b.vel.len())
        // sub-step so no ball moves more than ~half a ball radius per sub-step
        val chunk = BALL_R * 0.5f
        val sub = 1 + (maxV * dt / chunk).toInt().coerceIn(0, 7)
        val sdt = dt / sub
        repeat(sub) { subStep(balls, sdt, events) }
    }

    private fun subStep(balls: List<Ball>, sdt: Float, events: Events?) {
        // 1) spin forces + friction + integration
        for (b in balls) {
            if (!b.onTable) continue
            val speed = b.vel.len()
            if (b.spinLife > 0f) {
                b.spinLife -= sdt
                val dir = b.vel.norm()
                // follow / draw: acceleration along motion direction
                val vertA = b.vertSpin * SPIN_VERT_A
                b.vel.add(dir * vertA * sdt)
                // side english: gentle curve perpendicular to motion
                val perp = Vec2(-dir.y, dir.x)
                val sideK = (speed / 150f).coerceIn(0f, 1.4f)
                b.vel.add(perp * (b.sideSpin * SPIN_CURVE_A * sideK * sdt))
                val decay = kotlin.math.exp(-sdt * 1.7f)
                b.vertSpin *= decay
                b.sideSpin *= decay
            }
            // rolling friction (linear + light quadratic)
            val sp = b.vel.len()
            if (sp > 0f) {
                val dec = FRICTION * sdt * (1f + sp / 420f)
                val ns = (sp - dec).coerceAtLeast(0f)
                if (ns <= STOP_SPEED && b.spinLife <= 0f) {
                    b.vel.set(0f, 0f)
                } else {
                    b.vel.scale(ns / sp)
                }
            }
            // integrate + rolling rotation for rendering
            b.pos.x += b.vel.x * sdt
            b.pos.y += b.vel.y * sdt
            b.rot += b.vel.len() * sdt / b.radius
        }

        // 2) ball-ball collisions (all pairs)
        val n = balls.size
        for (i in 0 until n) {
            val a = balls[i]
            if (!a.onTable) continue
            for (j in i + 1 until n) {
                val b = balls[j]
                if (!b.onTable) continue
                collideBalls(a, b, events)
            }
        }

        // 3) cushions + jaws
        for (b in balls) {
            if (!b.onTable) continue
            for (s in segments) collideCushion(b, s)
        }

        // 4) pockets
        for (b in balls) {
            if (!b.onTable) continue
            var captured = false
            for (p in pockets) {
                val dx = b.pos.x - p.x
                val dy = b.pos.y - p.y
                val d2 = dx * dx + dy * dy
                val dist = kotlin.math.sqrt(d2)
                // direct capture
                if (dist < p.r * 0.80f) { pocket(b, p, events); captured = true; break }
                // slow ball near mouth gets funneled in
                if (dist < p.r + b.radius && b.vel.lenSq() < 625f) {
                    val pull = 110f * sdt
                    b.vel.x -= dx / dist * pull
                    b.vel.y -= dy / dist * pull
                }
            }
            if (!captured) {
                // throat capture: center beyond playfield (only reachable via pocket mouths)
                if (b.pos.x < -THROAT || b.pos.x > width + THROAT ||
                    b.pos.y < -THROAT || b.pos.y > height + THROAT
                ) {
                    var best = pockets[0]
                    var bd = Float.MAX_VALUE
                    for (p in pockets) {
                        val d = (b.pos.x - p.x) * (b.pos.x - p.x) + (b.pos.y - p.y) * (b.pos.y - p.y)
                        if (d < bd) { bd = d; best = p }
                    }
                    pocket(b, best, events)
                }
            }
        }
    }

    private fun pocket(b: Ball, p: Pocket, events: Events?) {
        b.onTable = false
        b.vel.set(0f, 0f)
        b.sideSpin = 0f
        b.vertSpin = 0f
        b.spinLife = 0f
        b.sinkAnim = 1f
        b.pos.set(p.x, p.y)
        recorder.onPocket(b.id, p.x, p.y)
        events?.onPocketed(b)
    }

    private fun collideBalls(a: Ball, b: Ball, events: Events?) {
        val dx = b.pos.x - a.pos.x
        val dy = b.pos.y - a.pos.y
        val rs = a.radius + b.radius
        val d2 = dx * dx + dy * dy
        if (d2 >= rs * rs || d2 < 1e-9f) return
        val d = kotlin.math.sqrt(d2)
        val nx = dx / d
        val ny = dy / d
        val overlap = rs - d
        a.pos.x -= nx * overlap * 0.5f
        a.pos.y -= ny * overlap * 0.5f
        b.pos.x += nx * overlap * 0.5f
        b.pos.y += ny * overlap * 0.5f

        // record the first ball the cue ball touches (rules engine input)
        recorder.noteContact(a.id, b.id)

        val rvx = a.vel.x - b.vel.x
        val rvy = a.vel.y - b.vel.y
        val vn = rvx * nx + rvy * ny
        if (vn <= 0f) return

        recorder.onImpact(a.id, b.id)   // real impact, chronological (trick chains)

        // remember cue pre-impact state for follow / draw transfer
        val aCue = a.isCue
        val bCue = b.isCue
        val aDir = if (aCue) a.vel.norm() else null
        val aSpin = if (aCue) a.vertSpin else 0f
        val bDir = if (bCue) b.vel.norm() else null
        val bSpin = if (bCue) b.vertSpin else 0f

        val e = 0.96f
        val j = -(1f + e) * vn * 0.5f   // equal masses
        a.vel.x += j * nx; a.vel.y += j * ny
        b.vel.x -= j * nx; b.vel.y -= j * ny

        // follow / draw: cue keeps a bit of vertical spin along its pre-impact direction
        if (aCue && kotlin.math.abs(aSpin) > 0.04f && aDir != null) {
            a.vel.add(aDir * (aSpin * SPIN_TRANSFER))
            a.vertSpin *= 0.25f
            a.spinLife = max(a.spinLife, 0.35f)
        }
        if (bCue && kotlin.math.abs(bSpin) > 0.04f && bDir != null) {
            b.vel.add(bDir * (bSpin * SPIN_TRANSFER))
            b.vertSpin *= 0.25f
            b.spinLife = max(b.spinLife, 0.35f)
        }
    }

    private fun collideCushion(b: Ball, s: Segment) {
        // closest point on segment
        val abx = s.bx - s.ax
        val aby = s.by - s.ay
        val ab2 = abx * abx + aby * aby
        var t = ((b.pos.x - s.ax) * abx + (b.pos.y - s.ay) * aby) / ab2
        t = t.coerceIn(0f, 1f)
        val cpx = s.ax + abx * t
        val cpy = s.ay + aby * t
        var dx = b.pos.x - cpx
        var dy = b.pos.y - cpy
        val dist2 = dx * dx + dy * dy
        if (dist2 >= b.radius * b.radius || dist2 < 1e-12f) return
        val dist = kotlin.math.sqrt(dist2)
        val nx = dx / dist
        val ny = dy / dist
        // push out
        val push = b.radius - dist
        b.pos.x += nx * push
        b.pos.y += ny * push
        // reflect with energy loss
        val vn = b.vel.x * nx + b.vel.y * ny
        if (vn < 0f) {
            recorder.onRail(b.id)
            // tangential component
            val vtx = b.vel.x - vn * nx
            val vty = b.vel.y - vn * ny
            val bounce = -vn * CUSHION_E
            var nvx = vtx * CUSHION_TANG + nx * bounce
            var nvy = vty * CUSHION_TANG + ny * bounce
            // side english kicks the ball along the cushion, then reverses
            if (kotlin.math.abs(b.sideSpin) > 0.05f) {
                val tx = -ny
                val ty = nx
                nvx += tx * b.sideSpin * ENGLISH_K
                nvy += ty * b.sideSpin * ENGLISH_K
                b.sideSpin *= -0.35f
            }
            b.vel.set(nvx, nvy)
        }
    }

    /** Aim preview: nearest ghost-ball hit against balls and cushion noses. */
    fun castRay(origin: Vec2, dir: Vec2, exclude: Ball, balls: List<Ball>): Cast {
        var tBest = Float.MAX_VALUE
        var hit: Ball? = null
        for (b in balls) {
            if (b === exclude || !b.onTable) continue
            val ex = b.pos.x - origin.x
            val ey = b.pos.y - origin.y
            val proj = ex * dir.x + ey * dir.y
            if (proj <= 0f) continue
            val perp2 = ex * ex + ey * ey - proj * proj
            val rSum = b.radius + exclude.radius
            if (perp2 > rSum * rSum) continue
            val t = proj - kotlin.math.sqrt(rSum * rSum - perp2)
            if (t > 1e-3f && t < tBest) { tBest = t; hit = b }
        }
        // cushion noses (inset by ball radius)
        var tCush = Float.MAX_VALUE
        if (dir.x < -1e-6f) tCush = min(tCush, (BALL_R - origin.x) / dir.x)
        if (dir.x >  1e-6f) tCush = min(tCush, (width - BALL_R - origin.x) / dir.x)
        if (dir.y < -1e-6f) tCush = min(tCush, (BALL_R - origin.y) / dir.y)
        if (dir.y >  1e-6f) tCush = min(tCush, (height - BALL_R - origin.y) / dir.y)
        val tFinal = min(tBest, tCush).coerceAtLeast(0f)
        val gx = origin.x + dir.x * tFinal
        val gy = origin.y + dir.y * tFinal
        return if (hit != null && tBest <= tCush) {
            val odx = hit.pos.x - gx
            val ody = hit.pos.y - gy
            val l = kotlin.math.sqrt(odx * odx + ody * ody).coerceAtLeast(1e-6f)
            Cast(gx, gy, hit, odx / l, ody / l)
        } else {
            Cast(gx, gy, null, 0f, 0f)
        }
    }

    companion object {
        const val TABLE_W = 100f
        const val TABLE_H = 200f

        /** Ball radius: Ø = 0.06 × felt width (visual == physics). */
        const val BALL_R = 3f

        // pocket geometry — capture radius == drawn radius (× felt width /100)
        private const val CORNER_OFF = 0f    // centred exactly on the felt corner
        private const val CORNER_R = 7f      // 0.070 W
        private const val SIDE_OFF = 4f      // centre 0.040 W outside the felt edge
        private const val SIDE_R = 5f        // 0.050 W

        // cushion gaps at pocket mouths
        private const val GAP_C = 9.0f   // corner mouth half-width
        private const val GAP_S = 7.5f   // side mouth half-width

        private const val THROAT = 0.6f   // beyond-edge capture threshold

        // materials
        private const val CUSHION_E = 0.72f
        private const val CUSHION_TANG = 0.93f
        private const val FRICTION = 24f        // units / s^2
        private const val STOP_SPEED = 2.2f     // units / s
        private const val SPIN_VERT_A = 150f    // follow/draw acceleration
        private const val SPIN_CURVE_A = 95f    // side-spin curve acceleration
        private const val SPIN_TRANSFER = 55f   // post-contact follow/draw impulse
        private const val ENGLISH_K = 42f       // cushion english kick

        const val MAX_SHOT_SPEED = 320f
        const val MIN_SHOT_SPEED = 40f

        /** Map slider power 0..1 to launch speed. */
        fun shotSpeed(power: Float): Float {
            val p = power.coerceIn(0f, 1f)
            return MIN_SHOT_SPEED + (MAX_SHOT_SPEED - MIN_SHOT_SPEED) * Math.pow(p.toDouble(), 1.15).toFloat()
        }
    }
}

private fun max(a: Float, b: Float) = if (a > b) a else b
private fun min(a: Float, b: Float) = if (a < b) a else b
