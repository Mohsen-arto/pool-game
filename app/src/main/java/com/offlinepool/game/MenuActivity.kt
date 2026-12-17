package com.offlinepool.game

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

/** Main menu — fully RTL, Persian. */
class MenuActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_menu)

        findViewById<TextView>(R.id.tvHighScore).text =
            getString(R.string.high_score_fmt, FaNum.digits(HighScoreStore.get(this)))

        findViewById<Button>(R.id.btnSingle).setOnClickListener {
            startActivity(
                Intent(this, GameActivity::class.java)
                    .putExtra(GameActivity.EXTRA_MODE, GameActivity.MODE_TIMED)
            )
        }

        val soon = getString(R.string.toast_soon)
        findViewById<Button>(R.id.btnTwo).setOnClickListener {
            Toast.makeText(this, getString(R.string.menu_two) + " " + getString(R.string.badge_soon), Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnTrick).setOnClickListener {
            Toast.makeText(this, getString(R.string.menu_trick) + " " + getString(R.string.badge_soon), Toast.LENGTH_SHORT).show()
        }
    }
}
