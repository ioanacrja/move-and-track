package com.example.moveandtrack.data.model

data class Meal(
    val name: String = "", // "Breakfast", "Lunch", "Dinner", or "Snack"
    val foods: List<FoodItem> = emptyList()
) {
    fun totalCalories() = foods.sumOf { it.calories }
    fun totalProtein() = foods.sumOf { it.protein }
    fun totalCarbs() = foods.sumOf { it.carbs }
    fun totalFats() = foods.sumOf { it.fats }
}