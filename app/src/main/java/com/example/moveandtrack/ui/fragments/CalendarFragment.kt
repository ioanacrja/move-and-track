package com.example.moveandtrack.ui.fragments

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import com.example.moveandtrack.R
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class CalendarFragment : Fragment(R.layout.fragment_calendar) {

    private enum class FilterMode { ALL, NUTRITION, WORKOUTS }

    private data class DayData(
        val kcal: Double,
        val protein: Double,
        val carbs: Double,
        val fats: Double,
        val targetCalories: Int,
        val targetProtein: Int,
        val targetCarbs: Int,
        val targetFats: Int
    )

    private data class WorkoutSummary(
        val templateName: String,
        val durationSeconds: Long,
        val caloriesBurned: Int?
    )

    private lateinit var gridCalendar: GridLayout
    private lateinit var textMonthYear: TextView
    private val displayedMonth = Calendar.getInstance()

    private val db  = FirebaseFirestore.getInstance()
    private val uid get() = FirebaseAuth.getInstance().currentUser?.uid

    private var targetCalories: Int = 0
    private var targetProtein:  Int = 0
    private var targetCarbs:    Int = 0
    private var targetFats:     Int = 0

    private var loggedDays:  Map<Int, DayData>              = emptyMap()
    private var workoutDays: Map<Int, List<WorkoutSummary>> = emptyMap()
    private var filterMode:  FilterMode                     = FilterMode.ALL

    // Summary panel views
    private lateinit var summaryPanel:             View
    private lateinit var textSummaryDate:          TextView
    private lateinit var nutritionSection:         View
    private lateinit var progressSummaryCalories:  ProgressBar
    private lateinit var textSummaryConsumed:      TextView
    private lateinit var textSummaryTarget:        TextView
    private lateinit var textSummaryProtein:       TextView
    private lateinit var progressSummaryProtein:   ProgressBar
    private lateinit var textSummaryCarbs:         TextView
    private lateinit var progressSummaryCarbs:     ProgressBar
    private lateinit var textSummaryFats:          TextView
    private lateinit var progressSummaryFats:      ProgressBar
    private lateinit var dividerWorkout:           View
    private lateinit var workoutSummaryContainer:  LinearLayout
    private lateinit var filterAll:                TextView
    private lateinit var filterNutrition:          TextView
    private lateinit var filterWorkouts:           TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        textMonthYear = view.findViewById(R.id.text_month_year)
        gridCalendar  = view.findViewById(R.id.grid_calendar)

        summaryPanel            = view.findViewById(R.id.summary_panel)
        textSummaryDate         = view.findViewById(R.id.text_summary_date)
        nutritionSection        = view.findViewById(R.id.nutrition_section)
        progressSummaryCalories = view.findViewById(R.id.progress_summary_calories)
        textSummaryConsumed     = view.findViewById(R.id.text_summary_consumed)
        textSummaryTarget       = view.findViewById(R.id.text_summary_target)
        textSummaryProtein      = view.findViewById(R.id.text_summary_protein)
        progressSummaryProtein  = view.findViewById(R.id.progress_summary_protein)
        textSummaryCarbs        = view.findViewById(R.id.text_summary_carbs)
        progressSummaryCarbs    = view.findViewById(R.id.progress_summary_carbs)
        textSummaryFats         = view.findViewById(R.id.text_summary_fats)
        progressSummaryFats     = view.findViewById(R.id.progress_summary_fats)
        dividerWorkout          = view.findViewById(R.id.divider_workout)
        workoutSummaryContainer = view.findViewById(R.id.workout_summary_container)
        filterAll               = view.findViewById(R.id.filter_all)
        filterNutrition         = view.findViewById(R.id.filter_nutrition)
        filterWorkouts          = view.findViewById(R.id.filter_workouts)

        filterAll.setOnClickListener       { setFilter(FilterMode.ALL) }
        filterNutrition.setOnClickListener { setFilter(FilterMode.NUTRITION) }
        filterWorkouts.setOnClickListener  { setFilter(FilterMode.WORKOUTS) }

        view.findViewById<ImageButton>(R.id.btn_prev).setOnClickListener {
            displayedMonth.add(Calendar.MONTH, -1)
            hideDaySummary()
            fetchMonthData()
        }
        view.findViewById<ImageButton>(R.id.btn_next).setOnClickListener {
            displayedMonth.add(Calendar.MONTH, 1)
            hideDaySummary()
            fetchMonthData()
        }

        fetchMonthData()
    }

    private fun fetchMonthData() {
        val uid = uid ?: run { buildCalendar(); return }

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (!isAdded) return@addOnSuccessListener
                val profile = doc.get("profile") as? Map<*, *>
                targetCalories = (profile?.get("targetCalories") as? Long)?.toInt() ?: 0
                targetProtein  = (profile?.get("targetProtein")  as? Long)?.toInt() ?: 0
                targetCarbs    = (profile?.get("targetCarbs")    as? Long)?.toInt() ?: 0
                targetFats     = (profile?.get("targetFats")     as? Long)?.toInt() ?: 0
                fetchJournalForMonth(uid)
            }
            .addOnFailureListener {
                if (!isAdded) return@addOnFailureListener
                buildCalendar()
            }
    }

    private fun fetchJournalForMonth(uid: String) {
        val year        = displayedMonth.get(Calendar.YEAR)
        val month       = displayedMonth.get(Calendar.MONTH) + 1
        val daysInMonth = displayedMonth.getActualMaximum(Calendar.DAY_OF_MONTH)

        val results = mutableMapOf<Int, DayData>()
        var pending = daysInMonth

        for (day in 1..daysInMonth) {
            val dateStr = "%04d-%02d-%02d".format(year, month, day)
            db.collection("users").document(uid)
                .collection("journal").document(dateStr)
                .get()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful && task.result.exists()) {
                        var totalKcal  = 0.0
                        var totalProt  = 0.0
                        var totalCarbs = 0.0
                        var totalFats  = 0.0

                        for (meal in listOf("breakfast", "lunch", "dinner")) {
                            val items = task.result.get(meal) as? List<*> ?: continue
                            for (item in items) {
                                val map = item as? Map<*, *> ?: continue
                                fun num(k: String) =
                                    (map[k] as? Double) ?: (map[k] as? Long)?.toDouble() ?: 0.0
                                val grams = (map["grams"] as? Double)
                                    ?: (map["grams"] as? Long)?.toDouble() ?: 100.0
                                val f = grams / 100.0
                                totalKcal  += num("kcal")    * f
                                totalProt  += num("protein") * f
                                totalCarbs += num("carbs")   * f
                                totalFats  += num("fats")    * f
                            }
                        }

                        fun docInt(key: String, fallback: Int) =
                            task.result.getLong(key)?.toInt() ?: fallback

                        if (totalKcal > 0) {
                            results[day] = DayData(
                                kcal           = totalKcal,
                                protein        = totalProt,
                                carbs          = totalCarbs,
                                fats           = totalFats,
                                targetCalories = docInt("targetCalories", targetCalories),
                                targetProtein  = docInt("targetProtein",  targetProtein),
                                targetCarbs    = docInt("targetCarbs",    targetCarbs),
                                targetFats     = docInt("targetFats",     targetFats)
                            )
                        }
                    }
                    pending--
                    if (pending == 0) {
                        if (!isAdded) return@addOnCompleteListener
                        loggedDays = results
                        activity?.runOnUiThread { fetchWorkoutsForMonth(uid) }
                    }
                }
        }
    }

    private fun fetchWorkoutsForMonth(uid: String) {
        val year  = displayedMonth.get(Calendar.YEAR)
        val month = displayedMonth.get(Calendar.MONTH)

        val startCal = Calendar.getInstance().apply {
            set(year, month, 1, 0, 0, 0); set(Calendar.MILLISECOND, 0)
        }
        val endCal = (startCal.clone() as Calendar).apply { add(Calendar.MONTH, 1) }

        db.collection("users").document(uid)
            .collection("finishedWorkouts")
            .whereGreaterThanOrEqualTo("timestamp", Timestamp(startCal.time))
            .whereLessThan("timestamp", Timestamp(endCal.time))
            .get()
            .addOnCompleteListener { task ->
                if (!isAdded) return@addOnCompleteListener
                val days = mutableMapOf<Int, MutableList<WorkoutSummary>>()
                if (task.isSuccessful) {
                    val dayCal = Calendar.getInstance()
                    for (doc in task.result.documents) {
                        val ts = doc.getTimestamp("timestamp") ?: continue
                        dayCal.time = ts.toDate()
                        val day = dayCal.get(Calendar.DAY_OF_MONTH)
                        val summary = WorkoutSummary(
                            templateName    = doc.getString("templateName") ?: "Workout",
                            durationSeconds = doc.getLong("durationSeconds") ?: 0L,
                            caloriesBurned  = doc.getLong("caloriesBurned")?.toInt()
                                ?: doc.getDouble("caloriesBurned")?.toInt()
                        )
                        days.getOrPut(day) { mutableListOf() }.add(summary)
                    }
                }
                workoutDays = days
                activity?.runOnUiThread { buildCalendar() }
            }
    }

    private fun buildCalendar() {
        // Defer until the GridLayout has been measured — weight-based sizing is unreliable
        // on API 22; we use explicit pixel dimensions instead.
        if (gridCalendar.width == 0 || gridCalendar.height == 0) {
            gridCalendar.post { buildCalendar() }
            return
        }

        val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        textMonthYear.text = sdf.format(displayedMonth.time)

        gridCalendar.removeAllViews()

        val today = Calendar.getInstance()

        val month = displayedMonth.clone() as Calendar
        month.set(Calendar.DAY_OF_MONTH, 1)

        var startOffset = month.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY
        if (startOffset < 0) startOffset += 7

        val daysInMonth    = month.getActualMaximum(Calendar.DAY_OF_MONTH)
        val prevMonth      = (month.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        val daysInPrevMonth = prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        val totalCells     = Math.ceil((startOffset + daysInMonth) / 7.0).toInt() * 7

        val numRows    = totalCells / 7
        val cellWidth  = gridCalendar.width / 7
        val cellHeight = gridCalendar.height / numRows

        for (i in 0 until totalCells) {
            val (dayNumber, isCurrentMonth) = when {
                i < startOffset              -> Pair(daysInPrevMonth - startOffset + i + 1, false)
                i < startOffset + daysInMonth -> Pair(i - startOffset + 1, true)
                else                          -> Pair(i - startOffset - daysInMonth + 1, false)
            }

            val isToday = isCurrentMonth
                && dayNumber == today.get(Calendar.DAY_OF_MONTH)
                && displayedMonth.get(Calendar.MONTH) == today.get(Calendar.MONTH)
                && displayedMonth.get(Calendar.YEAR)  == today.get(Calendar.YEAR)

            val consumed   = if (isCurrentMonth) loggedDays[dayNumber] else null
            val hasRing    = consumed != null && consumed.targetCalories > 0
                && filterMode != FilterMode.WORKOUTS
            val hasWorkout = isCurrentMonth && dayNumber in workoutDays
                && filterMode != FilterMode.NUTRITION

            val rowSpec = GridLayout.spec(GridLayout.UNDEFINED)
            val colSpec = GridLayout.spec(GridLayout.UNDEFINED)
            val params  = GridLayout.LayoutParams(rowSpec, colSpec).apply {
                width = cellWidth; height = cellHeight
            }

            val cellView: View = if (hasRing || hasWorkout) {
                FrameLayout(requireContext()).apply {
                    if (isToday) setBackgroundResource(R.drawable.bg_calendar_today)

                    if (hasWorkout && !isToday) {
                        addView(View(requireContext()).apply {
                            background = android.graphics.drawable.GradientDrawable().apply {
                                shape = android.graphics.drawable.GradientDrawable.OVAL
                                setColor(Color.argb(70, 0x00, 0x00, 0x00))
                            }
                            layoutParams = FrameLayout.LayoutParams(
                                dpToPx(36), dpToPx(36), Gravity.CENTER)
                        })
                    }

                    // Food progress ring (outer, full size)
                    if (hasRing) {
                        val pct = ((consumed!!.kcal / consumed.targetCalories) * 100)
                            .toInt().coerceIn(0, 100)
                        val diff = Math.abs(consumed.kcal - consumed.targetCalories)
                        val ringColor = when {
                            diff <= 150 -> Color.parseColor("#4CAF50")
                            diff <= 300 -> Color.parseColor("#FF9800")
                            else        -> Color.parseColor("#F44336")
                        }
                        addView(ProgressBar(requireContext(), null,
                            android.R.attr.progressBarStyleHorizontal).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                dpToPx(36), dpToPx(36), Gravity.CENTER)
                            progressDrawable = ResourcesCompat.getDrawable(
                                resources, R.drawable.circular_progress_calendar, null)
                            rotation = -90f
                            max = 100
                            progress = pct
                            progressTintList = ColorStateList.valueOf(ringColor)
                        })
                    }

                    // Workout icon: dumbbell pinned to bottom-center
                    if (hasWorkout) {
                        addView(android.widget.ImageView(requireContext()).apply {
                            setImageResource(R.drawable.ic_workouts)
                            imageTintList = ColorStateList.valueOf(Color.WHITE)
                            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                            layoutParams = FrameLayout.LayoutParams(
                                dpToPx(14), dpToPx(14),
                                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                            ).apply { bottomMargin = 0 }
                        })
                    }

                    // Day number label (always on top)
                    addView(TextView(requireContext()).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT)
                        text = dayNumber.toString()
                        gravity = Gravity.CENTER
                        textSize = 14f
                        setTextColor(Color.WHITE)
                    })
                }
            } else {
                TextView(requireContext()).apply {
                    text = dayNumber.toString()
                    gravity = Gravity.CENTER
                    textSize = 14f
                    setTextColor(if (isCurrentMonth) Color.WHITE else Color.parseColor("#555555"))
                    if (isToday) setBackgroundResource(R.drawable.bg_calendar_today)
                }
            }

            if (isCurrentMonth) {
                cellView.setOnClickListener {
                    val food     = if (filterMode != FilterMode.WORKOUTS) loggedDays[dayNumber] else null
                    val workouts = if (filterMode != FilterMode.NUTRITION) workoutDays[dayNumber] else null
                    if (food != null || !workouts.isNullOrEmpty()) {
                        showDaySummary(dayNumber, food, workouts)
                    } else {
                        hideDaySummary()
                    }
                }
            }

            gridCalendar.addView(cellView, params)
        }
    }

    private fun showDaySummary(day: Int, d: DayData?, workouts: List<WorkoutSummary>?) {
        summaryPanel.visibility = View.VISIBLE

        val cal = displayedMonth.clone() as Calendar
        cal.set(Calendar.DAY_OF_MONTH, day)
        textSummaryDate.text = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault())
            .format(cal.time)

        // Nutrition section
        if (d != null) {
            nutritionSection.visibility = View.VISIBLE

            val calPct = if (d.targetCalories > 0)
                ((d.kcal / d.targetCalories) * 100).toInt().coerceIn(0, 100) else 0
            progressSummaryCalories.progress = calPct
            val diff = Math.abs(d.kcal - d.targetCalories)
            val ringColor = when {
                diff <= 150 -> Color.parseColor("#4CAF50")
                diff <= 300 -> Color.parseColor("#FF9800")
                else        -> Color.parseColor("#F44336")
            }
            progressSummaryCalories.progressTintList = ColorStateList.valueOf(ringColor)
            textSummaryConsumed.text = "${d.kcal.toInt()} kcal"
            textSummaryTarget.text   = "/ ${d.targetCalories} kcal"

            fun barPct(consumed: Double, target: Int) =
                if (target > 0) ((consumed / target) * 100).toInt().coerceIn(0, 100) else 0

            textSummaryProtein.text         = "Protein ${d.protein.toInt()} / ${d.targetProtein} g"
            progressSummaryProtein.progress = barPct(d.protein, d.targetProtein)
            textSummaryCarbs.text           = "Carbs ${d.carbs.toInt()} / ${d.targetCarbs} g"
            progressSummaryCarbs.progress   = barPct(d.carbs, d.targetCarbs)
            textSummaryFats.text            = "Fats ${d.fats.toInt()} / ${d.targetFats} g"
            progressSummaryFats.progress    = barPct(d.fats, d.targetFats)
        } else {
            nutritionSection.visibility = View.GONE
        }

        // Workout section
        workoutSummaryContainer.removeAllViews()
        if (!workouts.isNullOrEmpty()) {
            dividerWorkout.visibility          = if (d != null) View.VISIBLE else View.GONE
            workoutSummaryContainer.visibility = View.VISIBLE

            val dp = { n: Int -> (n * resources.displayMetrics.density).toInt() }

            for (w in workouts) {
                val row = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity     = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(6) }
                }

                // Name
                row.addView(TextView(requireContext()).apply {
                    text      = "🏋️  ${w.templateName}"
                    textSize  = 13f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    layoutParams = LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })

                // Duration
                row.addView(TextView(requireContext()).apply {
                    text     = formatDuration(w.durationSeconds)
                    textSize = 12f
                    setTextColor(Color.parseColor("#45ba4b"))
                    setPadding(dp(8), 0, 0, 0)
                })

                // Calories (if available)
                if (w.caloriesBurned != null) {
                    row.addView(TextView(requireContext()).apply {
                        text     = "  🔥 ${w.caloriesBurned} kcal"
                        textSize = 12f
                        setTextColor(Color.parseColor("#FF7043"))
                    })
                }

                workoutSummaryContainer.addView(row)
            }
        } else {
            dividerWorkout.visibility          = View.GONE
            workoutSummaryContainer.visibility = View.GONE
        }
    }

    private fun setFilter(mode: FilterMode) {
        if (filterMode == mode) return
        filterMode = mode
        hideDaySummary()
        updateFilterButtons()
        buildCalendar()
    }

    private fun updateFilterButtons() {
        val active   = Color.WHITE
        val inactive = Color.parseColor("#888888")
        listOf(
            filterAll       to FilterMode.ALL,
            filterNutrition to FilterMode.NUTRITION,
            filterWorkouts  to FilterMode.WORKOUTS
        ).forEach { (tv, mode) ->
            if (mode == filterMode) {
                tv.setBackgroundResource(R.drawable.bg_filter_active)
                tv.setTextColor(active)
            } else {
                tv.setBackgroundColor(Color.TRANSPARENT)
                tv.setTextColor(inactive)
            }
        }
    }

    private fun hideDaySummary() {
        summaryPanel.visibility = View.GONE
    }

    private fun formatDuration(totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%dh %02dm %02ds".format(h, m, s)
        else if (m > 0) "%dm %02ds".format(m, s)
        else "${s}s"
    }

    private fun dpToPx(dp: Int) = (dp * resources.displayMetrics.density).toInt()
}
