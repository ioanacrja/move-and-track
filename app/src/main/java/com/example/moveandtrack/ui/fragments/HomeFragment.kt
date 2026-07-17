package com.example.moveandtrack.ui.fragments

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.example.moveandtrack.R
import com.example.moveandtrack.data.model.Food
import com.example.moveandtrack.data.model.Recipe
import com.example.moveandtrack.model.CreateAlimentActivity
import com.example.moveandtrack.model.FoodSearchActivity
import com.example.moveandtrack.ui.views.MacroRingView
import android.content.pm.PackageManager
import com.example.moveandtrack.ui.PortraitCaptureActivity
import com.google.zxing.integration.android.IntentIntegrator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class HomeFragment : Fragment() {

    private var isViewReady = false

    private val viewedDate = java.util.Calendar.getInstance()
    private lateinit var textCurrentDate: android.widget.TextView

    // Additional daily totals
    private var totalFiber = 0.0
    private var totalSugar = 0.0
    private var totalCholesterol = 0.0
    private var totalSodium = 0.0
    private var totalSatFats = 0.0

    private lateinit var textTotalFiber: TextView
    private lateinit var textTotalSugar: TextView
    private lateinit var textTotalCholesterol: TextView
    private lateinit var textTotalSodium: TextView
    private lateinit var textTotalSatFats: TextView

    private lateinit var breakfastContainer: LinearLayout
    private lateinit var lunchContainer: LinearLayout
    private lateinit var dinnerContainer: LinearLayout

    private lateinit var breakfastRing: MacroRingView
    private lateinit var lunchRing: MacroRingView
    private lateinit var dinnerRing: MacroRingView

    private lateinit var btnAddBreakfastFood: Button
    private lateinit var btnAddLunchFood: Button
    private lateinit var btnAddDinnerFood: Button

    private var breakfastMacros = Triple(0.0, 0.0, 0.0)
    private var lunchMacros = Triple(0.0, 0.0, 0.0)
    private var dinnerMacros = Triple(0.0, 0.0, 0.0)

    private lateinit var breakfastCalories: TextView
    private lateinit var breakfastProteinText: TextView
    private lateinit var breakfastCarbsText: TextView
    private lateinit var breakfastFatsText: TextView

    private lateinit var lunchCalories: TextView
    private lateinit var lunchProteinText: TextView
    private lateinit var lunchCarbsText: TextView
    private lateinit var lunchFatsText: TextView

    private lateinit var dinnerCalories: TextView
    private lateinit var dinnerProteinText: TextView
    private lateinit var dinnerCarbsText: TextView
    private lateinit var dinnerFatsText: TextView

    private var dailyTargetCalories = 0
    private var dailyTargetProtein = 0
    private var dailyTargetCarbs = 0
    private var dailyTargetFats = 0

    private lateinit var textTargetKcal: TextView
    private lateinit var textConsumedKcal: TextView

    private lateinit var textTotalCalories: TextView
    private lateinit var textCaloriesLabel: TextView
    private lateinit var textTotalProtein: TextView
    private lateinit var textTotalCarbs: TextView
    private lateinit var textTotalFats: TextView

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private lateinit var progressCalories: ProgressBar
    private lateinit var progressProtein: ProgressBar
    private lateinit var progressCarbs: ProgressBar
    private lateinit var progressFats: ProgressBar

    private var scanMeal = ""

    // ── Supplements ──────────────────────────────────────────────────────────

    private data class SupplementDef(val name: String, val unit: String)
    private data class SupplementEntry(val name: String, val unit: String, val quantity: Double?)

    private val ALL_SUPPLEMENTS = listOf(
        SupplementDef("Ashwagandha", "mg"),    SupplementDef("Beta-Alanine", "g"),
        SupplementDef("Calcium", "mg"),         SupplementDef("Collagen", "g"),
        SupplementDef("Creatine", "g"),         SupplementDef("Electrolytes", "g"),
        SupplementDef("Fiber", "g"),            SupplementDef("Glucosamine", "mg"),
        SupplementDef("Iron", "mg"),            SupplementDef("L-Carnitine", "mg"),
        SupplementDef("Magnesium", "mg"),       SupplementDef("Melatonin", "mg"),
        SupplementDef("Multivitamin", "tablets"), SupplementDef("Omega-3", "mg"),
        SupplementDef("Pre-Workout", "g"),      SupplementDef("Probiotics", "capsules"),
        SupplementDef("Vitamin B12", "mcg"),    SupplementDef("Vitamin C", "mg"),
        SupplementDef("Vitamin D", "IU"),       SupplementDef("Vitamin K2", "mcg"),
        SupplementDef("Zinc", "mg")
    )

    private lateinit var textSupplementsSummary: TextView
    private var todaySupplements = listOf<SupplementEntry>()
    private var usedSupplementEntries = listOf<SupplementEntry>()

    companion object {
        const val ADD_FOOD_REQUEST = 1001
        const val CAMERA_PERMISSION_REQUEST = 1002
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {

        val view = inflater.inflate(R.layout.fragment_home, container, false)

        progressCalories = view.findViewById(R.id.progress_calories)
        progressProtein  = view.findViewById(R.id.progress_protein)
        progressCarbs    = view.findViewById(R.id.progress_carbs)
        progressFats     = view.findViewById(R.id.progress_fats)

        // Containers & rings
        breakfastContainer = view.findViewById(R.id.breakfast_container)
        lunchContainer = view.findViewById(R.id.lunch_container)
        dinnerContainer = view.findViewById(R.id.dinner_container)
        breakfastRing = view.findViewById(R.id.breakfast_ring)
        lunchRing = view.findViewById(R.id.lunch_ring)
        dinnerRing = view.findViewById(R.id.dinner_ring)

        // Buttons
        btnAddBreakfastFood = view.findViewById(R.id.btn_add_breakfast_food)
        btnAddLunchFood = view.findViewById(R.id.btn_add_lunch_food)
        btnAddDinnerFood = view.findViewById(R.id.btn_add_dinner_food)

        // Calorie summary
        textTargetKcal = view.findViewById(R.id.text_target_kcal)
        textConsumedKcal = view.findViewById(R.id.text_consumed_kcal)

        // Macros UI
        textTotalCalories = view.findViewById(R.id.text_calories)
        textCaloriesLabel = view.findViewById(R.id.text_calories_label)
        textTotalProtein = view.findViewById(R.id.text_protein_progress)
        textTotalCarbs = view.findViewById(R.id.text_carbs_progress)
        textTotalFats = view.findViewById(R.id.text_fats_progress)

        // Additional nutritional values UI
        textTotalFiber = view.findViewById(R.id.text_fiber)
        textTotalSugar = view.findViewById(R.id.text_sugar)
        textTotalCholesterol = view.findViewById(R.id.text_cholesterol)
        textTotalSodium = view.findViewById(R.id.text_sodium)
        textTotalSatFats = view.findViewById(R.id.text_sat_fats)

        // Per-meal calorie and macro TextViews
        breakfastCalories = view.findViewById(R.id.breakfast_calories)
        breakfastProteinText = view.findViewById(R.id.breakfast_protein)
        breakfastCarbsText = view.findViewById(R.id.breakfast_carbs)
        breakfastFatsText = view.findViewById(R.id.breakfast_fats)

        lunchCalories = view.findViewById(R.id.lunch_calories)
        lunchProteinText = view.findViewById(R.id.lunch_protein)
        lunchCarbsText = view.findViewById(R.id.lunch_carbs)
        lunchFatsText = view.findViewById(R.id.lunch_fats)

        dinnerCalories = view.findViewById(R.id.dinner_calories)
        dinnerProteinText = view.findViewById(R.id.dinner_protein)
        dinnerCarbsText = view.findViewById(R.id.dinner_carbs)
        dinnerFatsText = view.findViewById(R.id.dinner_fats)

        btnAddBreakfastFood.setOnClickListener { openFoodSearch("breakfast") }
        btnAddLunchFood.setOnClickListener { openFoodSearch("lunch") }
        btnAddDinnerFood.setOnClickListener { openFoodSearch("dinner") }

        view.findViewById<View>(R.id.btn_scan_breakfast).setOnClickListener { scanBarcode("breakfast") }
        view.findViewById<View>(R.id.btn_scan_lunch).setOnClickListener { scanBarcode("lunch") }
        view.findViewById<View>(R.id.btn_scan_dinner).setOnClickListener { scanBarcode("dinner") }

        view.findViewById<View>(R.id.recipes_section).setOnClickListener { showRecipesOptions() }

        textSupplementsSummary = view.findViewById(R.id.text_supplements_summary)
        view.findViewById<View>(R.id.supplements_section).setOnClickListener { showSupplementsDialog() }

        isViewReady = true

        textCurrentDate = view.findViewById(R.id.text_current_date)
        view.findViewById<android.widget.ImageButton>(R.id.btn_prev_day).setOnClickListener { navigateDay(-1) }
        view.findViewById<android.widget.ImageButton>(R.id.btn_next_day).setOnClickListener { navigateDay(1) }
        updateDateLabel()

        loadProfileTargets()
        loadSavedFoods()
        loadSupplements()

        return view
    }

    private fun loadProfileTargets() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->

            // Supplement prefs — loaded first, before any early returns
            @Suppress("UNCHECKED_CAST")
            val supList = doc.get("supplementOrderedSupplements") as? List<Map<String, Any>> ?: emptyList()
            usedSupplementEntries = supList.mapNotNull { map ->
                val name = map["name"] as? String ?: return@mapNotNull null
                val unit = map["unit"] as? String ?: ""
                val qty  = (map["quantity"] as? Double) ?: (map["quantity"] as? Long)?.toDouble()
                SupplementEntry(name, unit, qty)
            }

            val profile = doc.get("profile") as? Map<*, *> ?: return@addOnSuccessListener
            dailyTargetCalories = (profile["targetCalories"] as? Long ?: 0L).toInt()
            dailyTargetProtein = (profile["targetProtein"] as? Long ?: 0L).toInt()
            dailyTargetCarbs = (profile["targetCarbs"] as? Long ?: 0L).toInt()
            dailyTargetFats = (profile["targetFats"] as? Long ?: 0L).toInt()
            textTargetKcal.text = "$dailyTargetCalories kcal"
            updateDailyTotalsUI()
        }
    }

    private fun dateKey(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            .format(viewedDate.time)

    private fun updateDateLabel() {
        val today = java.util.Calendar.getInstance()
        val label = when {
            isSameDay(viewedDate, today) -> "Today"
            isSameDay(viewedDate, (today.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_MONTH, -1) }) -> "Yesterday"
            else -> java.text.SimpleDateFormat("EEE, d MMM yyyy", java.util.Locale.getDefault())
                .format(viewedDate.time)
        }
        textCurrentDate.text = label
    }

    private fun isSameDay(a: java.util.Calendar, b: java.util.Calendar) =
        a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR) &&
        a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR)

    private fun navigateDay(delta: Int) {
        viewedDate.add(java.util.Calendar.DAY_OF_MONTH, delta)
        updateDateLabel()
        clearDayUI()
        loadSavedFoods()
        loadSupplements()
    }

    private fun clearDayUI() {
        if (!isAdded || view == null) return
        breakfastMacros = Triple(0.0, 0.0, 0.0)
        lunchMacros     = Triple(0.0, 0.0, 0.0)
        dinnerMacros    = Triple(0.0, 0.0, 0.0)
        totalFiber = 0.0; totalSugar = 0.0; totalCholesterol = 0.0
        totalSodium = 0.0; totalSatFats = 0.0
        breakfastContainer.removeAllViews()
        lunchContainer.removeAllViews()
        dinnerContainer.removeAllViews()
        breakfastRing.setMacros(0.0, 0.0, 0.0)
        lunchRing.setMacros(0.0, 0.0, 0.0)
        dinnerRing.setMacros(0.0, 0.0, 0.0)
        updateMealUI("breakfast"); updateMealUI("lunch"); updateMealUI("dinner")
        updateDailyTotalsUI()
        todaySupplements = listOf()
        updateSupplementsSummary()
    }

    private fun loadSavedFoods() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid)
            .collection("journal")
            .document(dateKey())
            .get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) return@addOnSuccessListener
                val data = doc.data ?: return@addOnSuccessListener

                listOf("breakfast", "lunch", "dinner").forEach { meal ->
                    val foods = data[meal] as? List<Map<String, Any>> ?: return@forEach
                    foods.forEach { foodMap ->
                        val name = foodMap["name"] as? String ?: return@forEach
                        fun num(key: String) = (foodMap[key] as? Double)
                            ?: (foodMap[key] as? Long)?.toDouble() ?: 0.0
                        val kcal      = num("kcal")
                        val protein   = num("protein")
                        val carbs     = num("carbs")
                        val fats      = num("fats")
                        val fiber     = num("fiber")
                        val sugar     = num("sugar")
                        val cholesterol = num("cholesterol")
                        val sodium    = num("sodium")
                        val satFats   = num("satFats")
                        val grams     = (foodMap["grams"] as? Double)
                            ?: (foodMap["grams"] as? Long)?.toDouble() ?: 100.0

                        val food = Food(
                            name = name,
                            kcal = kcal,
                            protein = protein,
                            carbs = carbs,
                            fats = fats,
                            cholesterol = cholesterol,
                            satFats = satFats,
                            sugar = sugar,
                            fiber = fiber,
                            sodium = sodium
                        )
                        @Suppress("UNCHECKED_CAST")
                        val rawIngs = foodMap["ingredients"] as? List<Map<String, Any>> ?: emptyList()
                        val ingredients = rawIngs.mapNotNull { m ->
                            val n = m["name"] as? String ?: return@mapNotNull null
                            val g = (m["grams"] as? Number)?.toDouble() ?: 0.0
                            Pair(n, g)
                        }
                        addFoodToMeal(meal, food, grams, saveToFirestore = false, ingredients = ingredients)
                    }
                }
            }
    }

    private fun openFoodSearch(meal: String) {
        val ctx = context ?: return
        val intent = Intent(ctx, FoodSearchActivity::class.java)
        intent.putExtra("meal", meal)
        startActivityForResult(intent, ADD_FOOD_REQUEST)
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    private fun showRecipesOptions() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_recipes_options, null)
        val dialog = AlertDialog.Builder(requireContext(), R.style.AppTheme_Dialog)
            .setView(dialogView)
            .create()

        dialogView.findViewById<View>(R.id.btn_my_recipes).setOnClickListener {
            dialog.dismiss()
            showMyRecipesDialog()
        }
        dialogView.findViewById<View>(R.id.btn_create_recipe_option).setOnClickListener {
            dialog.dismiss()
            launchCreateRecipe()
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.90).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun showMyRecipesDialog() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).collection("mt_recipes").get()
            .addOnSuccessListener { result ->
                val ctx = requireContext()
                val dialogView = layoutInflater.inflate(R.layout.dialog_my_recipes, null)
                val container  = dialogView.findViewById<LinearLayout>(R.id.recipes_container)

                // Declared here so card click listeners can reference it via closure
                var myRecipesDialog: androidx.appcompat.app.AlertDialog? = null

                if (result.isEmpty) {
                    val emptyView = TextView(ctx).apply {
                        text = "No recipes yet.\nTap 'Create Recipe' to get started."
                        textSize = 14f
                        setTextColor(android.graphics.Color.parseColor("#AAAAAA"))
                        gravity = android.view.Gravity.CENTER
                        setPadding(0, dp(12), 0, dp(12))
                    }
                    container.addView(emptyView)
                } else {
                    // Build list of (recipeName, cardView) for search filtering
                    val recipeCards = mutableListOf<Pair<String, View>>()

                    for (doc in result) {
                        val r = doc.toObject(Recipe::class.java)
                        val cardView = layoutInflater.inflate(R.layout.item_recipe_card, container, false)
                        cardView.findViewById<TextView>(R.id.text_recipe_name).text    = r.name
                        cardView.findViewById<TextView>(R.id.text_recipe_kcal).text    = "${"%.1f".format(r.kcal)} kcal"
                        cardView.findViewById<TextView>(R.id.text_recipe_protein).text = "P ${"%.1f".format(r.protein)}g"
                        cardView.findViewById<TextView>(R.id.text_recipe_carbs).text   = "C ${"%.1f".format(r.carbs)}g"
                        cardView.findViewById<TextView>(R.id.text_recipe_fats).text    = "F ${"%.1f".format(r.fats)}g"

                        cardView.findViewById<TextView>(R.id.btn_delete_recipe).setOnClickListener {
                            AlertDialog.Builder(ctx, R.style.AppTheme_Dialog)
                                .setTitle("Delete Recipe")
                                .setMessage("Delete \"${r.name}\"?")
                                .setPositiveButton("Delete") { _, _ ->
                                    db.collection("users").document(uid)
                                        .collection("mt_recipes").document(doc.id)
                                        .delete()
                                        .addOnSuccessListener {
                                            container.removeView(cardView)
                                            recipeCards.removeAll { it.second == cardView }
                                            Toast.makeText(ctx, "\"${r.name}\" deleted", Toast.LENGTH_SHORT).show()
                                        }
                                        .addOnFailureListener {
                                            Toast.makeText(ctx, "Failed to delete", Toast.LENGTH_SHORT).show()
                                        }
                                }
                                .setNegativeButton("Cancel", null)
                                .show()
                        }

                        cardView.setOnClickListener {
                            myRecipesDialog?.dismiss()
                            val intent = Intent(requireContext(), com.example.moveandtrack.model.CreateRecipeActivity::class.java)
                            intent.putExtra("edit_doc_id", doc.id)
                            intent.putExtra("edit_recipe_name", r.name)
                            startActivity(intent)
                        }

                        recipeCards.add(r.name to cardView)
                        container.addView(cardView)
                    }

                    // Wire search bar
                    val searchRecipesEt = dialogView.findViewById<EditText>(R.id.search_recipes)
                    searchRecipesEt.addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                        override fun afterTextChanged(s: Editable?) {
                            val q = s.toString().lowercase().trim()
                            recipeCards.forEach { (name, card) ->
                                card.visibility = if (q.isEmpty() || name.lowercase().contains(q))
                                    View.VISIBLE else View.GONE
                            }
                        }
                    })
                }

                val scrollWrap = ScrollView(ctx).apply {
                    addView(dialogView)
                }

                val dialog = AlertDialog.Builder(ctx, R.style.AppTheme_Dialog)
                    .setView(scrollWrap)
                    .setPositiveButton("Close", null)
                    .create()
                myRecipesDialog = dialog
                dialog.show()
                dialog.window?.setLayout(
                    (resources.displayMetrics.widthPixels * 0.92).toInt(),
                    (resources.displayMetrics.heightPixels * 0.75).toInt()
                )
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Failed to load recipes", Toast.LENGTH_SHORT).show()
            }
    }

    private fun launchCreateRecipe() {
        startActivity(Intent(requireContext(), com.example.moveandtrack.model.CreateRecipeActivity::class.java))
    }

    private fun addFoodToMeal(
        meal: String, food: Food, grams: Double,
        saveToFirestore: Boolean = true,
        ingredients: List<Pair<String, Double>> = emptyList()
    ) {
        if (!isAdded || view == null) return

        // Mutable wrappers so the edit popup can update them without re-creating the row
        val currentGrams = doubleArrayOf(grams)
        // indices: 0=kcal 1=protein 2=carbs 3=fats 4=fiber 5=sugar 6=cholesterol 7=sodium 8=satFats
        val actuals = doubleArrayOf(
            food.kcal      * (grams / 100.0),
            food.protein   * (grams / 100.0),
            food.carbs     * (grams / 100.0),
            food.fats      * (grams / 100.0),
            food.fiber     * (grams / 100.0),
            food.sugar     * (grams / 100.0),
            food.cholesterol * (grams / 100.0),
            food.sodium    * (grams / 100.0),
            food.satFats   * (grams / 100.0)
        )

        // Update meal macros
        when (meal) {
            "breakfast" -> {
                breakfastMacros = Triple(
                    breakfastMacros.first + actuals[1],
                    breakfastMacros.second + actuals[2],
                    breakfastMacros.third + actuals[3]
                )
                breakfastRing.setMacros(
                    breakfastMacros.first,
                    breakfastMacros.second,
                    breakfastMacros.third
                )
            }
            "lunch" -> {
                lunchMacros = Triple(
                    lunchMacros.first + actuals[1],
                    lunchMacros.second + actuals[2],
                    lunchMacros.third + actuals[3]
                )
                lunchRing.setMacros(
                    lunchMacros.first,
                    lunchMacros.second,
                    lunchMacros.third
                )
            }
            "dinner" -> {
                dinnerMacros = Triple(
                    dinnerMacros.first + actuals[1],
                    dinnerMacros.second + actuals[2],
                    dinnerMacros.third + actuals[3]
                )
                dinnerRing.setMacros(
                    dinnerMacros.first,
                    dinnerMacros.second,
                    dinnerMacros.third
                )
            }
        }

        updateMealUI(meal)

        // Update additional nutrient totals
        totalFiber       += actuals[4]
        totalSugar       += actuals[5]
        totalCholesterol += actuals[6]
        totalSodium      += actuals[7]
        totalSatFats     += actuals[8]

        // Update UI once
        updateDailyTotalsUI()

        // Add food to UI (only show macros and calories)
        val container = when (meal) {
            "breakfast" -> breakfastContainer
            "lunch" -> lunchContainer
            else -> dinnerContainer
        }

        val ctx = context ?: return
        val density = resources.displayMetrics.density
        val revealPx = (72 * density).toInt()

        // Wrapper: FrameLayout that holds the red delete button behind the food row
        val wrapper = android.widget.FrameLayout(ctx)
        wrapper.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        // Red delete button (revealed on swipe, right-aligned)
        val deleteButton = LinearLayout(ctx)
        deleteButton.orientation = LinearLayout.HORIZONTAL
        deleteButton.gravity = android.view.Gravity.CENTER
        deleteButton.setBackgroundColor(android.graphics.Color.parseColor("#C62828"))
        val deleteParams = android.widget.FrameLayout.LayoutParams(revealPx, android.widget.FrameLayout.LayoutParams.MATCH_PARENT)
        deleteParams.gravity = android.view.Gravity.END
        deleteButton.layoutParams = deleteParams

        val binIcon = TextView(ctx)
        binIcon.text = "🗑"
        binIcon.textSize = 22f
        binIcon.gravity = android.view.Gravity.CENTER
        deleteButton.addView(binIcon)

        // Food row (foreground — slides left to reveal delete button)
        val rowView = LinearLayout(ctx)
        rowView.orientation = LinearLayout.VERTICAL
        rowView.setBackgroundColor(android.graphics.Color.parseColor("#2A2A2A"))
        rowView.layoutParams = android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
        )

        val nameText = TextView(ctx)
        nameText.setPadding(16, 8, 16, 0)
        nameText.text = "${food.name}  ${currentGrams[0].toInt()} g"
        nameText.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white))
        nameText.textSize = 15f
        nameText.setTypeface(null, android.graphics.Typeface.BOLD)

        val macroText = TextView(ctx)
        macroText.setPadding(16, 2, 16, 8)
        macroText.text = "${actuals[0].toInt()} kcal · ${actuals[1].toInt()}g prot · " +
                "${actuals[2].toInt()}g carbs · ${actuals[3].toInt()}g fats"
        macroText.setTextColor(android.graphics.Color.parseColor("#AAAAAA"))
        macroText.textSize = 12f

        rowView.addView(nameText)
        rowView.addView(macroText)

        if (ingredients.isNotEmpty()) {
            val ingContainer = LinearLayout(ctx)
            ingContainer.orientation = LinearLayout.VERTICAL
            ingContainer.setPadding(dp(16), 0, dp(16), dp(8))
            for ((ingName, ingGrams) in ingredients) {
                val ingText = TextView(ctx)
                ingText.text = "· $ingName  ${ingGrams.toInt()} g"
                ingText.setTextColor(android.graphics.Color.parseColor("#888888"))
                ingText.textSize = 12f
                ingContainer.addView(ingText)
            }
            rowView.addView(ingContainer)
        }

        wrapper.addView(deleteButton)
        wrapper.addView(rowView)

        // Deletion logic — extracted so both the button and the gesture can call it
        fun confirmDelete() {
            rowView.animate()
                .translationX(-rowView.width.toFloat())
                .alpha(0f)
                .setDuration(200)
                .withEndAction {
                    container.removeView(wrapper)
                    when (meal) {
                        "breakfast" -> {
                            breakfastMacros = Triple(
                                (breakfastMacros.first - actuals[1]).coerceAtLeast(0.0),
                                (breakfastMacros.second - actuals[2]).coerceAtLeast(0.0),
                                (breakfastMacros.third - actuals[3]).coerceAtLeast(0.0)
                            )
                            breakfastRing.setMacros(breakfastMacros.first, breakfastMacros.second, breakfastMacros.third)
                        }
                        "lunch" -> {
                            lunchMacros = Triple(
                                (lunchMacros.first - actuals[1]).coerceAtLeast(0.0),
                                (lunchMacros.second - actuals[2]).coerceAtLeast(0.0),
                                (lunchMacros.third - actuals[3]).coerceAtLeast(0.0)
                            )
                            lunchRing.setMacros(lunchMacros.first, lunchMacros.second, lunchMacros.third)
                        }
                        else -> {
                            dinnerMacros = Triple(
                                (dinnerMacros.first - actuals[1]).coerceAtLeast(0.0),
                                (dinnerMacros.second - actuals[2]).coerceAtLeast(0.0),
                                (dinnerMacros.third - actuals[3]).coerceAtLeast(0.0)
                            )
                            dinnerRing.setMacros(dinnerMacros.first, dinnerMacros.second, dinnerMacros.third)
                        }
                    }
                    updateMealUI(meal)
                    totalFiber       = (totalFiber       - actuals[4]).coerceAtLeast(0.0)
                    totalSugar       = (totalSugar       - actuals[5]).coerceAtLeast(0.0)
                    totalCholesterol = (totalCholesterol - actuals[6]).coerceAtLeast(0.0)
                    totalSodium      = (totalSodium      - actuals[7]).coerceAtLeast(0.0)
                    totalSatFats     = (totalSatFats     - actuals[8]).coerceAtLeast(0.0)
                    updateDailyTotalsUI()
                    deleteFoodFromFirestore(meal, food, currentGrams[0], ingredients)
                }
                .start()
        }

        deleteButton.setOnClickListener { confirmDelete() }

        // Swipe gesture: fling left reveals bin, fling right closes, tap on open row closes
        var isOpen = false
        val gestureDetector = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                return when {
                    !isOpen && dx < -150 && velocityX < -100 -> {
                        rowView.animate().translationX(-revealPx.toFloat()).setDuration(200).start()
                        isOpen = true
                        true
                    }
                    isOpen && dx > 80 -> {
                        rowView.animate().translationX(0f).setDuration(200).start()
                        isOpen = false
                        true
                    }
                    else -> false
                }
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (isOpen) {
                    rowView.animate().translationX(0f).setDuration(200).start()
                    isOpen = false
                    return true
                }
                showEditFoodPopup(meal, food, currentGrams, actuals, nameText, macroText, ingredients)
                return true
            }
        })

        rowView.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }

        container.addView(wrapper)

        if (saveToFirestore) saveFoodToFirestore(meal, food, grams, ingredients)
    }

    private fun updateMealUI(meal: String) {
        val macros = when (meal) {
            "breakfast" -> breakfastMacros
            "lunch"     -> lunchMacros
            else        -> dinnerMacros
        }
        val (protein, carbs, fats) = macros
        val kcal = protein * 4 + carbs * 4 + fats * 9

        when (meal) {
            "breakfast" -> {
                breakfastCalories.text  = "${kcal.toInt()} kcal"
                breakfastProteinText.text = "Protein ${protein.toInt()}g"
                breakfastCarbsText.text   = "Carbs ${carbs.toInt()}g"
                breakfastFatsText.text    = "Fats ${fats.toInt()}g"
            }
            "lunch" -> {
                lunchCalories.text  = "${kcal.toInt()} kcal"
                lunchProteinText.text = "Protein ${protein.toInt()}g"
                lunchCarbsText.text   = "Carbs ${carbs.toInt()}g"
                lunchFatsText.text    = "Fats ${fats.toInt()}g"
            }
            else -> {
                dinnerCalories.text  = "${kcal.toInt()} kcal"
                dinnerProteinText.text = "Protein ${protein.toInt()}g"
                dinnerCarbsText.text   = "Carbs ${carbs.toInt()}g"
                dinnerFatsText.text    = "Fats ${fats.toInt()}g"
            }
        }
    }

    private fun saveFoodToFirestore(
        meal: String, food: Food, grams: Double,
        ingredients: List<Pair<String, Double>> = emptyList()
    ) {
        val uid = auth.currentUser?.uid ?: return

        val foodData = hashMapOf<String, Any>(
            "name" to food.name,
            "kcal" to food.kcal,
            "protein" to food.protein,
            "carbs" to food.carbs,
            "fats" to food.fats,
            "fiber" to food.fiber,
            "sugar" to food.sugar,
            "cholesterol" to food.cholesterol,
            "sodium" to food.sodium,
            "satFats" to food.satFats,
            "grams" to grams
        )
        if (ingredients.isNotEmpty()) {
            foodData["ingredients"] = ingredients.map { (n, g) -> mapOf("name" to n, "grams" to g) }
        }

        // Single atomic write: creates the document if it doesn't exist, or merges into it
        // if it does. arrayUnion adds the food entry without overwriting other meal arrays.
        db.collection("users").document(uid)
            .collection("journal").document(dateKey())
            .set(
                hashMapOf<String, Any>(
                    meal to FieldValue.arrayUnion(foodData),
                    "targetCalories" to dailyTargetCalories,
                    "targetProtein"  to dailyTargetProtein,
                    "targetCarbs"    to dailyTargetCarbs,
                    "targetFats"     to dailyTargetFats
                ),
                SetOptions.merge()
            )
    }

    private fun deleteFoodFromFirestore(
        meal: String, food: Food, grams: Double,
        ingredients: List<Pair<String, Double>> = emptyList()
    ) {
        val uid = auth.currentUser?.uid ?: return

        val foodData = hashMapOf<String, Any>(
            "name" to food.name,
            "kcal" to food.kcal,
            "protein" to food.protein,
            "carbs" to food.carbs,
            "fats" to food.fats,
            "fiber" to food.fiber,
            "sugar" to food.sugar,
            "cholesterol" to food.cholesterol,
            "sodium" to food.sodium,
            "satFats" to food.satFats,
            "grams" to grams
        )
        if (ingredients.isNotEmpty()) {
            foodData["ingredients"] = ingredients.map { (n, g) -> mapOf("name" to n, "grams" to g) }
        }

        db.collection("users").document(uid)
            .collection("journal").document(dateKey())
            .update(meal, FieldValue.arrayRemove(foodData))
    }

    private fun updateDailyTotalsUI() {
        if (!isAdded || view == null) return

        val totalProtein = breakfastMacros.first + lunchMacros.first + dinnerMacros.first
        val totalCarbs = breakfastMacros.second + lunchMacros.second + dinnerMacros.second
        val totalFats = breakfastMacros.third + lunchMacros.third + dinnerMacros.third
        val totalCalories = totalProtein * 4 + totalCarbs * 4 + totalFats * 9

        val caloriesLeft = (dailyTargetCalories - totalCalories).toInt()

        textTargetKcal.text = "$dailyTargetCalories kcal"
        textConsumedKcal.text = "${totalCalories.toInt()} kcal"

        if (caloriesLeft >= 0) {
            textTotalCalories.text = "$caloriesLeft"
            textCaloriesLabel.text = "kcal left"
        } else {
            textTotalCalories.text = "${-caloriesLeft}"
            textCaloriesLabel.text = "kcal over"
        }

        // ✅ Progress %
        val progressPercent = if (dailyTargetCalories > 0) {
            ((totalCalories / dailyTargetCalories) * 100).toInt().coerceIn(0, 100)
        } else 0

        progressCalories.progress = progressPercent

        // ✅ COLOR CHANGE LOGIC
        val color = if (totalCalories <= dailyTargetCalories) {
            ContextCompat.getColor(requireContext(), R.color.primary)
        } else {
            ContextCompat.getColor(requireContext(), android.R.color.holo_red_light)
        }

        progressCalories.progressTintList = android.content.res.ColorStateList.valueOf(color)

        // Macros
        textTotalProtein.text = "Protein ${totalProtein.toInt()} / $dailyTargetProtein g"
        textTotalCarbs.text = "Carbs ${totalCarbs.toInt()} / $dailyTargetCarbs g"
        textTotalFats.text = "Fats ${totalFats.toInt()} / $dailyTargetFats g"

        progressProtein.progress = if (dailyTargetProtein > 0)
            ((totalProtein / dailyTargetProtein) * 100).toInt().coerceIn(0, 100) else 0
        progressCarbs.progress = if (dailyTargetCarbs > 0)
            ((totalCarbs / dailyTargetCarbs) * 100).toInt().coerceIn(0, 100) else 0
        progressFats.progress = if (dailyTargetFats > 0)
            ((totalFats / dailyTargetFats) * 100).toInt().coerceIn(0, 100) else 0

        val red = ContextCompat.getColor(requireContext(), android.R.color.holo_red_light)
        progressProtein.progressTintList = android.content.res.ColorStateList.valueOf(
            if (dailyTargetProtein > 0 && totalProtein > dailyTargetProtein) red
            else android.graphics.Color.parseColor("#4FC3F7"))
        progressCarbs.progressTintList = android.content.res.ColorStateList.valueOf(
            if (dailyTargetCarbs > 0 && totalCarbs > dailyTargetCarbs) red
            else android.graphics.Color.parseColor("#FFB74D"))
        progressFats.progressTintList = android.content.res.ColorStateList.valueOf(
            if (dailyTargetFats > 0 && totalFats > dailyTargetFats) red
            else android.graphics.Color.parseColor("#BA68C8"))

        // ANV
        textTotalFiber.text = "Fiber ${totalFiber.toInt()} g"
        textTotalSugar.text = "Sugar ${totalSugar.toInt()} g"
        textTotalCholesterol.text = "Cholesterol ${totalCholesterol.toInt()} mg"
        textTotalSodium.text = "Sodium ${totalSodium.toInt()} mg"
        textTotalSatFats.text = "Saturated Fats ${totalSatFats.toInt()} g"
}

    private fun showEditFoodPopup(
        meal: String,
        food: Food,
        currentGrams: DoubleArray,
        actuals: DoubleArray,
        nameText: TextView,
        macroText: TextView,
        ingredients: List<Pair<String, Double>> = emptyList()
    ) {
        val ctx = context ?: return
        val dialogView = LayoutInflater.from(ctx).inflate(R.layout.dialog_food_popup, null)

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
        val btnSave         = dialogView.findViewById<Button>(R.id.btn_add_to_journal)
        val spinnerServing   = dialogView.findViewById<android.widget.Spinner>(R.id.spinner_serving)

        btnSave.text = "Save Changes"

        // Pre-fill with current grams (custom grams mode, no chip selected)
        editGrams.setText(currentGrams[0].toInt().toString())

        lateinit var getActualGrams: () -> Double

        fun updateNutrition() {
            val factor = getActualGrams() / 100.0
            textKcal.text       = "${"%.0f".format(food.kcal       * factor)} kcal"
            textProtein.text    = "${"%.1f".format(food.protein    * factor)} g protein"
            textCarbs.text      = "${"%.1f".format(food.carbs      * factor)} g carbs"
            textFats.text       = "${"%.1f".format(food.fats       * factor)} g fats"
            textCholesterol.text = "Cholesterol: ${"%.1f".format(food.cholesterol * factor)} mg"
            textSatFats.text    = "Saturated Fats: ${"%.1f".format(food.satFats   * factor)} g"
            textSugar.text      = "Sugar: ${"%.1f".format(food.sugar     * factor)} g"
            textFiber.text      = "Fiber: ${"%.1f".format(food.fiber     * factor)} g"
            textSodium.text     = "Sodium: ${"%.1f".format(food.sodium   * factor)} mg"
        }

        getActualGrams = com.example.moveandtrack.model.setupServingSizes(
            ctx, food, spinnerServing, editGrams) { updateNutrition() }

        updateNutrition()
        editGrams.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { updateNutrition() }
        })

        btnSeeMore.setOnClickListener {
            detailsSection.visibility =
                if (detailsSection.visibility == LinearLayout.GONE) LinearLayout.VISIBLE else LinearLayout.GONE
        }

        val dialog = AlertDialog.Builder(ctx, R.style.AppTheme_Dialog)
            .setView(dialogView)
            .setNegativeButton("Cancel", null)
            .create()

        btnSave.setOnClickListener {
            val newGrams = getActualGrams()
            if (newGrams <= 0) { dialog.dismiss(); return@setOnClickListener }

            val oldGrams = currentGrams[0]
            val newFactor = newGrams / 100.0

            // Subtract old contributions
            when (meal) {
                "breakfast" -> {
                    breakfastMacros = Triple(
                        (breakfastMacros.first  - actuals[1]).coerceAtLeast(0.0),
                        (breakfastMacros.second - actuals[2]).coerceAtLeast(0.0),
                        (breakfastMacros.third  - actuals[3]).coerceAtLeast(0.0)
                    )
                    breakfastRing.setMacros(breakfastMacros.first, breakfastMacros.second, breakfastMacros.third)
                }
                "lunch" -> {
                    lunchMacros = Triple(
                        (lunchMacros.first  - actuals[1]).coerceAtLeast(0.0),
                        (lunchMacros.second - actuals[2]).coerceAtLeast(0.0),
                        (lunchMacros.third  - actuals[3]).coerceAtLeast(0.0)
                    )
                    lunchRing.setMacros(lunchMacros.first, lunchMacros.second, lunchMacros.third)
                }
                else -> {
                    dinnerMacros = Triple(
                        (dinnerMacros.first  - actuals[1]).coerceAtLeast(0.0),
                        (dinnerMacros.second - actuals[2]).coerceAtLeast(0.0),
                        (dinnerMacros.third  - actuals[3]).coerceAtLeast(0.0)
                    )
                    dinnerRing.setMacros(dinnerMacros.first, dinnerMacros.second, dinnerMacros.third)
                }
            }
            totalFiber       = (totalFiber       - actuals[4]).coerceAtLeast(0.0)
            totalSugar       = (totalSugar       - actuals[5]).coerceAtLeast(0.0)
            totalCholesterol = (totalCholesterol - actuals[6]).coerceAtLeast(0.0)
            totalSodium      = (totalSodium      - actuals[7]).coerceAtLeast(0.0)
            totalSatFats     = (totalSatFats     - actuals[8]).coerceAtLeast(0.0)

            // Recompute actuals for new grams
            actuals[0] = food.kcal        * newFactor
            actuals[1] = food.protein     * newFactor
            actuals[2] = food.carbs       * newFactor
            actuals[3] = food.fats        * newFactor
            actuals[4] = food.fiber       * newFactor
            actuals[5] = food.sugar       * newFactor
            actuals[6] = food.cholesterol * newFactor
            actuals[7] = food.sodium      * newFactor
            actuals[8] = food.satFats     * newFactor
            currentGrams[0] = newGrams

            // Add new contributions
            when (meal) {
                "breakfast" -> {
                    breakfastMacros = Triple(
                        breakfastMacros.first  + actuals[1],
                        breakfastMacros.second + actuals[2],
                        breakfastMacros.third  + actuals[3]
                    )
                    breakfastRing.setMacros(breakfastMacros.first, breakfastMacros.second, breakfastMacros.third)
                }
                "lunch" -> {
                    lunchMacros = Triple(
                        lunchMacros.first  + actuals[1],
                        lunchMacros.second + actuals[2],
                        lunchMacros.third  + actuals[3]
                    )
                    lunchRing.setMacros(lunchMacros.first, lunchMacros.second, lunchMacros.third)
                }
                else -> {
                    dinnerMacros = Triple(
                        dinnerMacros.first  + actuals[1],
                        dinnerMacros.second + actuals[2],
                        dinnerMacros.third  + actuals[3]
                    )
                    dinnerRing.setMacros(dinnerMacros.first, dinnerMacros.second, dinnerMacros.third)
                }
            }
            totalFiber       += actuals[4]
            totalSugar       += actuals[5]
            totalCholesterol += actuals[6]
            totalSodium      += actuals[7]
            totalSatFats     += actuals[8]

            // Update the row view texts in place
            nameText.text  = "${food.name}  ${newGrams.toInt()} g"
            macroText.text = "${actuals[0].toInt()} kcal · ${actuals[1].toInt()}g prot · " +
                             "${actuals[2].toInt()}g carbs · ${actuals[3].toInt()}g fats"

            // Persist: remove old entry, write new one
            deleteFoodFromFirestore(meal, food, oldGrams, ingredients)
            saveFoodToFirestore(meal, food, newGrams, ingredients)

            updateMealUI(meal)
            updateDailyTotalsUI()
            dialog.dismiss()
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    // ── Supplements implementation ────────────────────────────────────────────

    private fun loadSupplements() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid)
            .collection("journal").document(dateKey())
            .get()
            .addOnSuccessListener { doc ->
                if (!isAdded || view == null) return@addOnSuccessListener
                @Suppress("UNCHECKED_CAST")
                val list = doc.get("supplements") as? List<Map<String, Any>> ?: emptyList()
                todaySupplements = list.mapNotNull { map ->
                    val name = map["name"] as? String ?: return@mapNotNull null
                    val unit = map["unit"] as? String ?: ""
                    val qty  = (map["quantity"] as? Double) ?: (map["quantity"] as? Long)?.toDouble()
                    SupplementEntry(name, unit, qty)
                }
                updateSupplementsSummary()
            }
    }

    private fun updateSupplementsSummary() {
        if (!isAdded || view == null) return
        val count = todaySupplements.size
        textSupplementsSummary.text = if (count == 0) "" else "$count taken"
    }

    private fun showSupplementsDialog() {
        if (isAdded) buildSupplementsDialog()
    }

    private fun buildSupplementsDialog() {
        val ctx = context ?: return

        fun dpF(n: Int) = (n * resources.displayMetrics.density).toInt()
        fun fmtQty(v: Double) = if (v == v.toLong().toDouble()) v.toLong().toString() else "%.1f".format(v)

        // Today's checked supplements first, then previously-used prefs, then alphabetical
        val todayNames = todaySupplements.map { it.name }
        val prefsNames = usedSupplementEntries.map { it.name }.filter { it !in todayNames.toSet() }
        val mruNamesList = (todayNames + prefsNames).distinct()
        val mruNames = mruNamesList.toSet()

        val ordered = mruNamesList.mapNotNull { name -> ALL_SUPPLEMENTS.find { it.name == name } } +
                      ALL_SUPPLEMENTS.filter { it.name !in mruNames }
        val mruCount = mruNamesList.count { name -> ALL_SUPPLEMENTS.any { it.name == name } }

        // Build scrollable list
        val listLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#222222"))
        }

        data class SupRow(val check: CheckBox, val edit: EditText)
        val rows = mutableListOf<SupRow>()
        val editTexts = mutableListOf<EditText>()

        ordered.forEachIndexed { idx, def ->
            if (idx == mruCount && mruCount > 0 && mruCount < ordered.size) {
                val divider = View(ctx)
                divider.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dpF(1)
                ).also { it.setMargins(dpF(8), dpF(6), dpF(8), dpF(6)) }
                divider.setBackgroundColor(Color.parseColor("#444444"))
                listLayout.addView(divider)
            }

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(dpF(16), dpF(8), dpF(16), dpF(8))
            }

            val checkBox = CheckBox(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                text = def.name
                setTextColor(Color.WHITE)
                buttonTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#FF5722"))
                setBackgroundColor(Color.TRANSPARENT)
            }

            val editQty = EditText(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(dpF(70), dpF(36))
                hint = "qty"
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                            android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                setTextColor(Color.WHITE)
                setHintTextColor(Color.parseColor("#888888"))
                textSize = 13f
                setPadding(dpF(6), dpF(4), dpF(6), dpF(4))
                setBackgroundResource(R.drawable.rounded_edit_text)
            }

            val unitText = TextView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).also { it.setMargins(dpF(6), 0, 0, 0) }
                text = def.unit
                setTextColor(Color.parseColor("#AAAAAA"))
                textSize = 12f
            }

            // Pre-fill: today's logged data takes priority, then remembered quantity from prefs
            val existing = todaySupplements.find { it.name == def.name }
            if (existing != null) {
                checkBox.isChecked = true
                editQty.setText(existing.quantity?.let { fmtQty(it) } ?: "")
            } else {
                usedSupplementEntries.find { it.name == def.name }?.quantity?.let { editQty.setText(fmtQty(it)) }
            }

            checkBox.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) editQty.requestFocus()
            }

            row.addView(checkBox)
            row.addView(editQty)
            row.addView(unitText)
            listLayout.addView(row)

            rows.add(SupRow(checkBox, editQty))
            editTexts.add(editQty)
        }

        // Fixed header: title on left, Save button on right
        val saveBtn = com.google.android.material.button.MaterialButton(ctx).apply {
            text = "Save"
            setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#FF5722"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val titleBar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dpF(16), dpF(10), dpF(12), dpF(10))
        }
        val titleText = TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            text = "Supplements"
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
        }
        val closeBtn = TextView(ctx).apply {
            text = "✕"
            setTextColor(Color.parseColor("#AAAAAA"))
            textSize = 18f
            setPadding(dpF(8), dpF(8), dpF(4), dpF(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).also { it.marginStart = dpF(12) }
        }
        titleBar.addView(titleText)
        titleBar.addView(saveBtn)
        titleBar.addView(closeBtn)

        val dividerTop = View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dpF(1))
            setBackgroundColor(Color.parseColor("#333333"))
        }

        val scrollView = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
            addView(listLayout)
        }

        val rootLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#222222"))
            addView(titleBar)
            addView(dividerTop)
            addView(scrollView)
        }

        val dialog = AlertDialog.Builder(ctx, R.style.AppTheme_Dialog)
            .setView(rootLayout)
            .create()

        closeBtn.setOnClickListener { dialog.dismiss() }

        saveBtn.setOnClickListener {
            val entries = ordered.mapIndexedNotNull { idx, def ->
                val row = rows[idx]
                if (!row.check.isChecked) return@mapIndexedNotNull null
                val qty = row.edit.text.toString().toDoubleOrNull()
                SupplementEntry(def.name, def.unit, qty)
            }
            saveSupplements(entries)
            dialog.dismiss()
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            (resources.displayMetrics.heightPixels * 0.80).toInt()
        )
    }

    private fun saveSupplements(entries: List<SupplementEntry>) {
        val uid = auth.currentUser?.uid ?: return

        // Write journal entry for this date
        val journalData = entries.map { e ->
            val map = hashMapOf<String, Any>("name" to e.name, "unit" to e.unit)
            e.quantity?.let { map["quantity"] = it }
            map
        }
        db.collection("users").document(uid)
            .collection("journal").document(dateKey())
            .set(hashMapOf<String, Any>("supplements" to journalData), SetOptions.merge())

        // Checked supplements first (with new quantities), then previous unchecked ones
        val checkedNames = entries.map { it.name }.toSet()
        val previousUnchecked = usedSupplementEntries.filter { it.name !in checkedNames }
        val newOrdered = entries + previousUnchecked
        usedSupplementEntries = newOrdered

        val prefsData = newOrdered.map { e ->
            val map = hashMapOf<String, Any>("name" to e.name, "unit" to e.unit)
            e.quantity?.let { map["quantity"] = it }
            map
        }
        db.collection("users").document(uid)
            .set(hashMapOf<String, Any>("supplementOrderedSupplements" to prefsData), SetOptions.merge())

        todaySupplements = entries
        updateSupplementsSummary()
    }

    private fun scanBarcode(meal: String) {
        scanMeal = meal
        if (ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.CAMERA), CAMERA_PERMISSION_REQUEST)
            return
        }
        launchScanner()
    }

    private fun launchScanner() {
        val integrator = IntentIntegrator(requireActivity())
        integrator.setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES)
        integrator.setPrompt("Scan a food barcode")
        integrator.setBeepEnabled(false)
        integrator.setCaptureActivity(PortraitCaptureActivity::class.java)
        // startActivityForResult from the Fragment so the result comes back here
        @Suppress("DEPRECATION")
        startActivityForResult(integrator.createScanIntent(), IntentIntegrator.REQUEST_CODE)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (requestCode == CAMERA_PERMISSION_REQUEST &&
                grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            launchScanner()
        }
    }

    private fun lookupBarcode(meal: String, barcode: String) {
        db.collection("foods").whereEqualTo("barcode", barcode).get()
            .addOnSuccessListener { snap ->
                if (!snap.isEmpty) {
                    showScannedFoodPopup(meal, foodFromDoc(snap.documents[0]))
                } else {
                    db.collection("custom_aliments").whereEqualTo("barcode", barcode).get()
                        .addOnSuccessListener { snap2 ->
                            if (!snap2.isEmpty) {
                                showScannedFoodPopup(meal, foodFromDoc(snap2.documents[0]))
                            } else {
                                showBarcodeNotFoundDialog(meal, barcode)
                            }
                        }
                        .addOnFailureListener { showBarcodeNotFoundDialog(meal, barcode) }
                }
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Lookup failed", Toast.LENGTH_SHORT).show()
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

    private fun showScannedFoodPopup(meal: String, food: Food) {
        val ctx = context ?: return
        val dialogView = LayoutInflater.from(ctx).inflate(R.layout.dialog_food_popup, null)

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
        val btnAdd          = dialogView.findViewById<Button>(R.id.btn_add_to_journal)
        val spinnerServing  = dialogView.findViewById<android.widget.Spinner>(R.id.spinner_serving)

        lateinit var getActualGrams: () -> Double

        fun updateNutrition() {
            val factor = getActualGrams() / 100.0
            textKcal.text        = "${"%.0f".format(food.kcal        * factor)} kcal"
            textProtein.text     = "${"%.1f".format(food.protein     * factor)} g protein"
            textCarbs.text       = "${"%.1f".format(food.carbs       * factor)} g carbs"
            textFats.text        = "${"%.1f".format(food.fats        * factor)} g fats"
            textCholesterol.text = "Cholesterol: ${"%.1f".format(food.cholesterol * factor)} mg"
            textSatFats.text     = "Saturated Fats: ${"%.1f".format(food.satFats  * factor)} g"
            textSugar.text       = "Sugar: ${"%.1f".format(food.sugar    * factor)} g"
            textFiber.text       = "Fiber: ${"%.1f".format(food.fiber    * factor)} g"
            textSodium.text      = "Sodium: ${"%.1f".format(food.sodium  * factor)} mg"
        }

        getActualGrams = com.example.moveandtrack.model.setupServingSizes(
            ctx, food, spinnerServing, editGrams) { updateNutrition() }

        updateNutrition()
        editGrams.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { updateNutrition() }
        })

        btnSeeMore.setOnClickListener {
            detailsSection.visibility =
                if (detailsSection.visibility == LinearLayout.GONE) LinearLayout.VISIBLE else LinearLayout.GONE
        }

        val dialog = AlertDialog.Builder(ctx, R.style.AppTheme_Dialog)
            .setView(dialogView)
            .setNegativeButton("Cancel", null)
            .create()

        btnAdd.setOnClickListener {
            val grams = getActualGrams()
            if (grams > 0) {
                addFoodToMeal(meal, food, grams)
                dialog.dismiss()
            }
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun showBarcodeNotFoundDialog(meal: String, barcode: String) {
        if (!isAdded) return
        AlertDialog.Builder(requireContext(), R.style.AppTheme_Dialog)
            .setTitle("Aliment not found")
            .setMessage("No aliment was found for this barcode. Create one?")
            .setPositiveButton("Create Aliment") { _, _ ->
                val i = Intent(requireContext(), CreateAlimentActivity::class.java)
                i.putExtra("barcode", barcode)
                startActivity(i)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val barcodeResult = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (barcodeResult != null) {
            barcodeResult.contents?.let { lookupBarcode(scanMeal, it) }
            return
        }

        super.onActivityResult(requestCode, resultCode, data)

        if (!isAdded || view == null) return

        if (requestCode == ADD_FOOD_REQUEST && resultCode == AppCompatActivity.RESULT_OK) {
            data?.let {
                val meal = it.getStringExtra("meal") ?: return
                val name = it.getStringExtra("food_name") ?: return
                val kcal = it.getDoubleExtra("kcal", 0.0)
                val protein = it.getDoubleExtra("protein", 0.0)
                val carbs = it.getDoubleExtra("carbs", 0.0)
                val fats = it.getDoubleExtra("fats", 0.0)
                val fiber = it.getDoubleExtra("fiber", 0.0)
                val sugar = it.getDoubleExtra("sugar", 0.0)
                val cholesterol = it.getDoubleExtra("cholesterol", 0.0)
                val sodium = it.getDoubleExtra("sodium", 0.0)
                val satFats = it.getDoubleExtra("satFats", 0.0)
                val grams = it.getDoubleExtra("grams", 100.0)

                val food = Food(
                    name,
                    kcal,
                    protein,
                    carbs,
                    fats,
                    cholesterol = it.getDoubleExtra("cholesterol", 0.0),
                    satFats = it.getDoubleExtra("satFats", 0.0),
                    sugar = it.getDoubleExtra("sugar", 0.0),
                    fiber = it.getDoubleExtra("fiber", 0.0),
                    sodium = it.getDoubleExtra("sodium", 0.0)
                )
                val ingNames = it.getStringArrayListExtra("ingredient_names") ?: arrayListOf()
                val ingGrams = it.getDoubleArrayExtra("ingredient_grams") ?: doubleArrayOf()
                val ingredients = ingNames.zip(ingGrams.toList())
                addFoodToMeal(meal, food, grams, ingredients = ingredients)
            }
        }
    }
}