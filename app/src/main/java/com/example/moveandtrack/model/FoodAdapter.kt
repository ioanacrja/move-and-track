package com.example.moveandtrack.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.moveandtrack.R
import com.example.moveandtrack.data.model.Food

class FoodAdapter(
    private val foods: List<Food>,
    private val onClick: (Food) -> Unit
) : RecyclerView.Adapter<FoodAdapter.FoodViewHolder>() {

    class FoodViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        val name: TextView = view.findViewById(R.id.text_food_name)
        val calories: TextView = view.findViewById(R.id.text_calories)
        val protein: TextView = view.findViewById(R.id.text_protein)
        val carbs: TextView = view.findViewById(R.id.text_carbs)
        val fats: TextView = view.findViewById(R.id.text_fats)

    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FoodViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_food_card, parent, false)

        return FoodViewHolder(view)
    }

    override fun onBindViewHolder(holder: FoodViewHolder, position: Int) {

        val food = foods[position]

        holder.name.text = food.name
        holder.calories.text = "${"%.1f".format(food.kcal)} kcal"
        holder.protein.text = "Protein ${"%.1f".format(food.protein)}g"
        holder.carbs.text = "Carbs ${"%.1f".format(food.carbs)}g"
        holder.fats.text = "Fats ${"%.1f".format(food.fats)}g"

        holder.itemView.setOnClickListener {
            onClick(food)
        }
    }

    override fun getItemCount(): Int {
        return foods.size
    }
}