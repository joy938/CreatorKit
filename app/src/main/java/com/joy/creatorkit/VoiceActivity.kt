package com.joy.creatorkit

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class VoiceActivity : Activity() {

    private class Note(val id: Long, val name: String, val durMs: Long, val dateSec: Long)

    private lateinit var btnRec: android.widget.Button
    private lateinit var tvTime: TextView
    private lateinit var list: ListView
    private val notes = ArrayList<Note>()
    private val ui = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var playingId = -1L
    private var wasRecording = false
    private val notesAdapter = NotesAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val r = root()
        r.addView(label("🎙 আইডিয়া রেকর্ডার", 22f, bold = true))

        tvTime = label("00:00", 40f, bold = true)
        tvTime.gravity = Gravity.CENTER
        r.addView(tvTime, lp(top = 16))

        btnRec = button("🔴 রেকর্ড শুরু", "#FF4D4F", 20f) { toggle() }
        r.addView(btnRec, lp(top = 8))

        val empty = label("এখনো কোনো রেকর্ডিং নেই", 14f, "#9AA0A6")
        empty.gravity = Gravity.CENTER
        list = ListView(this)
        list.divider = null
        list.adapter = notesAdapter
        list.emptyView = empty
        r.addView(list, lp(h = 0, top = 16, weight = 1f))
        r.addView(empty, lp(top = 16))
        setContentView(r)
    }

    private val poll = object : Runnable {
        override fun run() {
            val rec = VoiceService.recording
            btnRec.text = if (rec) "⏹ থামান ও সেভ" else "🔴 রেকর্ড শুরু"
            tvTime.text = if (rec) fmt(SystemClock.elapsedRealtime() - VoiceService.startedAt) else "00:00"
            if (wasRecording && !rec) {
                loadNotes()
                ui.postDelayed({ loadNotes() }, 800)
            }
            wasRecording = rec
            ui.postDelayed(this, 300)
        }
    }

    override fun onResume() {
        super.onResume()
        loadNotes()
        ui.post(poll)
    }

    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(poll)
        stopPlay()
    }

    // ---------- রেকর্ড শুরু/শেষ ----------
    private fun toggle() {
        if (VoiceService.recording) {
            startService(Intent(this, VoiceService::class.java).setAction(VoiceService.ACTION_STOP))
            return
        }
        val need = ArrayList<String>()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isNotEmpty()) requestPermissions(need.toTypedArray(), 1) else startRec()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRec()
        else Toast.makeText(this, "রেকর্ডের জন্য মাইক্রোফোনের অনুমতি লাগবে", Toast.LENGTH_LONG).show()
    }

    private fun startRec() {
        stopPlay()
        startForegroundService(Intent(this, VoiceService::class.java).setAction(VoiceService.ACTION_START))
    }

    // ---------- তালিকা ----------
    private fun noteUri(n: Note): Uri =
        ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, n.id)

    private fun loadNotes() {
        notes.clear()
        val proj = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED
        )
        try {
            val c = contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj,
                MediaStore.Audio.Media.RELATIVE_PATH + " LIKE ?", arrayOf("Music/IdeaNotes%"),
                MediaStore.Audio.Media.DATE_ADDED + " DESC"
            )
            if (c != null) {
                while (c.moveToNext()) {
                    notes.add(Note(c.getLong(0), c.getString(1) ?: "", c.getLong(2), c.getLong(3)))
                }
                c.close()
            }
        } catch (_: Exception) { }
        notesAdapter.notifyDataSetChanged()
    }

    private inner class NotesAdapter : BaseAdapter() {
        override fun getCount(): Int = notes.size
        override fun getItem(position: Int): Any = notes[position]
        override fun getItemId(position: Int): Long = notes[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val n = notes[position]
            val wrap = LinearLayout(this@VoiceActivity)
            wrap.orientation = LinearLayout.VERTICAL
            wrap.setPadding(0, 0, 0, dp(8))

            val card = LinearLayout(this@VoiceActivity)
            card.orientation = LinearLayout.VERTICAL
            card.setPadding(dp(14), dp(10), dp(14), dp(10))
            val bg = GradientDrawable()
            bg.setColor(Color.parseColor("#1F232A"))
            bg.cornerRadius = dp(12).toFloat()
            card.background = bg

            card.addView(label(n.name.removeSuffix(".m4a"), 16f, bold = true))
            val date = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(n.dateSec * 1000))
            val dur = if (n.durMs > 0) "  •  " + fmt(n.durMs) else ""
            card.addView(label(date + dur, 13f, "#9AA0A6"), lp(top = 2))

            val row = LinearLayout(this@VoiceActivity)
            row.orientation = LinearLayout.HORIZONTAL
            fun add(text: String, bg2: String, f: () -> Unit) {
                val b = button(text, bg2, 16f) { f() }
                val p = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                p.marginEnd = dp(6)
                row.addView(b, p)
            }
            add(if (playingId == n.id) "⏸" else "▶", "#2E7D32") { togglePlay(n) }
            add("✏", "#3A4150") { rename(n) }
            add("⤴", "#3A4150") { share(n) }
            add("🗑", "#8B2E2E") { confirmDelete(n) }
            card.addView(row, lp(top = 8))

            wrap.addView(card)
            return wrap
        }
    }

    private fun togglePlay(n: Note) {
        if (VoiceService.recording) {
            Toast.makeText(this, "রেকর্ড চলার সময় প্লে করা যাবে না", Toast.LENGTH_SHORT).show()
            return
        }
        if (playingId == n.id) { stopPlay(); return }
        stopPlay()
        try {
            val mp = MediaPlayer()
            mp.setDataSource(this, noteUri(n))
            mp.prepare()
            mp.setOnCompletionListener { stopPlay() }
            mp.start()
            player = mp
            playingId = n.id
        } catch (e: Exception) {
            Toast.makeText(this, "প্লে করা যায়নি", Toast.LENGTH_SHORT).show()
        }
        notesAdapter.notifyDataSetChanged()
    }

    private fun stopPlay() {
        try { player?.release() } catch (_: Exception) { }
        player = null
        playingId = -1L
        notesAdapter.notifyDataSetChanged()
    }

    private fun rename(n: Note) {
        val et = EditText(this)
        et.setText(n.name.removeSuffix(".m4a"))
        AlertDialog.Builder(this)
            .setTitle("নাম বদলান")
            .setView(et)
            .setPositiveButton("ঠিক আছে") { _, _ ->
                val nn = et.text.toString().trim().filter { it !in "\\/:*?\"<>|" }
                if (nn.isNotEmpty()) {
                    try {
                        val cv = ContentValues()
                        cv.put(MediaStore.Audio.Media.DISPLAY_NAME, "$nn.m4a")
                        contentResolver.update(noteUri(n), cv, null, null)
                    } catch (e: Exception) {
                        Toast.makeText(this, "নাম বদলানো যায়নি", Toast.LENGTH_SHORT).show()
                    }
                    loadNotes()
                }
            }
            .setNegativeButton("বাতিল", null)
            .show()
    }

    private fun share(n: Note) {
        val i = Intent(Intent.ACTION_SEND)
        i.type = "audio/mp4"
        i.putExtra(Intent.EXTRA_STREAM, noteUri(n))
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(i, "শেয়ার করুন"))
    }

    private fun confirmDelete(n: Note) {
        AlertDialog.Builder(this)
            .setTitle("মুছে ফেলবেন?")
            .setMessage(n.name.removeSuffix(".m4a"))
            .setPositiveButton("মুছুন") { _, _ ->
                if (playingId == n.id) stopPlay()
                try {
                    contentResolver.delete(noteUri(n), null, null)
                } catch (e: Exception) {
                    Toast.makeText(this, "মোছা যায়নি", Toast.LENGTH_SHORT).show()
                }
                loadNotes()
            }
            .setNegativeButton("না", null)
            .show()
    }
}
