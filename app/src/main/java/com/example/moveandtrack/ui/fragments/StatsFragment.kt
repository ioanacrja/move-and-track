package com.example.moveandtrack.ui.fragments

import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.moveandtrack.R
import com.example.moveandtrack.ui.views.ExerciseChartMode
import com.example.moveandtrack.ui.views.ExerciseProgressChartView
import com.example.moveandtrack.ui.views.ExerciseProgressData
import com.example.moveandtrack.ui.views.ExerciseSetPoint
import com.example.moveandtrack.ui.views.SupplementCalendarView
import com.example.moveandtrack.ui.views.WeightLineChartView
import com.example.moveandtrack.ui.views.WeightPoint
import com.google.android.material.card.MaterialCardView
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.*

class StatsFragment : Fragment(R.layout.fragment_stats) {

    private val db = FirebaseFirestore.getInstance()
    private val uid get() = FirebaseAuth.getInstance().currentUser?.uid

    private lateinit var weeksContainer: LinearLayout
    private lateinit var textLoading: TextView

    private var targetCalories = 0
    private lateinit var weeks: List<List<Calendar>>

    private val caloriesByDate = mutableMapOf<String, Double>()
    private val foodGramsByDate = mutableMapOf<String, MutableMap<String, Double>>()
    private val workoutCalsByWeek = mutableMapOf<Int, MutableList<Int>>()
    private val workoutCountByWeek = mutableMapOf<Int, Int>()
    private val workoutDates = mutableSetOf<String>()

