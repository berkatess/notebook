package com.ba.data.note.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp

@Keep
data class NoteRemoteDto(
    val title: String = "",
    val content: String = "",
    val categoryId: String? = null,
    val createdAtMillis: Timestamp? = null,
    val updatedAtMillis: Timestamp? = null
)