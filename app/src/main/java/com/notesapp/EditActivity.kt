package com.notesapp

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EditActivity : Activity() {

    private lateinit var prefs: android.content.SharedPreferences
    private var noteId: Long = -1L
    private var noteTime: String = ""
    private lateinit var inputTitle: EditText
    private lateinit var inputBody: EditText
    private lateinit var btnDelete: TextView
    private lateinit var txtScreenTitle: TextView
    private var pendingBackupContent: String? = null
    private var pendingBackupName: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)

        prefs = getSharedPreferences("notes", Context.MODE_PRIVATE)
        inputTitle = findViewById(R.id.inputTitle)
        inputBody = findViewById(R.id.inputBody)
        btnDelete = findViewById(R.id.btnDelete)
        txtScreenTitle = findViewById(R.id.txtScreenTitle)

        val btnBack = findViewById<ImageButton>(R.id.btnBack)
        val btnSave = findViewById<TextView>(R.id.btnSave)
        val btnBackupNote = findViewById<ImageButton>(R.id.btnBackupNote)

        noteId = intent.getLongExtra("id", -1L)
        val title = intent.getStringExtra("title") ?: ""
        val body = intent.getStringExtra("body") ?: ""
        noteTime = intent.getStringExtra("time") ?: ""

        if (noteId != -1L) {
            txtScreenTitle.text = "Edit Catatan"
            inputTitle.setText(title)
            inputBody.setText(body)
            btnDelete.visibility = View.VISIBLE
        } else {
            txtScreenTitle.text = "Catatan Baru"
            btnDelete.visibility = View.GONE
        }

        btnBack.setOnClickListener {
            autoSave()
            finish()
        }

        btnSave.setOnClickListener {
            val t = inputTitle.text.toString().trim()
            val b = inputBody.text.toString().trim()
            if (t.isEmpty() && b.isEmpty()) {
                Toast.makeText(this, "Isi minimal judul atau isi", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            saveNoteToPrefs(t, b, time)
            finish()
        }

        btnDelete.setOnClickListener {
            if (noteId != -1L) {
                deleteNoteFromPrefs()
                finish()
            }
        }

        btnBackupNote.setOnClickListener {
            backupSingleNote()
        }
    }

    override fun onPause() {
        super.onPause()
        if (!isFinishing) autoSave()
    }

    override fun onStop() {
        super.onStop()
        if (!isFinishing) autoSave()
    }

    private fun autoSave() {
        val t = inputTitle.text.toString().trim()
        val b = inputBody.text.toString().trim()
        if (t.isEmpty() && b.isEmpty()) return
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        saveNoteToPrefs(t, b, time)
    }

    private fun backupSingleNote() {
        val t = inputTitle.text.toString().trim()
        val b = inputBody.text.toString().trim()
        if (t.isEmpty() && b.isEmpty()) {
            Toast.makeText(this, "Tidak ada catatan untuk di-backup", Toast.LENGTH_SHORT).show()
            return
        }

        val nowFull = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val noteTimeDisplay = if (noteTime.isNotBlank()) noteTime else nowFull
        val safeTitle = t.ifBlank { "tanpa_judul" }.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
        val fileName = "catatan_${safeTitle}_${stamp}.txt"

        val sb = StringBuilder()
        sb.append("========================================\n")
        sb.append("BACKUP CATATAN\n")
        sb.append("Tanggal Backup : $nowFull\n")
        sb.append("========================================\n\n")
        sb.append("1. Judul : ${t.ifBlank { "(Tanpa judul)" }}\n")
        sb.append("   Waktu : $noteTimeDisplay\n")
        sb.append("   Isi   :\n")
        b.lines().forEach { line -> sb.append("   $line\n") }

        val content = sb.toString()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(content.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(this, "Backup tersimpan di:\nDownload/$fileName", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "Gagal membuat file backup", Toast.LENGTH_LONG).show()
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                    checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    pendingBackupContent = content
                    pendingBackupName = fileName
                    requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 200)
                    return
                }
                writeSingleFile(fileName, content)
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal backup: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun writeSingleFile(fileName: String, content: String) {
        try {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            file.writeText(content, Charsets.UTF_8)
            Toast.makeText(this, "Backup tersimpan:\n${file.absolutePath}", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal backup: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 200) {
            val content = pendingBackupContent
            val name = pendingBackupName
            pendingBackupContent = null
            pendingBackupName = null
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED && content != null && name != null) {
                writeSingleFile(name, content)
            } else {
                Toast.makeText(this, "Izin penyimpanan ditolak", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun saveNoteToPrefs(title: String, body: String, time: String) {
        val raw = prefs.getString("data", "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val newArr = JSONArray()

        if (noteId == -1L) {
            noteId = System.currentTimeMillis()
            txtScreenTitle.text = "Edit Catatan"
            btnDelete.visibility = View.VISIBLE
            newArr.put(JSONObject().apply {
                put("id", noteId)
                put("title", title)
                put("body", body)
                put("time", time)
                put("pinned", false)
            })
            for (i in 0 until arr.length()) newArr.put(arr.get(i))
        } else {
            var found = false
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.getLong("id") == noteId) {
                    o.put("title", title)
                    o.put("body", body)
                    o.put("time", time)
                    newArr.put(o)
                    found = true
                } else {
                    newArr.put(o)
                }
            }
            if (!found) {
                newArr.put(JSONObject().apply {
                    put("id", noteId)
                    put("title", title)
                    put("body", body)
                    put("time", time)
                    put("pinned", false)
                })
            }
        }
        prefs.edit().putString("data", newArr.toString()).apply()
    }

    private fun deleteNoteFromPrefs() {
        val raw = prefs.getString("data", "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val newArr = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.getLong("id") != noteId) newArr.put(o)
        }
        prefs.edit().putString("data", newArr.toString()).apply()
    }
}
