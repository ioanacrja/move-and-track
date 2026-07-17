package com.example.moveandtrack.model

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import com.example.moveandtrack.data.model.Food

/**
 * Wires up the serving size [spinner] for [food].
 * Returns a lambda that resolves the current "actual grams" from [editGrams].
 *
 * UX:
 *   - Spinner hidden when food has no serving sizes (plain grams input, unchanged).
 *   - Spinner shown with options ["grams", "serving 1", "serving 2", …].
 *   - "grams" selected (default): editGrams hint = "grams", value is direct grams.
 *   - Serving selected: editGrams hint = "count", pre-fills "1", value = count × serving.grams.
 */
fun setupServingSizes(
    context: Context,
    food: Food,
    spinner: Spinner,
    editGrams: EditText,
    initialGrams: Double? = null,
    onChanged: () -> Unit
): () -> Double {
    if (food.servingSizes.isEmpty()) {
        spinner.visibility = View.GONE
        if (initialGrams != null) editGrams.setText(initialGrams.toInt().toString())
        return { editGrams.text.toString().toDoubleOrNull() ?: 100.0 }
    }

    spinner.visibility = View.VISIBLE

    fun dp(n: Int) = (n * context.resources.displayMetrics.density).toInt()

    val options = listOf("grams") + food.servingSizes.map { "${it.name} (${it.grams.toInt()}g)" }

    val adapter = object : ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, options) {
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
            (super.getView(position, convertView, parent) as TextView).also {
                it.setTextColor(Color.WHITE)
                it.textSize = 14f
            }

        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View =
            (super.getDropDownView(position, convertView, parent) as TextView).also {
                it.setTextColor(Color.WHITE)
                it.setBackgroundColor(Color.parseColor("#333333"))
                it.setPadding(dp(16), dp(12), dp(16), dp(12))
            }
    }
    spinner.adapter = adapter

    var selectedPosition = 0
    var firstSelection = true

    spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
            selectedPosition = position
            if (position == 0) {
                editGrams.hint = "grams"
                if (firstSelection && initialGrams != null) {
                    editGrams.setText(initialGrams.toInt().toString())
                } else if (!firstSelection) {
                    editGrams.setText("")
                }
            } else {
                editGrams.hint = "count"
                editGrams.setText("1")
                editGrams.selectAll()
            }
            firstSelection = false
            onChanged()
        }

        override fun onNothingSelected(parent: AdapterView<*>?) {}
    }

    return {
        val text = editGrams.text.toString()
        if (selectedPosition == 0) {
            text.toDoubleOrNull() ?: 100.0
        } else {
            (text.toDoubleOrNull() ?: 1.0) * food.servingSizes[selectedPosition - 1].grams
        }
    }
}
