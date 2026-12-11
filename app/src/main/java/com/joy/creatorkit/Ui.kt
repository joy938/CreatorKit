package com.joy.creatorkit

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.label(text: String, size: Float = 16f, color: String = "#E8EAED", bold: Boolean = false): TextView {
    val t = TextView(this)
    t.text = text
    t.textSize = size
    t.setTextColor(Color.parseColor(color))
    if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
    return t
}

fun Context.button(text: String, bg: String = "#3A4150", size: Float = 16f, onClick: (View) -> Unit): Button {
    val b = Button(this)
    b.text = text
    b.textSize = size
    b.isAllCaps = false
    b.setTextColor(Color.WHITE)
    val g = GradientDrawable()
    g.setColor(Color.parseColor(bg))
    g.cornerRadius = dp(12).toFloat()
    b.background = g
    b.setPadding(dp(14), dp(12), dp(14), dp(12))
    b.setOnClickListener(onClick)
    return b
}

fun Context.root(): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.VERTICAL
    l.setBackgroundColor(Color.parseColor("#14161A"))
    l.setPadding(dp(20), dp(32), dp(20), dp(16))
    return l
}

fun Context.lp(w: Int = -1, h: Int = -2, top: Int = 0, weight: Float = 0f): LinearLayout.LayoutParams {
    val p = LinearLayout.LayoutParams(w, h, weight)
    p.topMargin = dp(top)
    return p
}

fun View.enable(on: Boolean) {
    isEnabled = on
    alpha = if (on) 1f else 0.4f
}

fun fmt(ms: Long): String {
    val s = ms / 1000
    return String.format("%02d:%02d", s / 60, s % 60)
}
