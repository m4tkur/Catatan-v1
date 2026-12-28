package com.notesapp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ListView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var prefs: android.content.SharedPreferences
    private val allNotes = mutableListOf<Note>()
    private val filtered = mutableListOf<Note>()
    private lateinit var adapter: NoteAdapter
    private lateinit var listView: ListView
    private lateinit var searchInput: EditText
    private lateinit var txtEmpty: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("notes", Context.MODE_PRIVATE)
        listView = findViewById(R.id.listView)
        searchInput = findViewById(R.id.inputSearch)
        txtEmpty = findViewById(R.id.txtEmpty)

        adapter = NoteAdapter(this, filtered)
        listView.adapter = adapter

        findViewById<ImageButton>(R.id.btnAdd).setOnClickListener {
            startActivity(Intent(this, EditActivity::class.java))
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
                    o.optString("time", "")
                ))
            }
        } catch (_: Exception) {}
    }

    private fun applyFilter() {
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
