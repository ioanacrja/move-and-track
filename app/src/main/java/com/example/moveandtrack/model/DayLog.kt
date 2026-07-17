package com.example.moveandtrack.data.model

import com.google.firebase.Timestamp

data class DayLog(
    val date: Timestamp = Timestamp.now(),
    val meals: List<Meal> = emptyList()
)