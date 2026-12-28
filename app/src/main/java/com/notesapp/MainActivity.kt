package com.notesapp

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var prefs: android.content.SharedPreferences
    private val allNotes = mutableListOf<Note>()
    private val filtered = mutableListOf<Note>()
    private lateinit var adapter: NoteAdapter
    private lateinit var listView: ListView
    private lateinit var searchInput: EditText
    private lateinit var txtEmpty: TextView
    private var pendingBackup = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("notes", Context.MODE_PRIVATE)
        listView = findViewById(R.id.listView)
        searchInput = findViewById(R.id.inputSearch)
        txtEmpty = findViewById(R.id.txtEmpty)

        adapter = NoteAdapter(this, filtered) { note -> togglePin(note) }
        listView.adapter = adapter

        findViewById<ImageButton>(R.id.btnAdd).setOnClickListener {
            startActivity(Intent(this, EditActivity::class.java))
        }

        findViewById<ImageButton>(R.id.btnBackup).setOnClickListener {
            checkPermissionAndBackup()
        }

        listView.setOnItemClickListener { _, _, pos, _ ->
            val n = filtered[pos]
            val i = Intent(this, EditActivity::class.java).apply {
                putExtra("id", n.id)
                putExtra("title", n.title)
                putExtra("body", n.body)
                putExtra("time", n.time)
            }
            startActivity(i)
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { applyFilter() }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    override fun onResume() {
        super.onResume()
        loadNotes()
        applyFilter()
        if (pendingBackup && hasStoragePermission()) {
            pendingBackup = false
            doBackup()
        }
    }

    private fun togglePin(note: Note) {
        note.pinned = !note.pinned
        saveNotes()
        applyFilter()
    }

    private fun saveNotes() {
        val arr = JSONArray()
        allNotes.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("title", n.title)
                put("body", n.body)
                put("time", n.time)
                put("pinned", n.pinned)
            })
        }
        prefs.edit().putString("data", arr.toString()).apply()
    }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun checkPermissionAndBackup() {
        if (hasStoragePermission()) {
            doBackup()
            return
        }
        pendingBackup = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Toast.makeText(this, "Izinkan akses semua file untuk backup ke folder Catatan", Toast.LENGTH_LONG).show()
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 100)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                pendingBackup = false
                doBackup()
            } else {
                pendingBackup = false
                Toast.makeText(this, "Izin penyimpanan ditolak", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun doBackup() {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val sb = StringBuilder()
        sb.append("========================================\n")
        sb.append("BACKUP CATATAN\n")
        sb.append("Tanggal Backup : $now\n")
        sb.append("Total Catatan  : ${allNotes.size}\n")
        sb.append("========================================\n\n")

        allNotes.forEachIndexed { index, n ->
            sb.append("${index + 1}. Judul : ${n.title.ifBlank { "(Tanpa judul)" }}\n")
            sb.append("   Waktu : ${n.time}\n")
            sb.append("   Isi   :\n")
            n.body.lines().forEach { line ->
                sb.append("   $line\n")
            }
            sb.append("\n")
            if (index < allNotes.size - 1) {
                sb.append("----------------------------------------\n\n")
            }
        }

        try {
            val dir = File(Environment.getExternalStorageDirectory(), "Catatan")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "catatanku.txt")
            file.writeText(sb.toString(), Charsets.UTF_8)
            Toast.makeText(this, "Backup tersimpan:\n${file.absolutePath}", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal backup: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun loadNotes() {
        allNotes.clear()
        val raw = prefs.getString("data", "[]") ?: "[]"
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                allNotes.add(Note(
                    o.getLong("id"),
                    o.optString("title", ""),
                    o.optString("body", ""),
                    o.optString("time", ""),
                    o.optBoolean("pinned", false)
                ))
            }
        } catch (_: Exception) {}
    }

    private fun applyFilter() {
        allNotes.sortWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.id })
        val q = searchInput.text.toString().lowercase()
        filtered.clear()
        if (q.isEmpty()) filtered.addAll(allNotes)
        else allNotes.forEach {
            if (it.title.lowercase().contains(q) || it.body.lowercase().contains(q)) {
                filtered.add(it)
            }
        }
        adapter.notifyDataSetChanged()
        txtEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        listView.visibility = if (filtered.isEmpty()) View.GONE else View.VISIBLE
    }
}
