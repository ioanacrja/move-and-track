package com.example.moveandtrack.model

data class UserProfile(
    val sex: String = "",
    val age: Int = 0,
    val height: Int = 0,
    val weight: Double = 0.0,
    val activityLevel: String = "",
    val weightLifting: Boolean = false,
    val goalType: String = "",

    val targetCalories: Int = 0,
    val targetProtein: Int = 0,
    val targetCarbs: Int = 0,
    val targetFats: Int = 0


)