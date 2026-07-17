package com.example.moveandtrack.ui.fragments

import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Calendar
import com.example.moveandtrack.R
import com.example.moveandtrack.ui.adapters.TargetHistoryAdapter
import com.example.moveandtrack.ui.adapters.TargetHistoryEntry
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlin.math.roundToInt

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private val db = FirebaseFirestore.getInstance()
    private val uid = FirebaseAuth.getInstance().currentUser?.uid
    private var cachedPersonalData: Map<*, *>? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Greeting — load name from personal data, fall back to auth name
        val greetingTv = view.findViewById<TextView>(R.id.text_greeting)
        val user = FirebaseAuth.getInstance().currentUser
        val fallbackName = user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")
            ?: "there"
        greetingTv.text = "Hi, $fallbackName!"
        uid?.let { uid ->
            db.collection("users").document(uid)
                .get()
                .addOnSuccessListener { doc ->
                    @Suppress("UNCHECKED_CAST")
                    val pd = doc.get("personalData") as? Map<String, Any>
                    cachedPersonalData = pd
                    val personalName = (pd?.get("name") as? String)?.takeIf { it.isNotBlank() }
                    if (personalName != null && isAdded) {
                        greetingTv.text = "Hi, $personalName!"
                    }
                }
        }

        // Option clicks
        val optionChangeGoal = view.findViewById<LinearLayout>(R.id.option_change_goal)
        val optionPersonalData = view.findViewById<LinearLayout>(R.id.option_personal_data)
        val optionLogout = view.findViewById<LinearLayout>(R.id.option_logout)

        optionChangeGoal.setOnClickListener {
            openChangeGoalDialog()
        }

        optionPersonalData.setOnClickListener {
            openPersonalDataDialog()
        }

        optionLogout.setOnClickListener {
            AlertDialog.Builder(requireContext(), R.style.AppTheme_Dialog)
                .setTitle("Log Out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Yes") { _, _ ->
                    FirebaseAuth.getInstance().signOut()
                    val intent = Intent(requireContext(), com.example.moveandtrack.ui.AuthActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                }
                .setNegativeButton("No", null)
                .show()
        }

        loadTargetHistory(view)
    }

    private fun loadTargetHistory(view: View) {
        val recycler = view.findViewById<RecyclerView>(R.id.recycler_target_history)
        val noTargetsText = view.findViewById<TextView>(R.id.text_no_targets)
        if (uid == null) {
            noTargetsText.visibility = View.VISIBLE
            return
        }
        recycler.layoutManager = LinearLayoutManager(requireContext())
        db.collection("users").document(uid)
            .collection("targetHistory")
            .orderBy("date", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                if (!isAdded) return@addOnSuccessListener
                val entries = snapshot.documents.mapNotNull { doc ->
                    val date = doc.getTimestamp("date") ?: return@mapNotNull null
                    val weight = (doc.getDouble("weight") ?: doc.getLong("weight")?.toDouble()) ?: return@mapNotNull null
                    val goalType = doc.getString("goalType") ?: return@mapNotNull null
                    val activityLevel = doc.getString("activityLevel") ?: return@mapNotNull null
                    val weightLifting = doc.getBoolean("weightLifting") ?: false
                    TargetHistoryEntry(date, weight, goalType, activityLevel, weightLifting)
                }
                if (entries.isEmpty()) {
                    noTargetsText.visibility = View.VISIBLE
                    recycler.visibility = View.GONE
                } else {
                    noTargetsText.visibility = View.GONE
                    recycler.visibility = View.VISIBLE
                    recycler.adapter = TargetHistoryAdapter(entries)
                }
            }
    }

    private fun openChangeGoalDialog() {
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_change_goal, null)

        val spinnerGoal = dialogView.findViewById<MaterialAutoCompleteTextView>(R.id.spinner_goal)
        val spinnerActivity = dialogView.findViewById<MaterialAutoCompleteTextView>(R.id.spinner_activity)
        val checkWeightLifting = dialogView.findViewById<CheckBox>(R.id.checkbox_weightlifting)
        val editWeight = dialogView.findViewById<EditText>(R.id.edit_weight)

        // Populate dropdowns
        val goalItems = arrayOf("Lose weight", "Maintain weight", "Gain weight")
        val activityItems = arrayOf("Sedentary", "Light", "Moderate", "Active")
        spinnerGoal.setSimpleItems(goalItems)
        spinnerGoal.setText(goalItems[0], false)
        spinnerActivity.setSimpleItems(activityItems)
        spinnerActivity.setText(activityItems[0], false)

        // Programmatic hint color fix
        val greyHint = ColorStateList.valueOf(Color.parseColor("#AAAAAA"))
        (editWeight.parent?.parent as? TextInputLayout)?.let {
            it.defaultHintTextColor = greyHint
            it.hintTextColor = greyHint
        }

        val dialog = AlertDialog.Builder(requireContext(), R.style.AppTheme_Dialog)
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val weight = editWeight.text.toString().toDoubleOrNull() ?: return@setPositiveButton
                if (uid == null) return@setPositiveButton

                val goal = spinnerGoal.text.toString().ifEmpty { goalItems[0] }
                val activityLevel = spinnerActivity.text.toString().ifEmpty { activityItems[0] }
                val weightLifting = checkWeightLifting.isChecked

                // Fetch sex, age & height from personal data
                db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                    val pd = doc.get("personalData") as? Map<*, *>

                    fun readInt(key: String): Int? =
                        (pd?.get(key) as? Long)?.toInt()
                            ?: (pd?.get(key) as? Int)

                    val sex = (pd?.get("sex") as? String)?.takeIf { it == "male" || it == "female" }
                        ?: "male"
                    val height = readInt("height")
                    val age = readInt("age")
                        ?: (pd?.get("dob") as? String)?.let { ageFromDob(it) }

                    if (age == null || height == null) {
                        Toast.makeText(requireContext(),
                            "Please set your age and height in Personal Data first",
                            Toast.LENGTH_LONG).show()
                        return@addOnSuccessListener
                    }

                    val result = calculateTargets(sex, age, height, weight, activityLevel, goal)
                    saveProfile(sex, age, height, weight, activityLevel, weightLifting, goal, result)

                    AlertDialog.Builder(requireContext(), R.style.AppTheme_Dialog)
                        .setTitle("Your Daily Target")
                        .setMessage("""
                            Calories: ${result["targetCalories"]} kcal
                            Protein: ${result["targetProtein"]} g
                            Carbs: ${result["targetCarbs"]} g
                            Fats: ${result["targetFats"]} g
                        """.trimIndent())
                        .setPositiveButton("OK", null)
                        .show()
                }
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun openPersonalDataDialog() {
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_personal_data, null)

        val editName   = dialogView.findViewById<EditText>(R.id.edit_name)
        val editHeight = dialogView.findViewById<EditText>(R.id.edit_height)
        val editWeight = dialogView.findViewById<EditText>(R.id.edit_weight)
        val editWaist  = dialogView.findViewById<EditText>(R.id.edit_waist)
        val editHips   = dialogView.findViewById<EditText>(R.id.edit_hips)
        val editBust   = dialogView.findViewById<EditText>(R.id.edit_bust)

        // Programmatic hint color fix
        val greyHint = ColorStateList.valueOf(Color.parseColor("#AAAAAA"))
        listOf(editName, editHeight, editWeight, editWaist, editHips, editBust)
            .forEach { field ->
                (field.parent?.parent as? TextInputLayout)?.let {
                    it.defaultHintTextColor = greyHint
                    it.hintTextColor = greyHint
                }
            }

        // Sex
        val radioGroupSex = dialogView.findViewById<RadioGroup>(R.id.radioGroup_sex)

        // DOB — three NumberPickers
        val pickerDay   = dialogView.findViewById<android.widget.NumberPicker>(R.id.picker_day)
        val pickerMonth = dialogView.findViewById<android.widget.NumberPicker>(R.id.picker_month)
        val pickerYear  = dialogView.findViewById<android.widget.NumberPicker>(R.id.picker_year)

        pickerDay.minValue = 1
        pickerDay.maxValue = 31

        val monthNames = arrayOf("Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec")
        pickerMonth.minValue = 1
        pickerMonth.maxValue = 12
        pickerMonth.displayedValues = monthNames

        pickerYear.minValue = 1900
        pickerYear.maxValue = 2012

        pickerDay.value   = 1
        pickerMonth.value = 1
        pickerYear.value  = 1990

        fun android.widget.NumberPicker.applyDarkTheme() {
            for (i in 0 until childCount) {
                (getChildAt(i) as? android.widget.EditText)
                    ?.setTextColor(android.graphics.Color.WHITE)
            }
            try {
                val paintField = android.widget.NumberPicker::class.java
                    .getDeclaredField("mSelectorWheelPaint")
                paintField.isAccessible = true
                (paintField.get(this) as? android.graphics.Paint)?.color =
                    android.graphics.Color.WHITE
            } catch (_: Exception) {}
            invalidate()
        }

        // Pre-fill from in-memory cache (populated on fragment start)
        cachedPersonalData?.let { pd ->
            editName.setText(pd["name"] as? String ?: "")
            editName.setSelection(editName.text?.length ?: 0)
            if (pd["sex"] == "female") radioGroupSex.check(R.id.radio_female)
            else radioGroupSex.check(R.id.radio_male)
            val storedDob = pd["dob"] as? String ?: ""
            val dobParts = storedDob.split("/")
            if (dobParts.size == 3) {
                pickerDay.value   = dobParts[0].toIntOrNull()?.coerceIn(1, 31)      ?: 1
                pickerMonth.value = dobParts[1].toIntOrNull()?.coerceIn(1, 12)      ?: 1
                pickerYear.value  = dobParts[2].toIntOrNull()?.coerceIn(1900, 2012) ?: 1990
            }
            editHeight.setText(
                ((pd["height"] as? Long)?.toString() ?: (pd["height"] as? Int)?.toString() ?: "")
            )
            editHeight.setSelection(editHeight.text?.length ?: 0)
            fun readDouble(key: String) = (pd[key] as? Double) ?: (pd[key] as? Long)?.toDouble()
            editWeight.setText(readDouble("weight")?.toString() ?: "")
            editWeight.setSelection(editWeight.text?.length ?: 0)
            editWaist.setText(readDouble("waist")?.toString() ?: "")
            editWaist.setSelection(editWaist.text?.length ?: 0)
            editHips.setText(readDouble("hips")?.toString() ?: "")
            editHips.setSelection(editHips.text?.length ?: 0)
            editBust.setText(readDouble("bust")?.toString() ?: "")
            editBust.setSelection(editBust.text?.length ?: 0)
        }

        val dialog = AlertDialog.Builder(requireContext(), R.style.AppTheme_Dialog)
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                if (uid == null) return@setPositiveButton
                val dob = "%02d/%02d/%04d".format(pickerDay.value, pickerMonth.value, pickerYear.value)
                val sex = if (radioGroupSex.checkedRadioButtonId == R.id.radio_female) "female" else "male"
                // Build map without null values — Firestore can silently reject writes with nulls
                val personalData = hashMapOf<String, Any>(
                    "name" to editName.text.toString().trim(),
                    "sex"  to sex,
                    "dob"  to dob
                )
                ageFromDob(dob)?.let               { personalData["age"]    = it }
                editHeight.text.toString().toIntOrNull()?.let    { personalData["height"] = it }
                editWeight.text.toString().toDoubleOrNull()?.let { personalData["weight"] = it }
                editWaist.text.toString().toDoubleOrNull()?.let  { personalData["waist"]  = it }
                editHips.text.toString().toDoubleOrNull()?.let   { personalData["hips"]   = it }
                editBust.text.toString().toDoubleOrNull()?.let   { personalData["bust"]   = it }
                cachedPersonalData = personalData

                db.collection("users").document(uid)
                    .set(mapOf("personalData" to personalData), com.google.firebase.firestore.SetOptions.merge())
                    .addOnSuccessListener {
                        Toast.makeText(requireContext(), "Personal data saved!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(requireContext(), "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                editWeight.text.toString().toDoubleOrNull()?.let { w ->
                    db.collection("users").document(uid)
                        .collection("weightHistory")
                        .add(mapOf(
                            "date"   to Timestamp.now(),
                            "weight" to w,
                            "source" to "personalData"
                        ))
                }
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()
        pickerDay.applyDarkTheme()
        pickerMonth.applyDarkTheme()
        pickerYear.applyDarkTheme()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.9).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun calculateTargets(
        sex: String,
        age: Int,
        height: Int,
        weight: Double,
        activityLevel: String,
        goal: String
    ): Map<String, Int> {
        val bmr = if (sex == "male") {
            10 * weight + 6.25 * height - 5 * age + 5
        } else {
            10 * weight + 6.25 * height - 5 * age - 161
        }

        val activityMultiplier = when (activityLevel) {
            "Sedentary" -> 1.2
            "Light" -> 1.375
            "Moderate" -> 1.55
            "Active" -> 1.725
            else -> 1.2
        }

        var calories = bmr * activityMultiplier
        calories = when (goal) {
            "Lose weight" -> calories - 500
            "Gain weight" -> calories + 300
            else -> calories
        }

        val protein = weight * 2
        val fats = (calories * 0.25) / 9
        val carbs = (calories - (protein * 4 + fats * 9)) / 4

        return mapOf(
            "targetCalories" to calories.roundToInt(),
            "targetProtein" to protein.roundToInt(),
            "targetCarbs" to carbs.roundToInt(),
            "targetFats" to fats.roundToInt()
        )
    }

    private fun ageFromDob(dob: String): Int? {
        val parts = dob.split("/")
        if (parts.size != 3) return null
        val day   = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val year  = parts[2].toIntOrNull() ?: return null
        val today = Calendar.getInstance()
        val birth = Calendar.getInstance().apply { set(year, month - 1, day) }
        var age = today.get(Calendar.YEAR) - birth.get(Calendar.YEAR)
        if (today.get(Calendar.DAY_OF_YEAR) < birth.get(Calendar.DAY_OF_YEAR)) age--
        return if (age >= 0) age else null
    }

    private fun saveProfile(
        sex: String,
        age: Int,
        height: Int,
        weight: Double,
        activityLevel: String,
        weightLifting: Boolean,
        goal: String,
        targets: Map<String, Int>
    ) {
        if (uid == null) return
        val profileData = hashMapOf(
            "sex" to sex,
            "age" to age,
            "height" to height,
            "weight" to weight,
            "activityLevel" to activityLevel,
            "weightLifting" to weightLifting,
            "goalType" to goal,
            "targetCalories" to targets["targetCalories"],
            "targetProtein" to targets["targetProtein"],
            "targetCarbs" to targets["targetCarbs"],
            "targetFats" to targets["targetFats"]
        )

        db.collection("users")
            .document(uid)
            .set(mapOf("profile" to profileData))

        db.collection("users").document(uid)
            .collection("targetHistory")
            .add(mapOf(
                "date" to Timestamp.now(),
                "weight" to weight,
                "goalType" to goal,
                "activityLevel" to activityLevel,
                "weightLifting" to weightLifting
            ))
        db.collection("users").document(uid)
            .collection("weightHistory")
            .add(mapOf(
                "date"   to Timestamp.now(),
                "weight" to weight,
                "source" to "goalChange"
            ))
    }
}