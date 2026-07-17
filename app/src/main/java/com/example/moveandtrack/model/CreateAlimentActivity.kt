package com.example.moveandtrack.model

import android.os.Bundle
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.moveandtrack.R
import com.example.moveandtrack.data.model.Aliment
import com.example.moveandtrack.data.model.ServingSize
import com.google.firebase.firestore.FirebaseFirestore

class CreateAlimentActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val dialogView = layoutInflater.inflate(R.layout.dialog_create_aliment, null)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setNegativeButton("Cancel", null)
            .create()

        // Nutrient fields
        val name = dialogView.findViewById<EditText>(R.id.edit_name)
        val kcal = dialogView.findViewById<EditText>(R.id.edit_kcal)
        val protein = dialogView.findViewById<EditText>(R.id.edit_protein)
        val carbs = dialogView.findViewById<EditText>(R.id.edit_carbs)
        val fats = dialogView.findViewById<EditText>(R.id.edit_fats)
        val cholesterol = dialogView.findViewById<EditText>(R.id.edit_cholesterol)
        val satFats = dialogView.findViewById<EditText>(R.id.edit_satfats)
        val sugar = dialogView.findViewById<EditText>(R.id.edit_sugar)
        val fiber = dialogView.findViewById<EditText>(R.id.edit_fiber)
        val sodium = dialogView.findViewById<EditText>(R.id.edit_sodium)

        val barcodeLayout = dialogView.findViewById<android.view.View>(R.id.layout_barcode)
        val barcodeEdit = dialogView.findViewById<EditText>(R.id.edit_barcode)
        val prefillBarcode = intent.getStringExtra("barcode") ?: ""
        if (prefillBarcode.isNotEmpty()) {
            barcodeLayout.visibility = android.view.View.VISIBLE
            barcodeEdit.setText(prefillBarcode)
            barcodeEdit.isEnabled = false
        }

        val saveBtn = dialogView.findViewById<Button>(R.id.btn_save_aliment)
        val servingSizesContainer = dialogView.findViewById<LinearLayout>(R.id.serving_sizes_container)
        val btnAddServing = dialogView.findViewById<android.widget.Button>(R.id.btn_add_serving_size)

        fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

        // Track serving size row pairs (name EditText, grams EditText)
        val servingSizeRows = mutableListOf<Pair<EditText, EditText>>()

        btnAddServing.setOnClickListener {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, dp(8)) }
                gravity = android.view.Gravity.CENTER_VERTICAL
            }

            val nameEt = EditText(this).apply {
                hint = "e.g. medium egg"
                setHintTextColor(android.graphics.Color.parseColor("#AAAAAA"))
                setTextColor(android.graphics.Color.WHITE)
                textSize = 14f
                setBackgroundColor(android.graphics.Color.parseColor("#333333"))
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { setMargins(0, 0, dp(6), 0) }
            }

            val gramsEt = EditText(this).apply {
                hint = "g"
                setHintTextColor(android.graphics.Color.parseColor("#AAAAAA"))
                setTextColor(android.graphics.Color.WHITE)
                textSize = 14f
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                            android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                setBackgroundColor(android.graphics.Color.parseColor("#333333"))
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(dp(72), LinearLayout.LayoutParams.WRAP_CONTENT)
                    .apply { setMargins(0, 0, dp(6), 0) }
            }

            val removeBtn = TextView(this).apply {
                text = "✕"
                textSize = 16f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setTextColor(android.graphics.Color.parseColor("#FF5722"))
                setPadding(dp(8), dp(4), 0, dp(4))
            }

            val pair = nameEt to gramsEt
            removeBtn.setOnClickListener {
                servingSizesContainer.removeView(row)
                servingSizeRows.remove(pair)
            }

            row.addView(nameEt)
            row.addView(gramsEt)
            row.addView(removeBtn)
            servingSizesContainer.addView(row)
            servingSizeRows.add(pair)
            nameEt.requestFocus()
        }

        saveBtn.setOnClickListener {
            val alimentName = name.text.toString().trim()
            if (alimentName.isEmpty()) {
                Toast.makeText(this, "Please enter aliment name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val servingSizes = servingSizeRows.mapNotNull { (nameEt, gramsEt) ->
                val n = nameEt.text.toString().trim()
                val g = gramsEt.text.toString().toDoubleOrNull()
                if (n.isNotEmpty() && g != null && g > 0) ServingSize(n, g) else null
            }

            // Dismiss and leave immediately
            dialog.dismiss()
            finish()

            // Save to Firestore in the background
            db.collection("custom_aliments")
                .whereEqualTo("name", alimentName)
                .get()
                .addOnSuccessListener { docs ->
                    if (!docs.isEmpty) {
                        Toast.makeText(this, "This aliment already exists", Toast.LENGTH_SHORT).show()
                        return@addOnSuccessListener
                    }

                    val aliment = Aliment(
                        name = alimentName,
                        kcal = kcal.text.toString().toDoubleOrNull() ?: 0.0,
                        protein = protein.text.toString().toDoubleOrNull() ?: 0.0,
                        carbs = carbs.text.toString().toDoubleOrNull() ?: 0.0,
                        fats = fats.text.toString().toDoubleOrNull() ?: 0.0,
                        cholesterol = cholesterol.text.toString().toDoubleOrNull() ?: 0.0,
                        satFats = satFats.text.toString().toDoubleOrNull() ?: 0.0,
                        sugar = sugar.text.toString().toDoubleOrNull() ?: 0.0,
                        fiber = fiber.text.toString().toDoubleOrNull() ?: 0.0,
                        sodium = sodium.text.toString().toDoubleOrNull() ?: 0.0,
                        barcode = barcodeEdit.text.toString().trim(),
                        servingSizes = servingSizes
                    )

                    db.collection("custom_aliments")
                        .add(aliment)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Aliment saved!", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, "Error saving aliment", Toast.LENGTH_SHORT).show()
                        }
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Error checking aliment", Toast.LENGTH_SHORT).show()
                }
        }

        dialog.show()

        // Adjust dialog width
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

    }
}