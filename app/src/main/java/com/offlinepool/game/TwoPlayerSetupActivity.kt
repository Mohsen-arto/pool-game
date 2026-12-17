package com.offlinepool.game

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

/**
 * Two-players setup: 8-ball / 9-ball, who breaks, scoring
 * (Trickshot scoring shown but disabled until the next step).
 */
class TwoPlayerSetupActivity : Activity() {

    private var variant = 8
    private var breaker = 0          // 1 / 2 / 0 = random

    private val kindButtons = ArrayList<Button>()
    private val breakerButtons = ArrayList<Button>()
    private val scoringButtons = ArrayList<Button>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup)

        kindButtons.add(findViewById(R.id.btnKind8))
        kindButtons.add(findViewById(R.id.btnKind9))
        breakerButtons.add(findViewById(R.id.btnBreakP1))
        breakerButtons.add(findViewById(R.id.btnBreakP2))
        breakerButtons.add(findViewById(R.id.btnBreakRand))
        scoringButtons.add(findViewById(R.id.btnScoreNormal))
        scoringButtons.add(findViewById(R.id.btnScoreTrick))

        // Trickshot scoring is delivered in the next step — visible but disabled
        val trick = findViewById<Button>(R.id.btnScoreTrick)
        trick.isEnabled = false
        trick.alpha = 0.45f

        val trickLabel = findViewById<TextView>(R.id.tvTrickSoon)
        trickLabel.visibility = View.VISIBLE

        kindButtons[0].setOnClickListener { select(kindButtons, 0); variant = 8 }
        kindButtons[1].setOnClickListener { select(kindButtons, 1); variant = 9 }
        breakerButtons[0].setOnClickListener { select(breakerButtons, 0); breaker = 1 }
        breakerButtons[1].setOnClickListener { select(breakerButtons, 1); breaker = 2 }
        breakerButtons[2].setOnClickListener { select(breakerButtons, 2); breaker = 0 }
        scoringButtons[0].setOnClickListener { select(scoringButtons, 0) }

        select(kindButtons, 0)
        select(breakerButtons, 2)
        select(scoringButtons, 0)

        findViewById<Button>(R.id.btnStartTwo).setOnClickListener {
            startActivity(
                Intent(this, GameActivity::class.java)
                    .putExtra(GameActivity.EXTRA_MODE, GameActivity.MODE_TWO)
                    .putExtra(GameActivity.EXTRA_VARIANT, variant)
                    .putExtra(GameActivity.EXTRA_BREAKER, breaker)
                    .putExtra(GameActivity.EXTRA_SCORING, GameConfig.SCORING_NORMAL)
            )
            finish()
        }
    }

    private fun select(group: List<Button>, index: Int) {
        for (i in group.indices) {
            group[i].setBackgroundResource(
                if (i == index) R.drawable.bg_button_selected else R.drawable.bg_button
            )
        }
    }
}
