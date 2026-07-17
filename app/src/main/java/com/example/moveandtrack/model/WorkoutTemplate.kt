package com.example.moveandtrack.model

data class WorkoutTemplate(
    val id: String = "",
    val name: String = "",
    val entries: List<Map<String, Any>> = emptyList()
)
