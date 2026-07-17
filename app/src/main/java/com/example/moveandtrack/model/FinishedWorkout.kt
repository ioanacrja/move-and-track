package com.example.moveandtrack.model

import com.google.firebase.Timestamp

data class FinishedWorkout(
    val id: String = "",
    val templateName: String = "",
    val templateId: String = "",
    val durationSeconds: Long = 0,
    val timestamp: Timestamp? = null
)
