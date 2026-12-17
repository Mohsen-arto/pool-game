package com.offlinepool.game

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager

/** Hosts the full-screen SurfaceView with the game loop. */
class GameActivity : Activity() {

    private var gameView: GameView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUi()
        val config = GameConfig(
            mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_TIMED,
            variant = intent.getIntExtra(EXTRA_VARIANT, 8),
            breaker = intent.getIntExtra(EXTRA_BREAKER, 0),
            scoring = intent.getStringExtra(EXTRA_SCORING) ?: GameConfig.SCORING_NORMAL,
        )
        gameView = GameView(this, config)
        setContentView(gameView)
    }

    override fun onResume() {
        super.onResume()
        gameView?.resume()
    }

    override fun onPause() {
        gameView?.pause()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )
    }

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_TIMED = "timed"
        const val MODE_TWO = "two"
        const val MODE_TRICK = "trick"
        const val EXTRA_VARIANT = "variant"
        const val EXTRA_BREAKER = "breaker"
        const val EXTRA_SCORING = "scoring"
    }
}
