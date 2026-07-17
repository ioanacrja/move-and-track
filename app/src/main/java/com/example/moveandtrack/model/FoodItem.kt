package com.example.moveandtrack.data.model

data class FoodItem(
    val name: String = "",
    val grams: Int = 0,
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fats: Double = 0.0,
    val barcode: String? = null
)