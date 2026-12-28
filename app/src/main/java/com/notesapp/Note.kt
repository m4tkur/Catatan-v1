package com.notesapp

data class Note(
    val id: Long,
    var title: String,
    var body: String,
    var time: String,
    var pinned: Boolean = false
)
