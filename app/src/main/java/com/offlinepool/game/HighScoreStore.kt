package com.offlinepool.game

import android.content.Context

/** All-time high score, persisted in SharedPreferences. */
object HighScoreStore {
    private const val PREFS = "pool_prefs"
    private const val KEY = "high_score"

    fun get(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, 0)

    fun put(context: Context, value: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY, value).apply()
    }
}
