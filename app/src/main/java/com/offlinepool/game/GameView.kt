package com.offlinepool.game

import android.app.Activity
import android.content.Context
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.offlinepool.game.game.GameWorld
import com.offlinepool.game.render.Layout
import com.offlinepool.game.render.Renderer

/**
 * SurfaceView hosting the game loop.
 *
 * Loop design: physics runs at a FIXED timestep of 1/120 s via an accumulator,
 * rendering happens once per frame, and the thread sleeps to keep ~60 FPS.
 */
class GameView(context: Context, config: GameConfig) :
    SurfaceView(context), SurfaceHolder.Callback, Runnable {

    val world = GameWorld(context.applicationContext, config)
    private val renderer = Renderer()

    private var thread: Thread? = null

    @Volatile
    private var running = false

    init {
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
        world.onExitToMenu = { (context as? Activity)?.finish() }
    }

    // ------------------------------------------------------------ loop

    override fun run() {
        val step = 1f / 120f          // fixed physics timestep
        val frameNs = 15_000_000L     // ~60 fps pacing target
        var last = System.nanoTime()
        var acc = 0f

        while (running) {
            if (!holder.surface.isValid) {
                sleepQuiet(16)
                continue
            }

            val now = System.nanoTime()
            var dt = (now - last) / 1_000_000_000f
            last = now
            if (dt > 0.25f) dt = 0.25f   // avoid huge catch-up after stalls
            acc += dt

            while (acc >= step) {
                world.update(step)
                acc -= step
            }

            var canvas: android.graphics.Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) renderer.draw(canvas, world)
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas)
            }

            val spent = System.nanoTime() - now
            if (spent < frameNs) sleepQuiet((frameNs - spent) / 1_000_000L)
        }
    }

    private fun sleepQuiet(ms: Long) {
        if (ms <= 0) return
        try {
            Thread.sleep(ms)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    // ------------------------------------------------------- lifecycle

    fun resume() {
        if (thread == null) {
            running = true
            val t = Thread(this, "PoolGameLoop")
            thread = t
            t.start()
        }
    }

    fun pause() {
        running = false
        val t = thread
        thread = null
        t?.join(2500)
    }

    // ------------------------------------------------- surface events

    override fun surfaceCreated(holder: SurfaceHolder) {
        resume()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        world.layout = Layout(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        pause()
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        return world.input.onTouch(event)
    }
}
