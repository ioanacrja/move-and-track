package com.example.moveandtrack.model

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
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
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.moveandtrack.R
import com.example.moveandtrack.data.model.Food
import com.example.moveandtrack.data.model.Recipe
import com.example.moveandtrack.ui.MainActivity
import com.example.moveandtrack.ui.adapters.FoodAdapter
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class FoodSearchActivity : AppCompatActivity() {

    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private lateinit var searchInput: MaterialAutoCompleteTextView
    private lateinit var recyclerFoods: RecyclerView
    private lateinit var foodAdapter: FoodAdapter

    private val allFoods      = mutableListOf<Food>()
    private val filteredFoods = mutableListOf<Food>()

    private var mealType: String = "breakfast"

    private lateinit var recentSection: LinearLayout
    private lateinit var recentChipsContainer: LinearLayout
    private val recentFoods = mutableListOf<Pair<Food, Double>>()

    // Ingredient list built while the recipe dialog is open
    private data class IngredientEntry(val food: Food, val grams: Double)
    private val recipeIngredients = mutableListOf<IngredientEntry>()

    private var openCreateRecipeOnLoad = false

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_food_search)

        mealType    = intent.getStringExtra("meal") ?: "breakfast"
        searchInput = findViewById(R.id.search_input)
        recyclerFoods = findViewById(R.id.recycler_foods)
        recentSection            = findViewById(R.id.recent_section)
        recentChipsContainer     = findViewById(R.id.recent_chips_container)
        val btnCreate       = findViewById<MaterialButton>(R.id.btn_create_aliment)
        val btnCreateRecipe = findViewById<MaterialButton>(R.id.btn_create_recipe)
        val bottomNav       = findViewById<BottomNavigationView>(R.id.bottom_nav)
        val btnBack         = findViewById<ImageButton>(R.id.btn_back)

        // RecyclerView setup
        foodAdapter = FoodAdapter(filteredFoods) { selectedFood -> showFoodPopup(selectedFood) }
        recyclerFoods.layoutManager = LinearLayoutManager(this)
        recyclerFoods.adapter = foodAdapter

        // Filter as user types
        searchInput.addTextChangedListener {
            val q = it.toString().lowercase().trim()
            filteredFoods.clear()
            filteredFoods.addAll(allFoods.filter { f -> f.name.lowercase().contains(q) })
            foodAdapter.notifyDataSetChanged()
            recentSection.visibility     = if (q.isEmpty() && recentFoods.isNotEmpty()) View.VISIBLE else View.GONE
        }

        // ── Create New Aliment ────────────────────────────────────────────────
        btnCreate.setOnClickListener {
            val dialogView = layoutInflater.inflate(R.layout.dialog_create_aliment, null)
            val dialog = AlertDialog.Builder(this, R.style.AppTheme_Dialog)
                .setView(dialogView).setNegativeButton("Cancel", null).create()
            dialog.show()
            dialog.window?.setLayout(
                (resources.displayMetrics.widthPixels * 0.9).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT)

            val name        = dialogView.findViewById<EditText>(R.id.edit_name)
            val kcal        = dialogView.findViewById<EditText>(R.id.edit_kcal)
            val protein     = dialogView.findViewById<EditText>(R.id.edit_protein)
            val carbs       = dialogView.findViewById<EditText>(R.id.edit_carbs)
            val fats        = dialogView.findViewById<EditText>(R.id.edit_fats)
            val cholesterol = dialogView.findViewById<EditText>(R.id.edit_cholesterol)
            val satFats     = dialogView.findViewById<EditText>(R.id.edit_satfats)
            val sugar       = dialogView.findViewById<EditText>(R.id.edit_sugar)
            val fiber       = dialogView.findViewById<EditText>(R.id.edit_fiber)
            val sodium      = dialogView.findViewById<EditText>(R.id.edit_sodium)
            val saveBtn     = dialogView.findViewById<Button>(R.id.btn_save_aliment)
            val servingCont = dialogView.findViewById<LinearLayout>(R.id.serving_sizes_container)
            val btnAddSrv   = dialogView.findViewById<android.widget.Button>(R.id.btn_add_serving_size)
            val greyHint = android.content.res.ColorStateList.valueOf(Color.parseColor("#AAAAAA"))
            listOf(name, kcal, protein, carbs, fats, cholesterol, satFats, sugar, fiber, sodium)
                .forEach { field ->
                    (field.parent?.parent as? com.google.android.material.textfield.TextInputLayout)
                        ?.let { it.defaultHintTextColor = greyHint; it.hintTextColor = greyHint }
                }

            // Serving size rows for this dialog
            val srvRows = mutableListOf<Pair<EditText, EditText>>()

            btnAddSrv.setOnClickListener {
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
                    setHintTextColor(Color.parseColor("#AAAAAA"))
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    setBackgroundColor(Color.parseColor("#333333"))
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        .apply { setMargins(0, 0, dp(6), 0) }
                }
                val gramsEt = EditText(this).apply {
                    hint = "g"
                    setHintTextColor(Color.parseColor("#AAAAAA"))
                    setTextColor(Color.WHITE)
                    textSize = 14f
                    inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                    setBackgroundColor(Color.parseColor("#333333"))
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(dp(72), LinearLayout.LayoutParams.WRAP_CONTENT)
                        .apply { setMargins(0, 0, dp(6), 0) }
                }
                val removeBtn = TextView(this).apply {
                    text = "✕"
                    textSize = 16f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setTextColor(Color.parseColor("#FF5722"))
                    setPadding(dp(8), dp(4), 0, dp(4))
                }
                val pair = nameEt to gramsEt
                removeBtn.setOnClickListener { servingCont.removeView(row); srvRows.remove(pair) }
                row.addView(nameEt); row.addView(gramsEt); row.addView(removeBtn)
                servingCont.addView(row)
                srvRows.add(pair)
            }

            saveBtn.setOnClickListener {
                val alimentName = name.text.toString().trim()
                if (alimentName.isEmpty()) {
                    Toast.makeText(this, "Please enter aliment name", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val servingSizes = srvRows.mapNotNull { (n, g) ->
                    val sn = n.text.toString().trim()
                    val sg = g.text.toString().toDoubleOrNull()
                    if (sn.isNotEmpty() && sg != null && sg > 0)
                        com.example.moveandtrack.data.model.ServingSize(sn, sg) else null
                }
                dialog.dismiss()
                searchInput.setText("")
                db.collection("custom_aliments").whereEqualTo("name", alimentName).get()
                    .addOnSuccessListener { docs ->
                        if (!docs.isEmpty) {
                            Toast.makeText(this, "This aliment already exists", Toast.LENGTH_SHORT).show()
                        } else {
                            val aliment = com.example.moveandtrack.data.model.Aliment(
                                name        = alimentName,
                                kcal        = kcal.text.toString().toDoubleOrNull()        ?: 0.0,
                                protein     = protein.text.toString().toDoubleOrNull()     ?: 0.0,
                                carbs       = carbs.text.toString().toDoubleOrNull()       ?: 0.0,
                                fats        = fats.text.toString().toDoubleOrNull()        ?: 0.0,
                                cholesterol = cholesterol.text.toString().toDoubleOrNull() ?: 0.0,
                                satFats     = satFats.text.toString().toDoubleOrNull()     ?: 0.0,
                                sugar       = sugar.text.toString().toDoubleOrNull()       ?: 0.0,
                                fiber       = fiber.text.toString().toDoubleOrNull()       ?: 0.0,
                                sodium      = sodium.text.toString().toDoubleOrNull()      ?: 0.0,
                                servingSizes = servingSizes
                            )
                            db.collection("custom_aliments").add(aliment)
                                .addOnSuccessListener {
                                    Toast.makeText(this, "Aliment saved!", Toast.LENGTH_SHORT).show()
                                    fetchFoods()
                                }
                                .addOnFailureListener {
                                    Toast.makeText(this, "Error saving aliment", Toast.LENGTH_SHORT).show()
                                }
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(this, "Error checking aliment", Toast.LENGTH_SHORT).show()
                    }
            }
        }

        // ── Create Recipe ─────────────────────────────────────────────────────
        btnCreateRecipe.setOnClickListener { showCreateRecipeDialog() }

        openCreateRecipeOnLoad = intent.getBooleanExtra("OPEN_CREATE_RECIPE", false)
        fetchFoods()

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

        btnBack.setOnClickListener { onBackPressed() }
        searchInput.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) recyclerFoods.smoothScrollToPosition(0)
        }
    }

    // ── Fetch foods + recipes ─────────────────────────────────────────────────

    private fun fetchFoods() {
        allFoods.clear()
        db.collection("foods").get().addOnSuccessListener { result ->
            for (doc in result) allFoods.add(doc.toObject(Food::class.java))
            db.collection("custom_aliments").get().addOnSuccessListener { customResult ->
                for (doc in customResult) allFoods.add(doc.toObject(Food::class.java))
                refreshList()
            }
        }
    }

    private fun refreshList() {
        val uniqueFoods = allFoods.distinctBy { it.name }
        filteredFoods.clear()
        filteredFoods.addAll(uniqueFoods)
        foodAdapter.notifyDataSetChanged()
        if (recentFoods.isEmpty()) loadRecentFoodsForMeal()
        if (openCreateRecipeOnLoad) {
            openCreateRecipeOnLoad = false
            showCreateRecipeDialog()
        }
    }

    private fun loadRecentFoodsForMeal() {
        val uid = auth.currentUser?.uid ?: return
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()

        val datesToCheck = (1..7).map { daysAgo ->
            cal.time = Date()
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            sdf.format(cal.time)
        }

        fun tryDate(index: Int) {
            if (index >= datesToCheck.size) return
            val dateKey = datesToCheck[index]

            db.collection("users").document(uid)
                .collection("journal").document(dateKey)
                .get()
                .addOnSuccessListener { doc ->
                    if (!doc.exists()) { tryDate(index + 1); return@addOnSuccessListener }

                    @Suppress("UNCHECKED_CAST")
                    val mealList = doc.get(mealType) as? List<Map<String, Any>>
                    if (mealList.isNullOrEmpty()) { tryDate(index + 1); return@addOnSuccessListener }

                    recentFoods.clear()
                    for (map in mealList) {
                        val name  = map["name"]  as? String ?: continue
                        val grams = (map["grams"] as? Number)?.toDouble() ?: 100.0
                        val food  = allFoods.find { it.name == name } ?: Food(
                            name        = name,
                            kcal        = (map["kcal"]        as? Number)?.toDouble() ?: 0.0,
                            protein     = (map["protein"]     as? Number)?.toDouble() ?: 0.0,
                            carbs       = (map["carbs"]       as? Number)?.toDouble() ?: 0.0,
                            fats        = (map["fats"]        as? Number)?.toDouble() ?: 0.0,
                            fiber       = (map["fiber"]       as? Number)?.toDouble() ?: 0.0,
                            sugar       = (map["sugar"]       as? Number)?.toDouble() ?: 0.0,
                            cholesterol = (map["cholesterol"] as? Number)?.toDouble() ?: 0.0,
                            sodium      = (map["sodium"]      as? Number)?.toDouble() ?: 0.0,
                            satFats     = (map["satFats"]     as? Number)?.toDouble() ?: 0.0,
                        )
                        recentFoods.add(Pair(food, grams))
                    }
                    displayRecentChips()
                }
                .addOnFailureListener { tryDate(index + 1) }
        }

        tryDate(0)
    }

    private fun displayRecentChips() {
        recentChipsContainer.removeAllViews()
        for ((food, grams) in recentFoods) {
            val chip = TextView(this).apply {
                text = "${food.name}\n${grams.toInt()}g"
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setBackgroundResource(R.drawable.chip_background)
                setTextColor(Color.WHITE)
                textSize = 13f
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, dp(8), 0) }
                layoutParams = params
                setOnClickListener { showFoodPopup(food, prefilledGrams = grams) }
            }
            recentChipsContainer.addView(chip)
        }
        if (recentFoods.isNotEmpty() && searchInput.text.isNullOrEmpty()) {
            recentSection.visibility = View.VISIBLE
        }
    }

    // ── Recipe creation ───────────────────────────────────────────────────────

    private fun showCreateRecipeDialog() {
        recipeIngredients.clear()
        val dialogView = layoutInflater.inflate(R.layout.dialog_create_recipe, null)

        val editName             = dialogView.findViewById<EditText>(R.id.edit_recipe_name)
        val ingredientsContainer = dialogView.findViewById<LinearLayout>(R.id.ingredients_container)
        val btnAddIngredient     = dialogView.findViewById<Button>(R.id.btn_add_ingredient)
        val btnSave              = dialogView.findViewById<Button>(R.id.btn_save_recipe)

        val dialog = AlertDialog.Builder(this, R.style.AppTheme_Dialog)
            .setView(dialogView)
            .setNegativeButton("Cancel", null)
            .create()

        fun addIngredientRow(entry: IngredientEntry) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity     = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT)
            }

            row.addView(TextView(this).apply {
                text     = "${entry.food.name}  —  ${entry.grams.toInt()} g"
                textSize = 14f
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })

            row.addView(TextView(this).apply {
                text     = "✕"
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#FF5722"))
                setPadding(dp(12), dp(4), dp(4), dp(4))
                setOnClickListener {
                    recipeIngredients.remove(entry)
                    ingredientsContainer.removeView(row)
                }
            })

            ingredientsContainer.addView(row)

            // Divider
            ingredientsContainer.addView(android.view.View(this).apply {
                setBackgroundColor(Color.parseColor("#3A3A3A"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
            })
        }

        btnAddIngredient.setOnClickListener {
            showIngredientPickerDialog { food, grams ->
                val entry = IngredientEntry(food, grams)
                recipeIngredients.add(entry)
                addIngredientRow(entry)
            }
        }

        btnSave.setOnClickListener {
            val name = editName.text.toString().trim()
            if (name.isEmpty()) {
                Toast.makeText(this, "Please enter a recipe name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (recipeIngredients.isEmpty()) {
                Toast.makeText(this, "Add at least one ingredient", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            saveRecipe(name)
            dialog.dismiss()
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun showIngredientPickerDialog(onSelected: (Food, Double) -> Unit) {
        // Only non-recipe foods as ingredients (no 🍽 prefix)
        val ingredientFoods   = allFoods.filter { !it.name.startsWith("🍽") }.toMutableList()
        val ingredientFiltered = ingredientFoods.toMutableList()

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

        val pickerAdapter = FoodAdapter(ingredientFiltered) { selectedFood ->
            pickerDialog?.dismiss()
            showGramsInputDialog(selectedFood, onSelected)
        }
        pickerRecycler.layoutManager = LinearLayoutManager(this)
        pickerRecycler.adapter = pickerAdapter

        searchField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val q = s.toString().lowercase()
                ingredientFiltered.clear()
                ingredientFiltered.addAll(ingredientFoods.filter { it.name.lowercase().contains(q) })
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

    private fun showGramsInputDialog(food: Food, onSelected: (Food, Double) -> Unit) {
        val ctx = this
        val input = EditText(ctx).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                        android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#333333"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            hint = "grams"
            setHintTextColor(Color.parseColor("#AAAAAA"))
        }

        val spinnerServing = android.widget.Spinner(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            visibility = android.view.View.GONE
        }

        val getActualGrams = setupServingSizes(ctx, food, spinnerServing, input) {}

        val inputRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        input.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        inputRow.addView(input)
        inputRow.addView(spinnerServing)

        val wrapper = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(8))
        }
        wrapper.addView(TextView(ctx).apply {
            text      = food.name
            textSize  = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(12)) }
        })
        wrapper.addView(inputRow)

        val gramsDialog = AlertDialog.Builder(ctx, R.style.AppTheme_Dialog)
            .setView(wrapper)
            .setPositiveButton("Add") { _, _ ->
                val grams = getActualGrams()
                if (grams > 0) onSelected(food, grams)
            }
            .setNegativeButton("Cancel", null)
            .create()
        gramsDialog.show()
    }

    private fun saveRecipe(name: String) {
        val uid = auth.currentUser?.uid ?: return
        val totalGrams = recipeIngredients.sumOf { it.grams }
        if (totalGrams == 0.0) return
        val factor = 100.0 / totalGrams

        fun sum(selector: (Food) -> Double) =
            recipeIngredients.sumOf { selector(it.food) * (it.grams / 100.0) } * factor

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
            sodium      = sum { it.sodium }
        )

        db.collection("users").document(uid).collection("mt_recipes")
            .add(recipe)
            .addOnSuccessListener {
                Toast.makeText(this, "Recipe \"$name\" saved!", Toast.LENGTH_SHORT).show()
                fetchFoods()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to save recipe", Toast.LENGTH_SHORT).show()
            }
    }

    // ── Food popup (log to journal) ───────────────────────────────────────────

    @SuppressLint("MissingInflatedId")
    private fun showFoodPopup(food: Food, prefilledGrams: Double? = null) {
        val dialogView      = layoutInflater.inflate(R.layout.dialog_food_popup, null)
        val textFoodName    = dialogView.findViewById<TextView>(R.id.text_food_name)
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
        val btnAddToJournal = dialogView.findViewById<Button>(R.id.btn_add_to_journal)

        textFoodName.text = food.name

        val spinnerServing = dialogView.findViewById<android.widget.Spinner>(R.id.spinner_serving)

        lateinit var getActualGrams: () -> Double

        fun updateNutrition() {
            val actualGrams = getActualGrams()
            val factor = actualGrams / 100.0
            textKcal.text        = "${"%.0f".format(food.kcal        * factor)} kcal"
            textProtein.text     = "${"%.1f".format(food.protein     * factor)} g protein"
            textCarbs.text       = "${"%.1f".format(food.carbs       * factor)} g carbs"
            textFats.text        = "${"%.1f".format(food.fats        * factor)} g fats"
            textCholesterol.text = "Cholesterol: ${"%.1f".format(food.cholesterol * factor)} mg"
            textSatFats.text     = "Saturated Fats: ${"%.1f".format(food.satFats  * factor)} g"
            textSugar.text       = "Sugar: ${"%.1f".format(food.sugar             * factor)} g"
            textFiber.text       = "Fiber: ${"%.1f".format(food.fiber             * factor)} g"
            textSodium.text      = "Sodium: ${"%.1f".format(food.sodium           * factor)} mg"
        }

        getActualGrams = setupServingSizes(this, food, spinnerServing, editGrams, prefilledGrams) { updateNutrition() }

        updateNutrition()
        editGrams.addTextChangedListener { updateNutrition() }

        btnSeeMore.setOnClickListener {
            detailsSection.visibility =
                if (detailsSection.visibility == LinearLayout.GONE) LinearLayout.VISIBLE
                else LinearLayout.GONE
        }

        val dialog = AlertDialog.Builder(this, R.style.AppTheme_Dialog)
            .setView(dialogView).setNegativeButton("Cancel", null).create()

        btnAddToJournal.setOnClickListener {
            val grams = getActualGrams()
            val resultIntent = Intent().apply {
                putExtra("meal",        mealType)
                putExtra("food_name",   food.name)
                putExtra("kcal",        food.kcal)
                putExtra("protein",     food.protein)
                putExtra("carbs",       food.carbs)
                putExtra("fats",        food.fats)
                putExtra("fiber",       food.fiber)
                putExtra("sugar",       food.sugar)
                putExtra("cholesterol", food.cholesterol)
                putExtra("sodium",      food.sodium)
                putExtra("satFats",     food.satFats)
                putExtra("grams",       grams)
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT)
        if (prefilledGrams != null) {
            editGrams.post { editGrams.selectAll() }
        }
    }
}
