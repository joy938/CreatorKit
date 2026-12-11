package com.joy.creatorkit

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView

class TrimActivity : Activity() {

    private lateinit var video: VideoView
    private lateinit var seek: SeekBar
    private lateinit var tvPos: TextView
    private lateinit var tvRange: TextView
    private lateinit var tvStatus: TextView
    private lateinit var btnPlay: Button
    private lateinit var btnStart: Button
    private lateinit var btnEnd: Button
    private lateinit var btnSave: Button
    private lateinit var btnShare: Button

    private var src: Uri? = null
    private var out: Uri? = null
    private var durMs = 0
    private var startMs = 0
    private var endMs = 0
    private var dragging = false
    private val ui = Handler(Looper.getMainLooper())
    private val reqPick = 11

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val r = root()
        r.addView(label("✂ ভিডিও ট্রিমার", 22f, bold = true))
        r.addView(button("📂 ভিডিও বাছুন", "#3A7BD5") { pick() }, lp(top = 12))

        video = VideoView(this)
        r.addView(video, lp(h = 0, top = 12, weight = 1f))

        seek = SeekBar(this)
        r.addView(seek, lp(top = 8))
        tvPos = label("00:00 / 00:00", 14f, "#9AA0A6")
        r.addView(tvPos)

        val row1 = LinearLayout(this)
        row1.orientation = LinearLayout.HORIZONTAL
        btnStart = button("⏮ শুরু এখান থেকে", "#3A4150", 14f) { setStart() }
        btnEnd = button("⏭ শেষ এখানে", "#3A4150", 14f) { setEnd() }
        val p1 = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        p1.marginEnd = dp(6)
        row1.addView(btnStart, p1)
        row1.addView(btnEnd, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        r.addView(row1, lp(top = 8))

        tvRange = label("ভিডিও বাছাই করুন", 14f, "#FFB020", true)
        r.addView(tvRange, lp(top = 8))

        val row2 = LinearLayout(this)
        row2.orientation = LinearLayout.HORIZONTAL
        btnPlay = button("▶ প্লে", "#2E7D32", 15f) { togglePlay() }
        btnSave = button("✂ কেটে সেভ করুন", "#FF4D4F", 15f) { save() }
        val p2 = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        p2.marginEnd = dp(6)
        row2.addView(btnPlay, p2)
        row2.addView(btnSave, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        r.addView(row2, lp(top = 8))

        btnShare = button("⤴ কাটা ভিডিও শেয়ার করুন", "#3A4150", 15f) { share() }
        btnShare.visibility = View.GONE
        r.addView(btnShare, lp(top = 8))

        tvStatus = label("", 13f, "#9AA0A6")
        r.addView(tvStatus, lp(top = 8))
        setContentView(r)

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) {
                    video.seekTo(p)
                    tvPos.text = fmt(p.toLong()) + " / " + fmt(durMs.toLong())
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) { dragging = true }
            override fun onStopTrackingTouch(sb: SeekBar?) { dragging = false }
        })

        setControls(false)
    }

    private fun setControls(on: Boolean) {
        seek.isEnabled = on
        btnPlay.enable(on)
        btnStart.enable(on)
        btnEnd.enable(on)
        btnSave.enable(on)
    }

    private fun pick() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "video/*"
        startActivityForResult(i, reqPick)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == reqPick && resultCode == RESULT_OK) {
            val u = data?.data
            if (u != null) load(u)
        }
    }

    private fun load(u: Uri) {
        src = u
        out = null
        btnShare.visibility = View.GONE
        tvStatus.text = ""
        setControls(false)
        video.setOnPreparedListener { mp ->
            durMs = mp.duration
            startMs = 0
            endMs = durMs
            seek.max = durMs
            setControls(true)
            updateRange()
            video.seekTo(100)
        }
        video.setOnCompletionListener { btnPlay.text = "▶ প্লে" }
        video.setOnErrorListener { _, _, _ ->
            Toast.makeText(this, "এই ভিডিও চালানো যাচ্ছে না", Toast.LENGTH_SHORT).show()
            true
        }
        video.setVideoURI(u)
    }

    private val poll = object : Runnable {
        override fun run() {
            if (src != null && durMs > 0 && !dragging) {
                val p = video.currentPosition
                seek.progress = p
                tvPos.text = fmt(p.toLong()) + " / " + fmt(durMs.toLong())
                if (video.isPlaying && p >= endMs) {
                    video.pause()
                    btnPlay.text = "▶ প্লে"
                    video.seekTo(startMs)
                }
            }
            ui.postDelayed(this, 200)
        }
    }

    override fun onResume() { super.onResume(); ui.post(poll) }
    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(poll)
        video.pause()
        btnPlay.text = "▶ প্লে"
    }

    private fun togglePlay() {
        if (video.isPlaying) {
            video.pause()
            btnPlay.text = "▶ প্লে"
        } else {
            if (video.currentPosition >= endMs - 200 || video.currentPosition < startMs) video.seekTo(startMs)
            video.start()
            btnPlay.text = "⏸ থামুন"
        }
    }

    private fun setStart() {
        val p = video.currentPosition
        if (p < endMs - 500) { startMs = p; updateRange() }
        else Toast.makeText(this, "শুরু অবশ্যই শেষের আগে হতে হবে", Toast.LENGTH_SHORT).show()
    }

    private fun setEnd() {
        val p = video.currentPosition
        if (p > startMs + 500) { endMs = p; updateRange() }
        else Toast.makeText(this, "শেষ অবশ্যই শুরুর পরে হতে হবে", Toast.LENGTH_SHORT).show()
    }

    private fun updateRange() {
        tvRange.text = "শুরু ${fmt(startMs.toLong())}  •  শেষ ${fmt(endMs.toLong())}  •  দৈর্ঘ্য ${fmt((endMs - startMs).toLong())}"
    }

    private fun save() {
        val s = src ?: return
        setControls(false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tvStatus.text = "কাটা হচ্ছে… একটু অপেক্ষা করুন"
        val a = startMs.toLong() * 1000
        val b = endMs.toLong() * 1000
        Thread {
            try {
                val u = Trimmer.trim(applicationContext, s, a, b)
                runOnUiThread {
                    out = u
                    tvStatus.text = "✅ সেভ হয়েছে: Movies/Trimmed\n(শুরুর অংশে ১-২ সেকেন্ড বেশি থাকতে পারে, কারণ কোয়ালিটি নষ্ট না করে কিফ্রেমে কাটা হয়)"
                    btnShare.visibility = View.VISIBLE
                    setControls(true)
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvStatus.text = "সমস্যা: " + e.message
                    setControls(true)
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }.start()
    }

    private fun share() {
        val u = out ?: return
        val i = Intent(Intent.ACTION_SEND)
        i.type = "video/mp4"
        i.putExtra(Intent.EXTRA_STREAM, u)
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(i, "শেয়ার করুন"))
    }
}
