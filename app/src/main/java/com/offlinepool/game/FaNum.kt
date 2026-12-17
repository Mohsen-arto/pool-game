package com.offlinepool.game

/** Converts western digits to Persian digits for all UI text. */
object FaNum {
    private val fa = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun digits(n: Int): String {
        val s = n.toString()
        val sb = StringBuilder(s.length)
        for (ch in s) sb.append(if (ch in '0'..'9') fa[ch - '0'] else ch)
        return sb.toString()
    }

    fun digits(f: Float): String = digits(f.toInt())
}
