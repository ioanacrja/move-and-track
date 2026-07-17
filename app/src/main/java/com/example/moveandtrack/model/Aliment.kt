package com.example.moveandtrack.data.model

data class Aliment(
    val name: String = "",
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fats: Double = 0.0,
    val cholesterol: Double = 0.0,
    val satFats: Double = 0.0,
    val sugar: Double = 0.0,
    val fiber: Double = 0.0,
    val sodium: Double = 0.0,
    val barcode: String = "",
    val servingSizes: List<ServingSize> = emptyList()
)