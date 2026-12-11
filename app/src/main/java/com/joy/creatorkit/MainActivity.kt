package com.joy.creatorkit

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val r = root()
        r.addView(label("🧰 Creator Kit", 26f, bold = true))
        r.addView(label("কনটেন্ট বানানোর হালকা টুল", 14f, "#9AA0A6"), lp(top = 4))
        r.addView(button("🎙 আইডিয়া ভয়েস নোট", "#FFB020", 18f) {
            startActivity(Intent(this, VoiceActivity::class.java))
        }, lp(top = 32))
        r.addView(button("✂ ভিডিও ট্রিমার", "#3A7BD5", 18f) {
            startActivity(Intent(this, TrimActivity::class.java))
        }, lp(top = 12))
        setContentView(r)
    }
}