    private val supplementsByDate = mutableMapOf<String, MutableSet<String>>()
    private val weightPoints = mutableListOf<WeightPoint>()
    private var journalLoaded = false
    private var workoutsLoaded = false
    private var weightLoaded = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        weeksContainer = view.findViewById(R.id.weeks_container)
        textLoading = view.findViewById(R.id.text_loading)
        weeks = buildWeekRanges(8)
        loadWeeklyStats()
    }

    // ── Data loading ──────────────────────────────────────────────────────────

    private fun loadWeeklyStats() {
        val uid = uid ?: return
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (!isAdded) return@addOnSuccessListener
                val profile = doc.get("profile") as? Map<*, *>
                targetCalories = (profile?.get("targetCalories") as? Long)?.toInt() ?: 0
                if (targetCalories == 0) {
                    textLoading.text = "Set up your nutrition goal first."
                    return@addOnSuccessListener
                }
                fetchJournalData()
                fetchWorkoutData()
                fetchWeightData()
            }
            .addOnFailureListener {
                if (!isAdded) return@addOnFailureListener
                textLoading.text = "Failed to load data."
            }
    }

    private fun fetchJournalData() {
        val uid = uid ?: return
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val allDates = weeks.flatMap { week -> week.map { dateFormat.format(it.time) } }
        var pending = allDates.size

        allDates.forEach { dateKey ->
            db.collection("users").document(uid)
                .collection("journal")
                .document(dateKey)
                .get()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val doc = task.result
                        if (doc != null && doc.exists()) {
                            var dayKcal = 0.0
                            listOf("breakfast", "lunch", "dinner").forEach { meal ->
                                val foods = doc.get(meal) as? List<Map<String, Any>> ?: return@forEach
                                foods.forEach { foodMap ->
                                    val kcal = (foodMap["kcal"] as? Double)
                                        ?: (foodMap["kcal"] as? Long)?.toDouble() ?: 0.0
                                    val grams = (foodMap["grams"] as? Double)
                                        ?: (foodMap["grams"] as? Long)?.toDouble() ?: 100.0
                                    val name = (foodMap["name"] as? String) ?: ""
                                    dayKcal += kcal * (grams / 100.0)
                                    if (name.isNotBlank() && grams > 0) {
                                        val dayMap = foodGramsByDate.getOrPut(dateKey) { mutableMapOf() }
                                        dayMap[name] = (dayMap[name] ?: 0.0) + grams
                                    }
                                }
                            }
                            if (dayKcal > 0) caloriesByDate[dateKey] = dayKcal
                            val supplements = doc.get("supplements") as? List<Map<String, Any>> ?: emptyList()
                            supplements.forEach { suppMap ->
                                val name = (suppMap["name"] as? String) ?: return@forEach
                                if (name.isNotBlank()) {
                                    supplementsByDate.getOrPut(dateKey) { mutableSetOf() }.add(name)
                                }
                            }
                        }
                    }
                    pending--
                    if (pending == 0) {
                        journalLoaded = true
                        onAllDataLoaded()
                    }
                }
        }
    }

    private fun fetchWorkoutData() {
        val uid = uid ?: return
        val startTimestamp = Timestamp(weeks.last().first().time)

        db.collection("users").document(uid)
            .collection("finishedWorkouts")
            .whereGreaterThanOrEqualTo("timestamp", startTimestamp)
            .get()
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    task.result?.documents?.forEach { doc ->
                        val ts = doc.getTimestamp("timestamp") ?: return@forEach
                        val cal = Calendar.getInstance().apply { time = ts.toDate() }
                        val weekIdx = findWeekIndex(cal)
                        if (weekIdx >= 0) {
                            val burned = (doc.getLong("caloriesBurned") ?: 0).toInt()
                            workoutCalsByWeek.getOrPut(weekIdx) { mutableListOf() }.add(burned)
                            workoutCountByWeek[weekIdx] = (workoutCountByWeek[weekIdx] ?: 0) + 1
                            workoutDates.add(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(cal.time))
                        }
                    }
                }
                workoutsLoaded = true
                onAllDataLoaded()
            }
    }

    private fun fetchWeightData() {
        val uid = uid ?: run { weightLoaded = true; onAllDataLoaded(); return }
        db.collection("users").document(uid)
            .collection("weightHistory")
            .orderBy("date", Query.Direction.ASCENDING)
            .get()
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    task.result?.documents?.forEach { doc ->
                        val ts = doc.getTimestamp("date") ?: return@forEach
                        val w  = doc.getDouble("weight") ?: return@forEach
                        weightPoints.add(WeightPoint(ts.toDate().time, w))
                    }
                }
                weightLoaded = true
                onAllDataLoaded()
            }
    }

    private fun findWeekIndex(cal: Calendar): Int {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val dateStr = fmt.format(cal.time)
        weeks.forEachIndexed { idx, weekDays ->
            if (weekDays.any { fmt.format(it.time) == dateStr }) return idx
        }
        return -1
    }

    private fun onAllDataLoaded() {
        if (!journalLoaded || !workoutsLoaded || !weightLoaded || !isAdded) return
        activity?.runOnUiThread {
            textLoading.visibility = View.GONE
            renderStats()
        }
    }

    // ── Week math ─────────────────────────────────────────────────────────────

    private fun buildWeekRanges(count: Int): List<List<Calendar>> {
        val today = Calendar.getInstance()
        val monday = today.clone() as Calendar
        val daysFromMonday = (monday.get(Calendar.DAY_OF_WEEK) + 5) % 7
        monday.add(Calendar.DAY_OF_MONTH, -daysFromMonday)
        monday.set(Calendar.HOUR_OF_DAY, 0); monday.set(Calendar.MINUTE, 0)
        monday.set(Calendar.SECOND, 0); monday.set(Calendar.MILLISECOND, 0)
        return (0 until count).map { weekOffset ->
            (0 until 7).map { dayOffset ->
                (monday.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_MONTH, -(weekOffset * 7) + dayOffset)
                }
            }
        }
    }

    // ── Rendering ─────────────────────────────────────────────────────────────

    private fun renderStats() {
        weeksContainer.removeAllViews()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val labelFormat = SimpleDateFormat("MMM d", Locale.getDefault())
        val today = Calendar.getInstance()
        fun weekLabel(w: List<Calendar>) =
            "${labelFormat.format(w.first().time)} – ${labelFormat.format(w.last().time)}"

        val accentGreen = Color.parseColor("#45ba4b")
        val accentBlue = Color.parseColor("#4A90E2")
        val accentOrange = Color.parseColor("#E2844A")

        // ── Build data rows ───────────────────────────────────────────────────

        data class CalRow(val label: String, val consumed: Int, val target: Int, val balance: Int, val isCurrent: Boolean)
        val calRows = weeks.mapNotNull { w ->
            val past = w.filter { !it.after(today) }
            if (past.isEmpty()) null
            else {
                val consumed = past.sumOf { caloriesByDate[dateFormat.format(it.time)] ?: 0.0 }.toInt()
                val target = targetCalories * past.size
                CalRow(weekLabel(w), consumed, target, consumed - target, w == weeks.first())
            }
        }

        data class TopFoodRow(val label: String, val foodName: String, val grams: Double, val isCurrent: Boolean)
        val topFoodRows = weeks.mapIndexed { idx, w ->
            val past = w.filter { !it.after(today) }
            if (past.isEmpty()) return@mapIndexed null
            val combined = mutableMapOf<String, Double>()
            past.forEach { day ->
                foodGramsByDate[dateFormat.format(day.time)]?.forEach { (name, g) ->
                    combined[name] = (combined[name] ?: 0.0) + g
                }
            }
            val top = combined.maxByOrNull { it.value }
            TopFoodRow(weekLabel(w), top?.key ?: "", top?.value ?: 0.0, idx == 0)
        }.filterNotNull()

        data class WorkoutRow(val label: String, val count: Int, val isCurrent: Boolean)
        val workoutRows = weeks.mapIndexed { idx, w ->
            val past = w.filter { !it.after(today) }
            if (past.isEmpty()) null
            else WorkoutRow(weekLabel(w), workoutCountByWeek[idx] ?: 0, idx == 0)
        }.filterNotNull()
        val avgWorkouts = if (workoutRows.isNotEmpty()) workoutRows.map { it.count }.average() else 0.0

        data class BurnedRow(val label: String, val burned: Int, val isCurrent: Boolean)
        val burnedRows = weeks.mapIndexed { idx, w ->
            val past = w.filter { !it.after(today) }
            if (past.isEmpty()) null
            else BurnedRow(weekLabel(w), workoutCalsByWeek[idx]?.sum() ?: 0, idx == 0)
        }.filterNotNull()

        // ── BODY WEIGHT ───────────────────────────────────────────────────────

        val dp = resources.displayMetrics.density
        fun px(n: Int) = (n * dp).toInt()

        addSectionHeader("BODY WEIGHT", accentBlue)
        addStatTitle("Weight Evolution", "All recorded weight entries over time")

        val weightCard = baseCard(px(12))
        val weightInner = innerLayout(px(16), px(14))
        val chartView = WeightLineChartView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setData(weightPoints)
        }
        weightInner.addView(chartView)
        if (weightPoints.isNotEmpty()) {
            val latest = weightPoints.last()
            val latestDate = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(latest.date))
            weightInner.addView(TextView(requireContext()).apply {
                text = "Latest: ${"%.1f".format(latest.weight)} kg  ·  $latestDate"
                textSize = 12f
                setTextColor(Color.parseColor("#888888"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, px(8), 0, 0) }
            })
        }
        weightCard.addView(weightInner)
        weeksContainer.addView(weightCard)

        addSpacer(32)

        // ── NUTRITION ─────────────────────────────────────────────────────────

        addSectionHeader("NUTRITION", accentGreen)

        addStatTitle("Weekly Calorie Balance", "Tap to see previous weeks")
        if (calRows.isNotEmpty()) {
            val cur = calRows.first()
            buildCalorieCard(cur.label, cur.consumed, cur.target, cur.balance, true).also { card ->
                card.setOnClickListener {
                    showHistoryPopup("Weekly Calorie Balance") {
                        calRows.map { r -> buildCalorieCard(r.label, r.consumed, r.target, r.balance, r.isCurrent) }
                    }
                }
                weeksContainer.addView(card)
            }
        }

        addSpacer(16)

        addStatTitle("Most Consumed Aliment", "By total grams · Tap to see previous weeks")
        if (topFoodRows.isNotEmpty()) {
            val cur = topFoodRows.first()
            val curValue = if (cur.foodName.isEmpty()) "No food logged" else "${cur.foodName}  (${"%.0f".format(cur.grams)}g)"
            buildSimpleCard(cur.label, curValue, true, accentGreen).also { card ->
                card.setOnClickListener {
                    showHistoryPopup("Most Consumed Aliment") {
                        topFoodRows.map { r ->
                            val value = if (r.foodName.isEmpty()) "No food logged" else "${r.foodName}  (${"%.0f".format(r.grams)}g)"
                            buildSimpleCard(r.label, value, r.isCurrent, accentGreen)
                        }
                    }
                }
                weeksContainer.addView(card)
            }
        }

        addSpacer(16)

        addStatTitle("Nutrition Streak", "Consecutive days within calorie target · ≤120% counts")
        weeksContainer.addView(buildStreakCard(computeNutritionStreak(), accentGreen))

        addSpacer(32)

        // ── FITNESS ───────────────────────────────────────────────────────────

        addSectionHeader("FITNESS", accentBlue)

        addStatTitle("Workouts Per Week", "Avg: ${"%.1f".format(avgWorkouts)} · Tap to see previous weeks")
        if (workoutRows.isNotEmpty()) {
            val cur = workoutRows.first()
            buildSimpleCard(cur.label, "${cur.count} workout${if (cur.count != 1) "s" else ""}", true, accentBlue).also { card ->
                card.setOnClickListener {
                    showHistoryPopup("Workouts Per Week") {
                        workoutRows.map { r ->
                            buildSimpleCard(r.label, "${r.count} workout${if (r.count != 1) "s" else ""}", r.isCurrent, accentBlue)
                        }
                    }
                }
                weeksContainer.addView(card)
            }
        }

        addSpacer(16)

        addStatTitle("Burned Calories Per Week", "From workouts · Tap to see previous weeks")
        if (burnedRows.isNotEmpty()) {
            val cur = burnedRows.first()
            buildSimpleCard(cur.label, "${cur.burned} kcal burned", true, accentOrange).also { card ->
                card.setOnClickListener {
                    showHistoryPopup("Burned Calories Per Week") {
                        burnedRows.map { r -> buildSimpleCard(r.label, "${r.burned} kcal burned", r.isCurrent, accentOrange) }
                    }
                }
                weeksContainer.addView(card)
            }
        }

        addSpacer(16)

        addStatTitle("Fitness Streak", "Consecutive active days · up to 3 rest days allowed")
        weeksContainer.addView(buildStreakCard(computeFitnessStreak(), accentBlue))

        addSpacer(16)

        addStatTitle("Exercise Progress", "Tap to select an exercise")
        val exerciseProgressCard = baseCard(px(12))
        val progressInner = innerLayout(px(16), px(16))
        progressInner.addView(TextView(requireContext()).apply {
            text = "Tap to view exercise progress"
            textSize = 14f
            setTextColor(Color.parseColor("#888888"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, px(4), 0, px(4)) }
        })
        exerciseProgressCard.addView(progressInner)
        exerciseProgressCard.setOnClickListener {
            fetchAllExerciseHistory { history -> showExerciseSelectorDialog(history) }
        }
        weeksContainer.addView(exerciseProgressCard)

        addSpacer(32)

        // ── SUPPLEMENTS ───────────────────────────────────────────────────────────

        val accentPurple = Color.parseColor("#9B59B6")
        addSectionHeader("SUPPLEMENTS", accentPurple)
        addStatTitle("Supplement Usage", "Past 8 weeks — purple dot = taken that day")

        val allDays = weeks.reversed().flatMap { week -> week.map { dateFormat.format(it.time) } }
        val suppNames = supplementsByDate.values.flatten()
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .map { it.key }

        if (suppNames.isEmpty()) {
            val emptyCard = baseCard(px(12))
            val emptyInner = innerLayout(px(16), px(16))
            emptyInner.addView(TextView(requireContext()).apply {
                text = "No supplements logged in the past 8 weeks"
                textSize = 14f
                setTextColor(Color.parseColor("#666666"))
            })
            emptyCard.addView(emptyInner)
            weeksContainer.addView(emptyCard)
        } else {
            val suppCard = baseCard(px(12))
            val suppInner = innerLayout(px(12), px(14))
            suppInner.addView(SupplementCalendarView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                setData(SupplementCalendarView.CalendarData(
                    allDays = allDays,
                    supplementNames = suppNames,
                    supplementsByDay = supplementsByDate
                ))
            })
            suppCard.addView(suppInner)
            weeksContainer.addView(suppCard)
        }

        addSpacer(24)
    }

    // ── Section helpers ───────────────────────────────────────────────────────

    private fun addSectionHeader(text: String, color: Int) {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        weeksContainer.addView(TextView(ctx).apply {
            this.text = text
            textSize = 11f
            setTextColor(color)
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.14f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, (4 * dp).toInt()) }
        })
    }

    private fun addStatTitle(title: String, subtitle: String) {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        weeksContainer.addView(TextView(ctx).apply {
            text = title
            textSize = 18f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, (4 * dp).toInt()) }
        })
        weeksContainer.addView(TextView(ctx).apply {
            text = subtitle
            textSize = 12f
            setTextColor(Color.parseColor("#888888"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, (12 * dp).toInt()) }
        })
    }

    private fun addSpacer(heightDp: Int) {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        weeksContainer.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (heightDp * dp).toInt()
            )
        })
    }

    // ── Card builders ─────────────────────────────────────────────────────────

    private fun buildCalorieCard(
        label: String, consumed: Int, target: Int, balance: Int, isCurrentWeek: Boolean
    ): MaterialCardView {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        fun px(n: Int) = (n * dp).toInt()
        val isSurplus = balance > 0
        val barColor = if (isSurplus) Color.parseColor("#F44336") else Color.parseColor("#45ba4b")

        val card = baseCard(px(12))
        val inner = innerLayout(px(16), px(14))

        inner.addView(headerRow(label, isCurrentWeek, px(4)))

        inner.addView(TextView(ctx).apply {
            text = "Consumed: $consumed kcal  ·  Target: $target kcal"
            textSize = 12f
            setTextColor(Color.parseColor("#AAAAAA"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, px(10)) }
        })

        val barRatio = if (target > 0) (consumed.toFloat() / target).coerceIn(0f, 1f) else 0f
        val track = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor("#383838"))
                cornerRadius = px(6).toFloat()
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px(14)
            ).apply { setMargins(0, 0, 0, px(10)) }
        }
        if (barRatio > 0f) track.addView(View(ctx).apply {
            setBackgroundColor(barColor)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, barRatio)
        })
        if (barRatio < 1f) track.addView(View(ctx).apply {
            setBackgroundColor(Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f - barRatio)
        })
        inner.addView(track)

        val absBalance = Math.abs(balance)
        val balanceLabel = when { balance < 0 -> "DEFICIT"; balance > 0 -> "SURPLUS"; else -> "ON TARGET" }
        inner.addView(TextView(ctx).apply {
            text = "$balanceLabel: $absBalance kcal"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(barColor)
        })

        card.addView(inner)
        return card
    }

    private fun buildSimpleCard(
        label: String, value: String, isCurrentWeek: Boolean, accentColor: Int
    ): MaterialCardView {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        fun px(n: Int) = (n * dp).toInt()

        val card = baseCard(px(12))
        val inner = innerLayout(px(16), px(14))

        inner.addView(headerRow(label, isCurrentWeek, px(8)))
        inner.addView(TextView(ctx).apply {
            text = value
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(accentColor)
        })

        card.addView(inner)
        return card
    }

    // ── Shared card component helpers ─────────────────────────────────────────

    private fun baseCard(bottomMarginPx: Int): MaterialCardView {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        fun px(n: Int) = (n * dp).toInt()
        return MaterialCardView(ctx).apply {
            setCardBackgroundColor(Color.parseColor("#2A2A2A"))
            radius = px(16).toFloat()
            cardElevation = px(2).toFloat()
            strokeColor = Color.parseColor("#3A3A3A")
            strokeWidth = px(1)
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, bottomMarginPx) }
        }
    }

    private fun innerLayout(hPadPx: Int, vPadPx: Int): LinearLayout {
        return LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(hPadPx, vPadPx, hPadPx, vPadPx)
        }
    }

    private fun headerRow(label: String, isCurrentWeek: Boolean, bottomMarginPx: Int): LinearLayout {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        fun px(n: Int) = (n * dp).toInt()
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, bottomMarginPx) }
            addView(TextView(ctx).apply {
                text = label
                textSize = 15f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (isCurrentWeek) {
                addView(TextView(ctx).apply {
                    text = "In Progress"
                    textSize = 11f
                    setTextColor(Color.parseColor("#AAAAAA"))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        setColor(Color.parseColor("#383838"))
                        cornerRadius = px(20).toFloat()
                    }
                    setPadding(px(8), px(3), px(8), px(3))
                })
            }
        }
    }

    // ── Streak computation ────────────────────────────────────────────────────

    private fun computeNutritionStreak(): Int {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        if ((caloriesByDate[fmt.format(cal.time)] ?: 0.0) <= 0.0) {
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
        var streak = 0
        repeat(56) {
            val consumed = caloriesByDate[fmt.format(cal.time)] ?: 0.0
            if (consumed <= 0.0 || consumed > targetCalories * 1.20) return streak
            streak++
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
        return streak
    }

    private fun computeFitnessStreak(): Int {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        var streak = 0
        var consecutiveRest = 0
        repeat(56) {
            val key = fmt.format(cal.time)
            if (workoutDates.contains(key)) {
                streak++
                consecutiveRest = 0
            } else {
                consecutiveRest++
                if (consecutiveRest > 3) return streak
            }
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
        return streak
    }

    private fun buildStreakCard(count: Int, accentColor: Int): MaterialCardView {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        fun px(n: Int) = (n * dp).toInt()

        val card = baseCard(px(12))
        val inner = innerLayout(px(16), px(16))

        inner.addView(TextView(ctx).apply {
            text = if (count > 0) "$count day${if (count != 1) "s" else ""}" else "No streak yet"
            textSize = 28f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (count > 0) accentColor else Color.parseColor("#666666"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, px(4)) }
        })

        inner.addView(TextView(ctx).apply {
            text = if (count > 0) "consecutive days" else "Start your streak!"
            textSize = 12f
            setTextColor(Color.parseColor("#888888"))
        })

        card.addView(inner)
        return card
    }

    // ── History popup ─────────────────────────────────────────────────────────

    private fun showHistoryPopup(title: String, buildCards: () -> List<MaterialCardView>) {
        if (!isAdded) return
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        fun px(n: Int) = (n * dp).toInt()
        val screenHeight = resources.displayMetrics.heightPixels

        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor("#222222"))
                cornerRadius = px(20).toFloat()
            }
            setPadding(px(20), px(20), px(20), px(20))
        }

        // Header: ✕ on the left, title next to it
        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, px(16)) }
        }
        headerRow.addView(TextView(ctx).apply {
            text = "✕"
            textSize = 18f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, px(14), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { dialog.dismiss() }
        })
        headerRow.addView(TextView(ctx).apply {
            text = title
            textSize = 17f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        root.addView(headerRow)

        // Scrollable week cards — capped at 60% of screen height
        val scrollView = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (screenHeight * 0.60).toInt()
            )
        }
        val cardsContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        buildCards().forEach { card ->
            (card.parent as? ViewGroup)?.removeView(card)
            cardsContainer.addView(card)
        }
        scrollView.addView(cardsContainer)
        root.addView(scrollView)

        dialog.setContentView(root)
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    // ── Exercise progress ─────────────────────────────────────────────────────

    private fun fetchAllExerciseHistory(
        onComplete: (Map<String, MutableList<Pair<Long, Map<String, Any>>>>) -> Unit
    ) {
        val uid = uid ?: return
        val history = mutableMapOf<String, MutableList<Pair<Long, Map<String, Any>>>>()
        db.collection("users").document(uid)
            .collection("finishedWorkouts")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .get()
            .addOnCompleteListener { task ->
                if (!isAdded) return@addOnCompleteListener
                if (task.isSuccessful) {
                    task.result?.documents?.forEach { doc ->
                        val ts = doc.getTimestamp("timestamp") ?: return@forEach
                        val dateMs = ts.toDate().time
                        @Suppress("UNCHECKED_CAST")
                        val exercises = doc.get("exercises") as? List<Map<String, Any>> ?: emptyList()
                        exercises.forEach { exMap ->
                            val name = exMap["name"] as? String ?: return@forEach
                            history.getOrPut(name) { mutableListOf() }.add(dateMs to exMap)
                        }
                    }
                }
                activity?.runOnUiThread { onComplete(history) }
            }
    }

    private fun showExerciseSelectorDialog(
        history: Map<String, MutableList<Pair<Long, Map<String, Any>>>>
    ) {
        if (!isAdded) return
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        fun px(n: Int) = (n * dp).toInt()

        val names = history.keys.sorted()

        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor("#222222"))
                cornerRadius = px(20).toFloat()
            }
            setPadding(px(20), px(20), px(20), px(20))
        }

        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, px(16)) }
        }
        headerRow.addView(TextView(ctx).apply {
            text = "✕"
            textSize = 18f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, px(14), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { dialog.dismiss() }
        })
        headerRow.addView(TextView(ctx).apply {
            text = "Exercise Progress"
            textSize = 17f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        root.addView(headerRow)

        if (names.isEmpty()) {
            root.addView(TextView(ctx).apply {
                text = "No exercise history yet.\nComplete a workout to start tracking progress."
                textSize = 14f
                setTextColor(Color.parseColor("#888888"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, px(8)) }
            })
        } else {
            val scrollView = ScrollView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (resources.displayMetrics.heightPixels * 0.55).toInt()
                )
            }
            val listLayout = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            names.forEach { name ->
                listLayout.addView(TextView(ctx).apply {
                    text = name
                    textSize = 15f
                    setTextColor(Color.WHITE)
                    setPadding(px(4), px(14), px(4), px(14))
                    isClickable = true
                    isFocusable = true
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                    setOnClickListener {
                        dialog.dismiss()
                        showExerciseChartDialog(name, history[name] ?: emptyList())
                    }
                })
                listLayout.addView(View(ctx).apply {
                    setBackgroundColor(Color.parseColor("#333333"))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
                })
            }
            scrollView.addView(listLayout)
            root.addView(scrollView)
        }

        dialog.setContentView(root)
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    private fun showExerciseChartDialog(
        exerciseName: String,
        workoutHistory: List<Pair<Long, Map<String, Any>>>
    ) {
        if (!isAdded) return
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        fun px(n: Int) = (n * dp).toInt()

        // Build chart points
        val points = mutableListOf<ExerciseSetPoint>()
        var isCardio = false
        var metricsType = ""
        var allWeightsZero = true

        workoutHistory.sortedBy { it.first }.forEach { (dateMs, exMap) ->
            isCardio = exMap["isCardio"] as? Boolean ?: false
            metricsType = exMap["metricsType"] as? String ?: ""
            @Suppress("UNCHECKED_CAST")
            val sets = exMap["sets"] as? List<Map<String, Any>> ?: emptyList()
            sets.forEach { setMap ->
                val setNum = (setMap["setNumber"] as? Long)?.toInt()
                    ?: (setMap["setNumber"] as? Int) ?: return@forEach
                if (isCardio) {
                    val time = (setMap["time"] as? Double) ?: (setMap["time"] as? Long)?.toDouble() ?: 0.0
                    val distance = (setMap["distance"] as? Double) ?: (setMap["distance"] as? Long)?.toDouble() ?: 0.0
                    val value = if (metricsType == "distance_time") distance else time
                    points.add(ExerciseSetPoint(dateMs, setNum, value))
                } else {
                    val weight = (setMap["weight"] as? Double) ?: (setMap["weight"] as? Long)?.toDouble() ?: 0.0
                    val reps = (setMap["reps"] as? Long)?.toInt() ?: (setMap["reps"] as? Int) ?: 0
                    if (weight != 0.0) allWeightsZero = false
                    points.add(ExerciseSetPoint(dateMs, setNum, weight))
                }
            }
        }

        // Determine mode; fall back to reps if all weights are 0
        val mode: ExerciseChartMode
        if (!isCardio && allWeightsZero && points.isNotEmpty()) {
            points.clear()
            workoutHistory.sortedBy { it.first }.forEach { (dateMs, exMap) ->
                @Suppress("UNCHECKED_CAST")
                val sets = exMap["sets"] as? List<Map<String, Any>> ?: emptyList()
                sets.forEach { setMap ->
                    val setNum = (setMap["setNumber"] as? Long)?.toInt()
                        ?: (setMap["setNumber"] as? Int) ?: return@forEach
                    val reps = (setMap["reps"] as? Long)?.toInt() ?: (setMap["reps"] as? Int) ?: 0
                    points.add(ExerciseSetPoint(dateMs, setNum, reps.toDouble()))
                }
            }
            mode = ExerciseChartMode.STRENGTH_REPS
        } else {
            mode = when {
                isCardio && metricsType == "distance_time" -> ExerciseChartMode.CARDIO_DISTANCE
                isCardio -> ExerciseChartMode.CARDIO_TIME
                else -> ExerciseChartMode.STRENGTH_WEIGHT
            }
        }

        val unitLabel = when (mode) {
            ExerciseChartMode.STRENGTH_WEIGHT -> "kg"
            ExerciseChartMode.STRENGTH_REPS -> "reps"
            ExerciseChartMode.CARDIO_TIME -> "min"
            ExerciseChartMode.CARDIO_DISTANCE -> "km"
        }

        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor("#222222"))
                cornerRadius = px(20).toFloat()
            }
            setPadding(px(20), px(20), px(20), px(20))
        }

        // Header
        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, px(4)) }
        }
        headerRow.addView(TextView(ctx).apply {
            text = "✕"
            textSize = 18f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 0, px(14), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { dialog.dismiss() }
        })
        headerRow.addView(TextView(ctx).apply {
            text = exerciseName
            textSize = 17f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        root.addView(headerRow)

        root.addView(TextView(ctx).apply {
            text = "Y-axis: $unitLabel  ·  one line per set"
            textSize = 12f
            setTextColor(Color.parseColor("#888888"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, px(14)) }
        })

        val chartView = ExerciseProgressChartView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setData(ExerciseProgressData(exerciseName, mode, points))
        }
        root.addView(chartView)

        dialog.setContentView(root)
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }
}
