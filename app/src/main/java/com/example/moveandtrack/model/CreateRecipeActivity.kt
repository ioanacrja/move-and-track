package com.example.moveandtrack.model

import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.moveandtrack.R
import com.example.moveandtrack.data.model.Food
import com.example.moveandtrack.data.model.Recipe
import com.example.moveandtrack.data.model.RecipeIngredient
import com.example.moveandtrack.ui.MainActivity
import com.example.moveandtrack.ui.adapters.FoodAdapter
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.zxing.integration.android.IntentIntegrator

class CreateRecipeActivity : AppCompatActivity() {

    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val allFoods = mutableListOf<Food>()

    private data class IngredientEntry(val food: Food, var grams: Double)
    private val ingredients = mutableListOf<IngredientEntry>()

    private lateinit var ingredientsContainer: LinearLayout
    private lateinit var summarySection: LinearLayout
    private lateinit var textTotalGrams: TextView
    private lateinit var textSummaryMacros: TextView

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_recipe)

        val editName             = findViewById<TextInputEditText>(R.id.edit_recipe_name)
        ingredientsContainer     = findViewById(R.id.ingredients_container)
        summarySection           = findViewById(R.id.summary_section)
        textTotalGrams           = findViewById(R.id.text_total_grams)
        textSummaryMacros        = findViewById(R.id.text_summary_macros)
        val btnAddIngredient     = findViewById<MaterialButton>(R.id.btn_add_ingredient)
        val btnScanIngredient    = findViewById<ImageButton>(R.id.btn_scan_ingredient)
        val btnSave              = findViewById<MaterialButton>(R.id.btn_save_recipe)
        val btnBack              = findViewById<ImageButton>(R.id.btn_back)
        val bottomNav            = findViewById<BottomNavigationView>(R.id.bottom_nav)

        val editDocId      = intent.getStringExtra("edit_doc_id")
        val editRecipeName = intent.getStringExtra("edit_recipe_name")
        val editUid        = auth.currentUser?.uid

        if (editDocId != null && editUid != null) {
            findViewById<TextView>(R.id.text_title).text = "Edit Recipe"
            btnSave.text = "Update Recipe"
            editName.setText(editRecipeName ?: "")

            db.collection("users").document(editUid)
                .collection("mt_recipes").document(editDocId)
                .get()
                .addOnSuccessListener { doc ->
                    val r = doc.toObject(Recipe::class.java) ?: return@addOnSuccessListener
                    for (ri in r.ingredients) {
                        val food = Food(
                            name = ri.foodName, kcal = ri.kcal,
                            protein = ri.protein, carbs = ri.carbs, fats = ri.fats,
                            cholesterol = ri.cholesterol, satFats = ri.satFats,
                            sugar = ri.sugar, fiber = ri.fiber, sodium = ri.sodium
                        )
                        val entry = IngredientEntry(food, ri.grams)
                        ingredients.add(entry)
                        addIngredientRow(entry)
                    }
                    updateSummary()
                }
        }

        btnBack.setOnClickListener { finish() }

        btnScanIngredient.setOnClickListener { scanBarcode() }

        btnAddIngredient.setOnClickListener {
            showIngredientPickerDialog { food, grams ->
                val entry = IngredientEntry(food, grams)
                ingredients.add(entry)
                addIngredientRow(entry)
                updateSummary()
            }
        }

        btnSave.setOnClickListener {
            val name = editName.text.toString().trim()
            if (name.isEmpty()) {
                Toast.makeText(this, "Please enter a recipe name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (ingredients.isEmpty()) {
                Toast.makeText(this, "Add at least one ingredient", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            saveRecipe(name, editDocId)
            val intent = Intent(this, MainActivity::class.java)
            intent.putExtra("selected_tab", "home")
            startActivity(intent)
            finish()
        }

        bottomNav.setOnItemSelectedListener { item ->
            val intent = Intent(this, MainActivity::class.java)
            when (item.itemId) {
                R.id.nav_home     -> intent.putExtra("selected_tab", "home")
                R.id.nav_workouts -> intent.putExtra("selected_tab", "workouts")
                R.id.nav_calendar -> intent.putExtra("selected_tab", "calendar")
                R.id.nav_stats    -> intent.putExtra("selected_tab", "stats")
                R.id.nav_profile  -> intent.putExtra("selected_tab", "profile")
            }
            startActivity(intent)
            finish()
            true
        }

        fetchFoods()
    }

    private fun updateSummary() {
        val totalGrams = ingredients.sumOf { it.grams }
        if (totalGrams == 0.0) {
            summarySection.visibility = View.GONE
            return
        }
        summarySection.visibility = View.VISIBLE
        val factor = 100.0 / totalGrams
        fun sum(sel: (Food) -> Double) =
            ingredients.sumOf { sel(it.food) * (it.grams / 100.0) } * factor
        textTotalGrams.text    = "TOTAL QUANTITY: ${totalGrams.toInt()} g"
        textSummaryMacros.text =
            "${"%.1f".format(sum { it.kcal })} kcal  ·  " +
            "P ${"%.1f".format(sum { it.protein })}g  ·  " +
            "C ${"%.1f".format(sum { it.carbs })}g  ·  " +
            "F ${"%.1f".format(sum { it.fats })}g   /100g"
    }

    private fun fetchFoods() {
        val uid = auth.currentUser?.uid
        allFoods.clear()
        db.collection("foods").get().addOnSuccessListener { result ->
            for (doc in result) allFoods.add(doc.toObject(Food::class.java))
            db.collection("custom_aliments").get().addOnSuccessListener { customResult ->
                for (doc in customResult) allFoods.add(doc.toObject(Food::class.java))
                if (uid != null) {
                    db.collection("users").document(uid).collection("mt_recipes").get()
                        .addOnSuccessListener { recipeResult ->
                            for (doc in recipeResult) {
                                val r = doc.toObject(Recipe::class.java)
                                allFoods.add(Food(
                                    name = "🍽 ${r.name}",
                                    kcal = r.kcal, protein = r.protein,
                                    carbs = r.carbs, fats = r.fats,
                                    cholesterol = r.cholesterol, satFats = r.satFats,
                                    sugar = r.sugar, fiber = r.fiber, sodium = r.sodium
                                ))
                            }
                        }
                }
            }
        }
    }

    private fun addIngredientRow(entry: IngredientEntry) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity     = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val label = TextView(this).apply {
            text     = "${entry.food.name}  —  ${entry.grams.toInt()} g"
            textSize = 14f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        // Tap the label to edit quantity for this ingredient
        label.setOnClickListener {
            showIngredientDetailDialog(entry.food, initialGrams = entry.grams, buttonLabel = "Save Changes") { newGrams ->
                entry.grams = newGrams
                label.text = "${entry.food.name}  —  ${newGrams.toInt()} g"
                updateSummary()
            }
        }

        val removeBtn = TextView(this).apply {
            text     = "✕"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FF5722"))
            setPadding(dp(12), dp(4), dp(4), dp(4))
            setOnClickListener {
                val idx = ingredientsContainer.indexOfChild(row)
                if (idx >= 0 && idx + 1 < ingredientsContainer.childCount) {
                    ingredientsContainer.removeViewAt(idx + 1)
                }
                ingredientsContainer.removeView(row)
                ingredients.remove(entry)
                updateSummary()
            }
        }

        row.addView(label)
        row.addView(removeBtn)

        ingredientsContainer.addView(row)
        ingredientsContainer.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#3A3A3A"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        })
    }

    private fun showIngredientPickerDialog(onSelected: (Food, Double) -> Unit) {
        val pickerFoods    = allFoods.filter { !it.name.startsWith("🍽") }.toMutableList()
        val pickerFiltered = pickerFoods.toMutableList()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }

        val searchField = EditText(this).apply {
            hint = "Search ingredient"
            setHintTextColor(Color.parseColor("#AAAAAA"))
            setTextColor(Color.WHITE)
            textSize = 15f
            setBackgroundColor(Color.parseColor("#333333"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(8)) }
        }
        layout.addView(searchField)

        val pickerRecycler = RecyclerView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.45).toInt())
        }
        layout.addView(pickerRecycler)

        var pickerDialog: AlertDialog? = null

        val pickerAdapter = FoodAdapter(pickerFiltered) { selectedFood ->
            pickerDialog?.dismiss()
            showIngredientDetailDialog(
                food = selectedFood,
                initialGrams = 100.0,
                buttonLabel = "Add to Recipe",
                onConfirm = { grams -> onSelected(selectedFood, grams) }
            )
        }
        pickerRecycler.layoutManager = LinearLayoutManager(this)
        pickerRecycler.adapter = pickerAdapter

        searchField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s.toString().lowercase()
                pickerFiltered.clear()
                pickerFiltered.addAll(pickerFoods.filter { it.name.lowercase().contains(q) })
                pickerAdapter.notifyDataSetChanged()
            }
        })

        pickerDialog = AlertDialog.Builder(this, R.style.AppTheme_Dialog)
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .create()
        pickerDialog!!.show()
        pickerDialog!!.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    // Shared detail popup used both for adding a new ingredient and editing an existing one.
    private fun showIngredientDetailDialog(
        food: Food,
        initialGrams: Double,
        buttonLabel: String,
        onConfirm: (Double) -> Unit
    ) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_food_popup, null)

        dialogView.findViewById<TextView>(R.id.text_food_name).text = food.name

        val editGrams       = dialogView.findViewById<EditText>(R.id.edit_grams)
        val textKcal        = dialogView.findViewById<TextView>(R.id.text_kcal)
        val textProtein     = dialogView.findViewById<TextView>(R.id.text_protein)
        val textCarbs       = dialogView.findViewById<TextView>(R.id.text_carbs)
        val textFats        = dialogView.findViewById<TextView>(R.id.text_fats)
        val detailsSection  = dialogView.findViewById<LinearLayout>(R.id.details_section)
        val textCholesterol = dialogView.findViewById<TextView>(R.id.text_cholesterol)
        val textSatFats     = dialogView.findViewById<TextView>(R.id.text_sat_fats)
        val textSugar       = dialogView.findViewById<TextView>(R.id.text_sugar)
        val textFiber       = dialogView.findViewById<TextView>(R.id.text_fiber)
        val textSodium      = dialogView.findViewById<TextView>(R.id.text_sodium)
        val btnSeeMore      = dialogView.findViewById<Button>(R.id.btn_see_more)
        val btnAction       = dialogView.findViewById<Button>(R.id.btn_add_to_journal)
        val spinnerServing  = dialogView.findViewById<android.widget.Spinner>(R.id.spinner_serving)

        btnAction.text = buttonLabel
        editGrams.setText(initialGrams.toInt().toString())
        editGrams.selectAll()

        lateinit var getActualGrams: () -> Double

        fun updateNutrition() {
            val factor = getActualGrams() / 100.0
            textKcal.text        = "${"%.0f".format(food.kcal        * factor)} kcal"
            textProtein.text     = "${"%.1f".format(food.protein     * factor)} g protein"
            textCarbs.text       = "${"%.1f".format(food.carbs       * factor)} g carbs"
            textFats.text        = "${"%.1f".format(food.fats        * factor)} g fats"
            textCholesterol.text = "Cholesterol: ${"%.1f".format(food.cholesterol * factor)} mg"
            textSatFats.text     = "Saturated fats: ${"%.1f".format(food.satFats  * factor)} g"
            textSugar.text       = "Sugar: ${"%.1f".format(food.sugar       * factor)} g"
            textFiber.text       = "Fiber: ${"%.1f".format(food.fiber       * factor)} g"
            textSodium.text      = "Sodium: ${"%.1f".format(food.sodium     * factor)} mg"
        }

        getActualGrams = setupServingSizes(this, food, spinnerServing, editGrams) { updateNutrition() }

        updateNutrition()
        editGrams.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { updateNutrition() }
        })

        btnSeeMore.setOnClickListener {
            detailsSection.visibility =
                if (detailsSection.visibility == LinearLayout.GONE) LinearLayout.VISIBLE
                else LinearLayout.GONE
        }

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this, R.style.AppTheme_Dialog)
            .setView(dialogView)
            .setNegativeButton("Cancel", null)
            .create()

        btnAction.setOnClickListener {
            val grams = getActualGrams()
            if (grams > 0) {
                onConfirm(grams)
                dialog.dismiss()
            }
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun scanBarcode() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                arrayOf(android.Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST)
            return
        }
        launchScanner()
    }

    private fun launchScanner() {
        IntentIntegrator(this)
            .setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES)
            .setPrompt("Scan a food barcode")
            .setBeepEnabled(false)
            .setCaptureActivity(com.example.moveandtrack.ui.PortraitCaptureActivity::class.java)
            .initiateScan()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST &&
                grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            launchScanner()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val barcodeResult = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (barcodeResult != null) {
            barcodeResult.contents?.let { lookupBarcode(it) }
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    private fun lookupBarcode(barcode: String) {
        db.collection("foods").whereEqualTo("barcode", barcode).get()
            .addOnSuccessListener { snap ->
                if (!snap.isEmpty) {
                    showIngredientDetailDialog(foodFromDoc(snap.documents[0]), 100.0, "Add to Recipe") { grams ->
                        val entry = IngredientEntry(foodFromDoc(snap.documents[0]), grams)
                        ingredients.add(entry)
                        addIngredientRow(entry)
                        updateSummary()
                    }
                } else {
                    db.collection("custom_aliments").whereEqualTo("barcode", barcode).get()
                        .addOnSuccessListener { snap2 ->
                            if (!snap2.isEmpty) {
                                val food = foodFromDoc(snap2.documents[0])
                                showIngredientDetailDialog(food, 100.0, "Add to Recipe") { grams ->
                                    val entry = IngredientEntry(food, grams)
                                    ingredients.add(entry)
                                    addIngredientRow(entry)
                                    updateSummary()
                                }
                            } else {
                                androidx.appcompat.app.AlertDialog.Builder(this, R.style.AppTheme_Dialog)
                                    .setTitle("Aliment not found")
                                    .setMessage("No aliment was found for this barcode. Create one?")
                                    .setPositiveButton("Create Aliment") { _, _ ->
                                        val i = Intent(this, CreateAlimentActivity::class.java)
                                        i.putExtra("barcode", barcode)
                                        startActivity(i)
                                    }
                                    .setNegativeButton("Cancel", null)
                                    .show()
                            }
                        }
                        .addOnFailureListener {
                            Toast.makeText(this, "Lookup failed", Toast.LENGTH_SHORT).show()
                        }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lookup failed", Toast.LENGTH_SHORT).show()
            }
    }

    private fun foodFromDoc(doc: DocumentSnapshot): Food {
        fun d(k: String) = (doc.getDouble(k) ?: doc.getLong(k)?.toDouble()) ?: 0.0
        @Suppress("UNCHECKED_CAST")
        val servings = (doc.get("servingSizes") as? List<Map<String, Any>>)
            ?.map { com.example.moveandtrack.data.model.ServingSize(
                it["name"] as? String ?: "",
                (it["grams"] as? Double) ?: (it["grams"] as? Long)?.toDouble() ?: 0.0
            ) } ?: emptyList()
        return Food(
            name = doc.getString("name") ?: "",
            kcal = d("kcal"), protein = d("protein"), carbs = d("carbs"), fats = d("fats"),
            cholesterol = d("cholesterol"), satFats = d("satFats"),
            sugar = d("sugar"), fiber = d("fiber"), sodium = d("sodium"),
            servingSizes = servings
        )
    }

    companion object {
        private const val CAMERA_PERMISSION_REQUEST = 1003
    }

    private fun saveRecipe(name: String, docId: String?) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            Toast.makeText(this, "Not signed in", Toast.LENGTH_SHORT).show()
            return
        }
        val totalGrams = ingredients.sumOf { it.grams }
        if (totalGrams == 0.0) {
            Toast.makeText(this, "Add at least one ingredient", Toast.LENGTH_SHORT).show()
            return
        }
        val factor = 100.0 / totalGrams

        fun sum(selector: (Food) -> Double) =
            ingredients.sumOf { selector(it.food) * (it.grams / 100.0) } * factor

        val recipeIngredients = ingredients.map { e ->
            RecipeIngredient(
                foodName = e.food.name, grams = e.grams,
                kcal = e.food.kcal, protein = e.food.protein,
                carbs = e.food.carbs, fats = e.food.fats,
                cholesterol = e.food.cholesterol, satFats = e.food.satFats,
                sugar = e.food.sugar, fiber = e.food.fiber, sodium = e.food.sodium
            )
        }

        val recipe = Recipe(
            name        = name,
            kcal        = sum { it.kcal },
            protein     = sum { it.protein },
            carbs       = sum { it.carbs },
            fats        = sum { it.fats },
            cholesterol = sum { it.cholesterol },
            satFats     = sum { it.satFats },
            sugar       = sum { it.sugar },
            fiber       = sum { it.fiber },
            sodium      = sum { it.sodium },
            ingredients = recipeIngredients
        )

        val ref = db.collection("users").document(uid).collection("mt_recipes")
        if (docId != null) {
            ref.document(docId).set(recipe)
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Failed to update recipe: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        } else {
            ref.add(recipe)
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Failed to save recipe: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }
}
