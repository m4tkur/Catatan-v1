package com.notesapp

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

class NoteAdapter(
    private val ctx: Context,
    private val items: List<Note>
) : BaseAdapter() {

    override fun getCount() = items.size
    override fun getItem(position: Int) = items[position]
    override fun getItemId(position: Int) = items[position].id

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val v = convertView ?: LayoutInflater.from(ctx)
            .inflate(R.layout.item_note, parent, false)
        val n = items[position]
        v.findViewById<TextView>(R.id.txtTitle).text =
            n.title.ifBlank { "(Tanpa judul)" }
        v.findViewById<TextView>(R.id.txtBody).text =
            n.body.ifBlank { "(Kosong)" }
        v.findViewById<TextView>(R.id.txtTime).text = n.time
        return v
    }
}
