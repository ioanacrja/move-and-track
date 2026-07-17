package com.example.moveandtrack.model

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore

object FoodSeeder {

    private const val PREF_FILE  = "moveandtrack_prefs"
    private const val KEY_SEEDED = "foods_seeded_v1"

    // All values are per 100 g
    private data class FoodEntry(
        val name: String,
        val kcal: Double,
        val protein: Double,
        val carbs: Double,
        val fats: Double,
        val cholesterol: Double,
        val satFats: Double,
        val sugar: Double,
        val fiber: Double,
        val sodium: Double
    )

    private val foods = listOf(

        // ── PROTEINS ────────────────────────────────────────────────────────────
        FoodEntry("Chicken Breast",         165.0, 31.0,  0.0,  3.6,  85.0,  1.0,  0.0, 0.0,  74.0),
        FoodEntry("Ground Beef (Lean)",     215.0, 26.0,  0.0, 12.0,  88.0,  4.7,  0.0, 0.0,  77.0),
        FoodEntry("Salmon",                 208.0, 20.0,  0.0, 13.0,  63.0,  2.5,  0.0, 0.0,  59.0),
        FoodEntry("Tuna (Canned in Water)", 116.0, 26.0,  0.0,  1.0,  42.0,  0.3,  0.0, 0.0, 333.0),
        FoodEntry("Turkey Breast",          135.0, 30.0,  0.0,  1.0,  69.0,  0.3,  0.0, 0.0,  65.0),
        FoodEntry("Whole Egg",              155.0, 13.0,  1.1, 11.0, 373.0,  3.3,  1.1, 0.0, 124.0),
        FoodEntry("Egg White",               52.0, 11.0,  0.7,  0.2,   0.0,  0.0,  0.7, 0.0, 166.0),
        FoodEntry("Shrimp",                  99.0, 24.0,  0.2,  0.3, 189.0,  0.1,  0.0, 0.0, 224.0),
        FoodEntry("Cod",                    105.0, 23.0,  0.0,  0.9,  55.0,  0.1,  0.0, 0.0,  78.0),
        FoodEntry("Pork Loin",              242.0, 27.0,  0.0, 14.0,  80.0,  5.0,  0.0, 0.0,  63.0),
        FoodEntry("Tilapia",                128.0, 26.0,  0.0,  2.7,  57.0,  0.9,  0.0, 0.0,  52.0),

        // ── DAIRY ───────────────────────────────────────────────────────────────
        FoodEntry("Whole Milk",              61.0,  3.2,  4.8,  3.3,  10.0,  1.9,  5.1, 0.0,  43.0),
        FoodEntry("Greek Yogurt (Plain)",    97.0,  9.0,  3.6,  5.0,  14.0,  3.3,  3.2, 0.0,  35.0),
        FoodEntry("Cottage Cheese",          84.0, 11.0,  3.4,  2.3,  10.0,  1.4,  2.7, 0.0, 321.0),
        FoodEntry("Cheddar Cheese",         403.0, 25.0,  1.3, 33.0, 105.0, 21.0,  0.5, 0.0, 621.0),
        FoodEntry("Mozzarella",             280.0, 22.0,  2.2, 17.0,  54.0, 11.0,  1.0, 0.0, 486.0),
        FoodEntry("Butter",                 717.0,  0.9,  0.1, 81.0, 215.0, 51.0,  0.1, 0.0,  11.0),
        FoodEntry("Cream Cheese",           342.0,  6.0,  4.1, 34.0, 110.0, 19.0,  3.2, 0.0, 321.0),

        // ── GRAINS & CARBS ───────────────────────────────────────────────────────
        FoodEntry("White Rice (Cooked)",    130.0,  2.7, 28.0,  0.3,   0.0,  0.1,  0.0, 0.4,   1.0),
        FoodEntry("Brown Rice (Cooked)",    111.0,  2.6, 23.0,  0.9,   0.0,  0.2,  0.4, 1.8,   5.0),
        FoodEntry("Oats (Dry)",             379.0, 13.0, 68.0,  6.5,   0.0,  1.2,  1.1,10.0,   2.0),
        FoodEntry("Pasta (Cooked)",         131.0,  5.0, 25.0,  1.1,   0.0,  0.2,  0.6, 1.8,   1.0),
        FoodEntry("White Bread",            265.0,  9.0, 49.0,  3.2,   0.0,  0.7,  5.0, 2.7, 491.0),
        FoodEntry("Whole Wheat Bread",      247.0, 13.0, 41.0,  4.2,   0.0,  0.9,  6.0, 7.0, 472.0),
        FoodEntry("Quinoa (Cooked)",        120.0,  4.4, 22.0,  1.9,   0.0,  0.2,  0.9, 2.8,   7.0),
        FoodEntry("Potato (Boiled)",         87.0,  1.9, 20.0,  0.1,   0.0,  0.0,  0.9, 1.8,   6.0),
        FoodEntry("Sweet Potato (Boiled)",   76.0,  1.4, 17.0,  0.1,   0.0,  0.0,  7.4, 2.5,  27.0),
        FoodEntry("Cornflakes",             357.0,  7.0, 84.0,  0.4,   0.0,  0.1,  9.0, 1.2, 567.0),
        FoodEntry("Flour Tortilla",         306.0,  8.0, 51.0,  7.0,   0.0,  1.7,  2.0, 3.0, 542.0),

        // ── VEGETABLES ──────────────────────────────────────────────────────────
        FoodEntry("Broccoli",                34.0,  2.8,  7.0,  0.4,   0.0,  0.0,  1.7, 2.6,  33.0),
        FoodEntry("Spinach",                 23.0,  2.9,  3.6,  0.4,   0.0,  0.1,  0.4, 2.2,  79.0),
        FoodEntry("Tomato",                  18.0,  0.9,  3.9,  0.2,   0.0,  0.0,  2.6, 1.2,   5.0),
        FoodEntry("Carrot",                  41.0,  0.9, 10.0,  0.2,   0.0,  0.0,  4.7, 2.8,  69.0),
        FoodEntry("Cucumber",                16.0,  0.7,  3.6,  0.1,   0.0,  0.0,  1.7, 0.5,   2.0),
        FoodEntry("Bell Pepper",             31.0,  1.0,  6.0,  0.3,   0.0,  0.0,  4.2, 2.1,   4.0),
        FoodEntry("Onion",                   40.0,  1.1,  9.3,  0.1,   0.0,  0.0,  4.2, 1.7,   4.0),
        FoodEntry("Mushroom (White)",         22.0,  3.1,  3.3,  0.3,   0.0,  0.1,  2.0, 1.0,   5.0),
        FoodEntry("Asparagus",               20.0,  2.2,  3.9,  0.1,   0.0,  0.0,  1.9, 2.1,   2.0),
        FoodEntry("Cauliflower",             25.0,  2.0,  5.0,  0.3,   0.0,  0.1,  1.9, 2.0,  30.0),
        FoodEntry("Lettuce",                 15.0,  1.4,  2.9,  0.2,   0.0,  0.0,  1.3, 1.3,  28.0),
        FoodEntry("Zucchini",                17.0,  1.2,  3.1,  0.3,   0.0,  0.1,  2.5, 1.0,   8.0),
        FoodEntry("Green Beans",             31.0,  1.8,  7.0,  0.1,   0.0,  0.0,  3.3, 2.7,   6.0),
        FoodEntry("Corn (Sweet)",            86.0,  3.2, 19.0,  1.2,   0.0,  0.2,  3.2, 2.7,  15.0),
        FoodEntry("Green Peas",              81.0,  5.4, 14.0,  0.4,   0.0,  0.1,  5.7, 5.1,   5.0),
        FoodEntry("Celery",                  16.0,  0.7,  3.0,  0.2,   0.0,  0.0,  1.8, 1.6,  80.0),
        FoodEntry("Kale",                    49.0,  4.3,  9.0,  0.9,   0.0,  0.1,  2.3, 3.6,  38.0),
        FoodEntry("Garlic",                 149.0,  6.4, 33.0,  0.5,   0.0,  0.1,  1.0, 2.1,  17.0),
        FoodEntry("Eggplant",                25.0,  1.0,  6.0,  0.2,   0.0,  0.0,  3.5, 3.0,   2.0),
        FoodEntry("Beetroot (Cooked)",        44.0,  1.7, 10.0,  0.2,   0.0,  0.0,  7.6, 2.0,  77.0),

        // ── FRUITS ──────────────────────────────────────────────────────────────
        FoodEntry("Apple",                   52.0,  0.3, 14.0,  0.2,   0.0,  0.0, 10.0, 2.4,   1.0),
        FoodEntry("Banana",                  89.0,  1.1, 23.0,  0.3,   0.0,  0.1, 12.0, 2.6,   1.0),
        FoodEntry("Orange",                  47.0,  0.9, 12.0,  0.1,   0.0,  0.0,  9.4, 2.4,   0.0),
        FoodEntry("Strawberry",              32.0,  0.7,  7.7,  0.3,   0.0,  0.0,  4.9, 2.0,   1.0),
        FoodEntry("Blueberry",               57.0,  0.7, 14.0,  0.3,   0.0,  0.0, 10.0, 2.4,   1.0),
        FoodEntry("Grapes",                  69.0,  0.7, 18.0,  0.2,   0.0,  0.1, 15.0, 0.9,   2.0),
        FoodEntry("Watermelon",              30.0,  0.6,  7.6,  0.2,   0.0,  0.0,  6.2, 0.4,   1.0),
        FoodEntry("Pineapple",               50.0,  0.5, 13.0,  0.1,   0.0,  0.0,  9.9, 1.4,   1.0),
        FoodEntry("Mango",                   60.0,  0.8, 15.0,  0.4,   0.0,  0.1, 13.7, 1.6,   1.0),
        FoodEntry("Avocado",                160.0,  2.0,  9.0, 15.0,   0.0,  2.1,  0.7, 6.7,   7.0),
        FoodEntry("Peach",                   39.0,  0.9, 10.0,  0.3,   0.0,  0.0,  8.4, 1.5,   0.0),
        FoodEntry("Pear",                    57.0,  0.4, 15.0,  0.1,   0.0,  0.0,  9.7, 3.1,   1.0),
        FoodEntry("Cherry",                  63.0,  1.1, 16.0,  0.2,   0.0,  0.0, 12.8, 2.1,   0.0),
        FoodEntry("Kiwi",                    61.0,  1.1, 15.0,  0.5,   0.0,  0.0,  9.0, 3.0,   3.0),

        // ── LEGUMES ─────────────────────────────────────────────────────────────
        FoodEntry("Lentils (Cooked)",        116.0,  9.0, 20.0,  0.4,   0.0,  0.1,  1.8, 7.9,   2.0),
        FoodEntry("Chickpeas (Cooked)",      164.0,  8.9, 27.0,  2.6,   0.0,  0.3,  4.8, 7.6,   7.0),
        FoodEntry("Black Beans (Cooked)",    132.0,  8.9, 24.0,  0.5,   0.0,  0.1,  0.3, 8.7,   1.0),
        FoodEntry("Kidney Beans (Cooked)",   127.0,  8.7, 23.0,  0.5,   0.0,  0.1,  0.3, 7.4,   2.0),
        FoodEntry("White Beans (Cooked)",    139.0,  9.7, 25.0,  0.4,   0.0,  0.1,  0.3, 6.3,   5.0),
        FoodEntry("Soybeans (Cooked)",       173.0, 17.0, 10.0,  9.0,   0.0,  1.3,  3.0, 6.0,   1.0),
        FoodEntry("Tofu (Firm)",              76.0,  8.0,  1.9,  4.8,   0.0,  0.7,  0.5, 0.3,   7.0),
        FoodEntry("Edamame",                 121.0, 11.0, 10.0,  5.2,   0.0,  0.6,  2.2, 5.2,   6.0),

        // ── FATS & NUTS ──────────────────────────────────────────────────────────
        FoodEntry("Almonds",                 579.0, 21.0, 22.0, 50.0,   0.0,  3.8,  4.4,12.5,   1.0),
        FoodEntry("Walnuts",                 654.0, 15.0, 14.0, 65.0,   0.0,  6.1,  2.6, 6.7,   2.0),
        FoodEntry("Cashews",                 553.0, 18.0, 30.0, 44.0,   0.0,  7.8,  5.9, 3.3,  12.0),
        FoodEntry("Peanuts",                 567.0, 26.0, 16.0, 49.0,   0.0,  6.8,  4.7, 8.5,  18.0),
        FoodEntry("Peanut Butter",           588.0, 25.0, 20.0, 50.0,   0.0, 10.0,  9.2, 6.0, 426.0),
        FoodEntry("Olive Oil",               884.0,  0.0,  0.0,100.0,   0.0, 13.8,  0.0, 0.0,   2.0),
        FoodEntry("Sunflower Seeds",         584.0, 21.0, 20.0, 51.0,   0.0,  4.5,  2.6, 8.6,   9.0),
        FoodEntry("Chia Seeds",              486.0, 17.0, 42.0, 31.0,   0.0,  3.3,  0.0,34.4,  16.0),
        FoodEntry("Flaxseeds",               534.0, 18.0, 29.0, 42.0,   0.0,  3.7,  1.5,27.0,  30.0),
        FoodEntry("Coconut Oil",             862.0,  0.0,  0.0,100.0,   0.0, 82.0,  0.0, 0.0,   0.0),

        // ── OTHER ────────────────────────────────────────────────────────────────
        FoodEntry("Whey Protein Powder",     400.0, 80.0, 10.0,  6.0,  50.0,  3.0,  5.0, 0.0, 300.0),
        FoodEntry("Honey",                   304.0,  0.3, 82.0,  0.0,   0.0,  0.0, 82.1, 0.2,   4.0),
        FoodEntry("Dark Chocolate (70%+)",   598.0,  7.8, 46.0, 42.6,   3.0, 24.0, 24.0,10.9,  20.0),
        FoodEntry("Granola",                 471.0,  9.8, 64.0, 19.8,   0.0,  3.5, 24.0, 4.4, 109.0),
        FoodEntry("Hummus",                  166.0,  7.9, 14.0,  9.6,   0.0,  1.4,  0.6, 6.0, 299.0)
    )

    fun seedIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_SEEDED, false)) return

        val db  = FirebaseFirestore.getInstance()
        val col = db.collection("foods")
        val batch = db.batch()

        foods.forEach { food ->
            val docId = food.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            batch.set(col.document(docId), mapOf(
                "name"        to food.name,
                "kcal"        to food.kcal,
                "protein"     to food.protein,
                "carbs"       to food.carbs,
                "fats"        to food.fats,
                "cholesterol" to food.cholesterol,
                "satFats"     to food.satFats,
                "sugar"       to food.sugar,
                "fiber"       to food.fiber,
                "sodium"      to food.sodium
            ))
        }

        batch.commit().addOnSuccessListener {
            prefs.edit().putBoolean(KEY_SEEDED, true).apply()
        }
    }
}
