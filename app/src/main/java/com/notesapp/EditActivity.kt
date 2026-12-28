package com.notesapp

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EditActivity : Activity() {

    private lateinit var prefs: android.content.SharedPreferences
    private var noteId: Long = -1L
    private lateinit var inputTitle: EditText
    private lateinit var inputBody: EditText
    private lateinit var btnDelete: TextView
    private lateinit var txtScreenTitle: TextView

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

        noteId = intent.getLongExtra("id", -1L)
        val title = intent.getStringExtra("title") ?: ""
        val body = intent.getStringExtra("body") ?: ""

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
