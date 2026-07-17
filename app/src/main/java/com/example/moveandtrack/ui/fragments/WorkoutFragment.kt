package com.example.moveandtrack.ui.fragments

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.os.Bundle
import android.os.CountDownTimer
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.moveandtrack.R
import com.example.moveandtrack.model.WorkoutTemplate
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class WorkoutFragment : Fragment(R.layout.fragment_workout) {

    private val db  = FirebaseFirestore.getInstance()
    private val uid get() = FirebaseAuth.getInstance().currentUser?.uid

    private var allExercises: List<Pair<String, String>> = emptyList()
    private var activeTimer: CountDownTimer? = null
    private var activeProgressBar: android.widget.ProgressBar? = null
    private var breakTimerRemainingMillis = 0L
    private var activeTimerTv: TextView? = null
    private var userBodyWeightKg: Double = 70.0

    private lateinit var templatesContainer: LinearLayout

    private val categoryMap = linkedMapOf(
        "All (A-Z)"  to null as String?,
        "Cardio"     to "cardio",
        "Arms"       to "arms",
        "Core"       to "core",
        "Back"       to "back",
        "Chest"      to "chest",
        "Legs"       to "legs",
        "Shoulders"  to "shoulders",
        "Glutes"     to "glutes",
        "Full Body"  to "full_body"
    )

    override fun onDestroyView() {
        super.onDestroyView()
        activeTimer?.cancel()
        activeTimer = null
        activeProgressBar?.progress = 0
        activeProgressBar = null
        activeTimerTv = null
        breakTimerRemainingMillis = 0L
        activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        templatesContainer = view.findViewById(R.id.templates_container)

        view.findViewById<View>(R.id.btnCreateTemplate).setOnClickListener {
            openCreateTemplateDialog()
        }
        view.findViewById<View>(R.id.btnSeeAllExercises).setOnClickListener {
            withExercises { showExercisesDialog() }
        }
        view.findViewById<View>(R.id.btnFinishedWorkouts).setOnClickListener {
            startActivity(android.content.Intent(requireContext(),
                com.example.moveandtrack.ui.FinishedWorkoutsActivity::class.java))
        }

        loadExercises()
        loadTemplates()
        loadUserBodyWeight()
    }

    private fun loadUserBodyWeight() {
        val uid = uid ?: return
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                @Suppress("UNCHECKED_CAST")
                val pd = doc.get("personalData") as? Map<String, Any>
                val w  = (pd?.get("weight") as? Double) ?: (pd?.get("weight") as? Long)?.toDouble()
                if (w != null && w > 0) userBodyWeightKg = w
            }
    }

    // ── Exercise loading ──────────────────────────────────────────────────────

    private fun loadExercises() {
        db.collection("exercises").get()
            .addOnSuccessListener { snapshot ->
                if (!isAdded) return@addOnSuccessListener
                allExercises = snapshot.documents
                    .mapNotNull { doc ->
                        val name = doc.getString("name") ?: return@mapNotNull null
                        val cat  = doc.getString("category") ?: ""
                        name to cat
                    }
                    .distinctBy { it.first }
                    .sortedBy { it.first }
            }
    }

    /** Ensures exercises are loaded before running [block]. */
    private fun withExercises(block: () -> Unit) {
        if (allExercises.isNotEmpty()) { block(); return }
        db.collection("exercises").get()
            .addOnSuccessListener { snapshot ->
                if (!isAdded) return@addOnSuccessListener
                allExercises = snapshot.documents
                    .mapNotNull { doc ->
                        val name = doc.getString("name") ?: return@mapNotNull null
                        val cat  = doc.getString("category") ?: ""
                        name to cat
                    }
                    .distinctBy { it.first }
                    .sortedBy { it.first }
                block()
            }
    }

    // ── See All Exercises dialog ──────────────────────────────────────────────

    private fun showExercisesDialog() {
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_exercises, null)

        val spinner    = dialogView.findViewById<Spinner>(R.id.spinner_filter)
        val listLayout = dialogView.findViewById<LinearLayout>(R.id.list_exercises)

        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            categoryMap.keys.toList()
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter

        fun populate(categoryFilter: String?) {
            listLayout.removeAllViews()
            val items = if (categoryFilter == null) allExercises
                        else allExercises.filter { it.second == categoryFilter }
            var currentLetter = ""
            items.forEach { (name, _) ->
                val letter = name.first().uppercaseChar().toString()
                if (letter != currentLetter) {
                    currentLetter = letter
                    listLayout.addView(TextView(requireContext()).apply {
                        text = letter
                        textSize = 13f
                        setTextColor(Color.parseColor("#45ba4b"))
                        setTypeface(typeface, Typeface.BOLD)
                        setPadding(0, 28, 0, 6)
                    })
                }
                listLayout.addView(TextView(requireContext()).apply {
                    text = name
                    textSize = 15f
                    setTextColor(Color.WHITE)
                    setPadding(8, 16, 0, 16)
                })
            }
        }

        populate(null)

        val categoryValues = categoryMap.values.toList()
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                populate(categoryValues[pos])
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }

        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).create()
        dialogView.findViewById<TextView>(R.id.btn_close_dialog).setOnClickListener {
            dialog.dismiss()
        }
        dialog.show()
        dialog.window?.setBackgroundDrawable(
            ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog_rounded))
    }

    // ── Exercise picker (multi-select) ────────────────────────────────────────

    private fun showExercisePickerDialog(onDone: (List<String>) -> Unit) {
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_exercise_picker, null)

        val spinner    = dialogView.findViewById<Spinner>(R.id.spinner_filter)
        val listLayout = dialogView.findViewById<LinearLayout>(R.id.list_exercises)
        val doneBtn    = dialogView.findViewById<TextView>(R.id.btn_done_picker)

        val selected = mutableSetOf<String>()
        var currentFilter: String? = null

        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            categoryMap.keys.toList()
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter

        fun populatePicker(categoryFilter: String?) {
            currentFilter = categoryFilter
            listLayout.removeAllViews()
            val items = if (categoryFilter == null) allExercises
                        else allExercises.filter { it.second == categoryFilter }
            var currentLetter = ""
            items.forEach { (name, _) ->
                val letter = name.first().uppercaseChar().toString()
                if (letter != currentLetter) {
                    currentLetter = letter
                    listLayout.addView(TextView(requireContext()).apply {
                        text = letter
                        textSize = 13f
                        setTextColor(Color.parseColor("#45ba4b"))
                        setTypeface(typeface, Typeface.BOLD)
                        setPadding(0, 28, 0, 6)
                    })
                }
                val isSelected = name in selected
                listLayout.addView(TextView(requireContext()).apply {
                    text = if (isSelected) "✓  $name" else "    $name"
                    textSize = 15f
                    setTextColor(if (isSelected) Color.parseColor("#45ba4b") else Color.WHITE)
                    setPadding(8, 16, 0, 16)
                    setOnClickListener {
                        if (isSelected) selected.remove(name) else selected.add(name)
                        populatePicker(currentFilter)
                    }
                })
            }
        }

        populatePicker(null)

        val categoryValues = categoryMap.values.toList()
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                populatePicker(categoryValues[pos])
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }

        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).create()
        doneBtn.setOnClickListener {
            onDone(selected.toList())
            dialog.dismiss()
        }
        dialog.show()
        dialog.window?.setBackgroundDrawable(
            ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog_rounded))
    }

    // ── Templates list ────────────────────────────────────────────────────────

    private fun loadTemplates() {
        val uid = uid ?: return
        db.collection("users").document(uid)
            .collection("workoutTemplates")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { templateSnap ->
                if (!isAdded) return@addOnSuccessListener
                val templates = templateSnap.documents.map { doc ->
                    @Suppress("UNCHECKED_CAST")
                    val entries = (doc.get("entries") as? List<Map<String, Any>>) ?: emptyList()
                    WorkoutTemplate(id = doc.id, name = doc.getString("name") ?: "", entries = entries)
                }

                fun render(lastDoneMap: Map<String, Date>) {
                    if (!isAdded) return
                    activity?.runOnUiThread {
                        templatesContainer.removeAllViews()
                        templates.forEach { addTemplateCard(it, lastDoneMap[it.id]) }
                    }
                }

                db.collection("users").document(uid)
                    .collection("finishedWorkouts")
                    .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(500)
                    .get()
                    .addOnSuccessListener { fwSnap ->
                        val lastDoneMap = mutableMapOf<String, Date>()
                        fwSnap.documents.forEach { doc ->
                            val tid = doc.getString("templateId") ?: return@forEach
                            if (!lastDoneMap.containsKey(tid)) {
                                doc.getTimestamp("timestamp")?.toDate()?.let { lastDoneMap[tid] = it }
                            }
                        }
                        render(lastDoneMap)
                    }
                    .addOnFailureListener { render(emptyMap()) }
            }
    }

    private fun addTemplateCard(template: WorkoutTemplate, lastDone: Date? = null) {
        val density = resources.displayMetrics.density

        val card = MaterialCardView(requireContext()).apply {
            setCardBackgroundColor(Color.parseColor("#2A2A2A"))
            radius = 16 * density
            cardElevation = 0f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, (12 * density).toInt()) }
        }

        val inner = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (16 * density).toInt()
            setPadding(pad, pad, pad, pad)
        }

        val headerRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(requireContext()).apply {
            text = template.name
            textSize = 16f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        headerRow.addView(TextView(requireContext()).apply {
            text = "Edit"
            textSize = 13f
            setTextColor(Color.parseColor("#45ba4b"))
            val pad = (8 * density).toInt()
            setPadding(pad, pad, 0, pad)
            setOnClickListener { openCreateTemplateDialog(template) }
        })

        val preview = template.entries.take(3).joinToString(" → ") { entryPreview(it) }
            .let { if (template.entries.size > 3) "$it …" else it }

        inner.addView(headerRow)
        inner.addView(TextView(requireContext()).apply {
            text = if (preview.isBlank()) "No exercises yet" else preview
            textSize = 13f
            setTextColor(Color.parseColor("#AAAAAA"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, (4 * density).toInt(), 0, 0) }
        })
        inner.addView(TextView(requireContext()).apply {
            text = if (lastDone != null) "Last done: ${formatLastDone(lastDone)}" else "Never done"
            textSize = 11f
            setTextColor(Color.parseColor("#555555"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, (3 * density).toInt(), 0, 0) }
        })

        card.addView(inner)
        card.setOnClickListener { openViewTemplateDialog(template) }
        templatesContainer.addView(card)
    }

    // ── View Template / Start Workout dialog ─────────────────────────────────

    private fun openViewTemplateDialog(template: WorkoutTemplate) {
        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_view_template, null)

        val titleTv        = dialogView.findViewById<TextView>(R.id.text_view_template_name)
        val contentLl      = dialogView.findViewById<LinearLayout>(R.id.template_content)
        val startBtn       = dialogView.findViewById<View>(R.id.btn_start_workout_dialog)
        val closeBtn       = dialogView.findViewById<TextView>(R.id.btn_close_view_dialog)
        val minimizeBtn    = dialogView.findViewById<TextView>(R.id.btn_minimize_workout_dialog)
        val addExBtn       = dialogView.findViewById<View>(R.id.btn_add_exercise_workout)
        val finishBtn      = dialogView.findViewById<View>(R.id.btn_finish_workout)
        val stopwatchTv    = dialogView.findViewById<TextView>(R.id.text_workout_stopwatch)
        val pauseResumeBtn = dialogView.findViewById<TextView>(R.id.btn_pause_resume_workout)
        val miniBar      = requireActivity().findViewById<android.widget.LinearLayout>(R.id.workout_mini_bar)
        val miniBarName  = requireActivity().findViewById<TextView>(R.id.mini_bar_workout_name)
        val miniBarTime  = requireActivity().findViewById<TextView>(R.id.mini_bar_stopwatch)

        val stopwatchHandler  = android.os.Handler(android.os.Looper.getMainLooper())
        var stopwatchSeconds  = 0L
        var stopwatchRunnable: Runnable? = null

        fun stopStopwatch() {
            stopwatchRunnable?.let { stopwatchHandler.removeCallbacks(it) }
            stopwatchRunnable = null
        }

        titleTv.text = template.name
        buildReadOnlyView(contentLl, template.entries)

        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).create()

        closeBtn.setOnClickListener {
            stopStopwatch()
            activeTimer?.cancel(); activeTimer = null
            dialog.dismiss()
        }

        startBtn.setOnClickListener {
            startBtn.visibility      = View.GONE
            addExBtn.visibility      = View.VISIBLE
            finishBtn.visibility     = View.VISIBLE
            minimizeBtn.visibility   = View.VISIBLE
            stopwatchTv.visibility   = View.VISIBLE
            pauseResumeBtn.visibility = View.VISIBLE

            var isPaused = false

            fun startStopwatch() {
                stopwatchRunnable = object : Runnable {
                    override fun run() {
                        if (!isAdded) return
                        stopwatchSeconds++
                        stopwatchTv.text = formatStopwatch(stopwatchSeconds)
                        if (miniBar.visibility == View.VISIBLE) {
                            miniBarTime.text = formatStopwatch(stopwatchSeconds)
                        }
                        stopwatchHandler.postDelayed(this, 1000)
                    }
                }
                stopwatchHandler.postDelayed(stopwatchRunnable!!, 1000)
            }

            // Start stopwatch
            stopwatchSeconds = 0L
            stopwatchTv.text = formatStopwatch(0L)
            startStopwatch()
            requireActivity().window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            pauseResumeBtn.setOnClickListener {
                if (!isPaused) {
                    isPaused = true
                    stopStopwatch()
                    activeTimer?.cancel()
                    activeTimer = null
                    stopwatchTv.setTextColor(Color.parseColor("#AAAAAA"))
                    pauseResumeBtn.text = "▶  Resume"
                    pauseResumeBtn.setTextColor(Color.parseColor("#45ba4b"))
                } else {
                    isPaused = false
                    stopwatchTv.setTextColor(Color.WHITE)
                    pauseResumeBtn.text = "⏸  Pause"
                    pauseResumeBtn.setTextColor(Color.parseColor("#AAAAAA"))
                    startStopwatch()
                    val tv = activeTimerTv
                    val remaining = breakTimerRemainingMillis
                    if (tv != null && remaining > 0L) {
                        startBreakTimer(remaining, tv, activeProgressBar)
                    }
                }
            }

            minimizeBtn.setOnClickListener {
                miniBarName.text = template.name
                miniBarTime.text = formatStopwatch(stopwatchSeconds)
                miniBar.setOnClickListener { miniBar.visibility = View.GONE; dialog.show() }
                miniBar.visibility = View.VISIBLE
                dialog.hide()
            }

            val workoutEntries: MutableList<MutableMap<String, Any>> =
                template.entries.map { it.toMutableMap() }.toMutableList()
            val originalEntries: List<Map<String, Any>> = template.entries
            val completedSets = mutableSetOf<Int>()

            fun renderWorkout(): Unit =
                buildWorkoutView(contentLl, workoutEntries, completedSets) { renderWorkout() }
            renderWorkout()

            dialog.window?.setLayout(
                (resources.displayMetrics.widthPixels * 0.92).toInt(),
                (resources.displayMetrics.heightPixels * 0.82).toInt()
            )

            addExBtn.setOnClickListener {
                withExercises {
                    showExercisePickerDialog { selectedNames ->
                        selectedNames.forEach { name ->
                            workoutEntries.add(
                                if (categoryFor(name) == "cardio") newCardioEntry(name)
                                else newStrengthEntry(name))
                            workoutEntries.add(mutableMapOf(
                                "type" to "break", "durationMinutes" to 2))
                        }
                        activeTimer?.cancel(); activeTimer = null
                        completedSets.clear()
                        renderWorkout()
                    }
                }
            }

            finishBtn.setOnClickListener {
                stopStopwatch()
                val calories = computeCalories(completedSets, workoutEntries)
                saveFinishedWorkout(template.id, template.name, stopwatchSeconds, calories, workoutEntries, completedSets)
                showWorkoutCompletePopup(calories, stopwatchSeconds) {
                    if (!hasChanges(originalEntries, workoutEntries)) {
                        dialog.dismiss()
                    } else {
                        showSaveOptionsDialog(template, originalEntries, workoutEntries) {
                            dialog.dismiss()
                        }
                    }
                }
            }
        }

        dialog.setOnDismissListener {
            stopStopwatch()
            activeTimer?.cancel(); activeTimer = null
            requireActivity().window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            miniBar.visibility = View.GONE
        }

        dialog.show()
        dialog.window?.setBackgroundDrawable(
            ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog_rounded))
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun buildReadOnlyView(contentLayout: LinearLayout, entries: List<Map<String, Any>>) {
        contentLayout.removeAllViews()
        val density = resources.displayMetrics.density
        val indent  = (16 * density).toInt()

        var currentGroupName = ""
        var setNumber = 0

        entries.forEach { entry ->
            when (entry["type"]) {
                "exercise" -> {
                    val name = entry["exerciseName"] as? String ?: ""
                    if (name != currentGroupName) {
                        currentGroupName = name
                        setNumber = 1
                        contentLayout.addView(TextView(requireContext()).apply {
                            text = name
                            textSize = 14f
                            setTextColor(Color.WHITE)
                            setTypeface(typeface, Typeface.BOLD)
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { setMargins(0, (14 * density).toInt(), 0, (4 * density).toInt()) }
                        })
                    } else {
                        setNumber++
                    }
                    val setLabel = buildString {
                        if (isCardioEntry(entry)) {
                            val metricsType = cardioMetricsFor(name)
                            val timeStr = formatValue(entry["time"])
                            if (metricsType == "distance_time") {
                                val distStr = formatValue(entry["distance"])
                                append("Set $setNumber  •  ${distStr} km  ·  ${timeStr} min")
                            } else {
                                val rStr = formatValue(entry["reps"])
                                append("Set $setNumber  •  ${rStr} reps  ·  ${timeStr} min")
                            }
                        } else {
                            val weight = entry["weight"]?.toString()?.toDoubleOrNull() ?: 0.0
                            val wStr = if (weight == 0.0 && isBodyweightExercise(name)) "bw"
                                       else "${formatValue(entry["weight"])}kg"
                            val rStr = formatValue(entry["reps"])
                            append("Set $setNumber  •  $wStr × ${rStr} reps")
                        }
                    }
                    contentLayout.addView(TextView(requireContext()).apply {
                        text = setLabel
                        textSize = 13f
                        setTextColor(Color.parseColor("#CCCCCC"))
                        setPadding(indent, (4 * density).toInt(), 0, (4 * density).toInt())
                    })
                }
                "break" -> {
                    val durInt = parseDuration(entry["durationMinutes"])
                    contentLayout.addView(TextView(requireContext()).apply {
                        text = "Break  •  ${formatTime(durInt * 60L)}"
                        textSize = 12f
                        setTextColor(Color.parseColor("#888888"))
                        setPadding(indent, (3 * density).toInt(), 0, (3 * density).toInt())
                    })
                }
            }
        }
    }

    private fun buildWorkoutView(
        contentLayout: LinearLayout,
        entries: MutableList<MutableMap<String, Any>>,
        completedSets: MutableSet<Int>,
        rerender: () -> Unit
    ) {
        contentLayout.removeAllViews()
        val ctx     = requireContext()
        val density = resources.displayMetrics.density
        fun dp(n: Int) = (n * density).toInt()

        val breakTimerViews    = mutableMapOf<Int, TextView>()
        val breakProgressViews = mutableMapOf<Int, android.widget.ProgressBar>()

        // Pre-group consecutive same-named exercise entries with their trailing breaks
        // Each group: Triple(exerciseName, setIndices, breakIndices)
        val groups = mutableListOf<Triple<String, MutableList<Int>, MutableList<Int>>>()
        var i = 0
        while (i < entries.size) {
            val entry = entries[i]
            if (entry["type"] == "exercise") {
                val name = entry["exerciseName"] as? String ?: ""
                val existing = groups.lastOrNull()?.takeIf { it.first == name }
                val group = existing ?: Triple(name, mutableListOf<Int>(), mutableListOf<Int>()).also { groups += it }
                group.second += i
                i++
                if (i < entries.size && entries[i]["type"] == "break") {
                    group.third += i
                    i++
                }
            } else {
                i++
            }
        }

        groups.forEach { (groupName, setIndices, breakIndices) ->
            // ── Card container ──────────────────────────────────────────────────
            val card = MaterialCardView(ctx).apply {
                setCardBackgroundColor(Color.parseColor("#2A2A2A"))
                radius        = dp(16).toFloat()
                cardElevation = dp(2).toFloat()
                strokeColor   = Color.parseColor("#3A3A3A")
                strokeWidth   = dp(1)
                layoutParams  = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, dp(12)) }
            }
            val cardContent = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(10))
            }
            card.addView(cardContent)

            // ── Exercise name header ─────────────────────────────────────────────
            cardContent.addView(TextView(ctx).apply {
                text      = groupName
                textSize  = 15f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, dp(10)) }
            })

            // ── Set rows ────────────────────────────────────────────────────────
            setIndices.forEachIndexed { setIdx, entryIdx ->
                val entry      = entries[entryIdx]
                val alreadyDone = entryIdx in completedSets

                val setRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity     = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(0, 0, 0, dp(4)) }
                }

                val isCardio     = isCardioEntry(entry)
                val metricsType  = if (isCardio) cardioMetricsFor(groupName) else ""

                fun makeInputEdit(storeKey: String, isDecimal: Boolean, initValue: String): EditText =
                    EditText(ctx).apply {
                        hint = "0"
                        setHintTextColor(Color.parseColor("#777777"))
                        setTextColor(if (alreadyDone) Color.parseColor("#666666") else Color.WHITE)
                        inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                            if (isDecimal) android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL else 0
                        background = android.graphics.drawable.GradientDrawable().apply {
                            shape        = android.graphics.drawable.GradientDrawable.RECTANGLE
                            setColor(Color.parseColor("#383838"))
                            cornerRadius = dp(8).toFloat()
                        }
                        val p = dp(6); setPadding(p, p, p, p)
                        setText(initValue)
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        isEnabled = !alreadyDone
                        addTextChangedListener(object : TextWatcher {
                            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                            override fun afterTextChanged(s: Editable?) { entries[entryIdx][storeKey] = s?.toString() ?: "" }
                        })
                    }

                // Build the two input EditTexts based on exercise type
                val primaryEdit: EditText
                val primaryLabel: String
                val secondaryEdit: EditText
                val secondaryLabel: String

                if (isCardio && metricsType == "distance_time") {
                    primaryEdit    = makeInputEdit("distance", true,  entry["distance"]?.toString() ?: "")
                    primaryLabel   = "km"
                    secondaryEdit  = makeInputEdit("time",     true,  entry["time"]?.toString()     ?: "")
                    secondaryLabel = "min"
                } else if (isCardio) { // reps_time
                    primaryEdit    = makeInputEdit("reps", false, entry["reps"]?.toString()  ?: "")
                    primaryLabel   = "reps"
                    secondaryEdit  = makeInputEdit("time", true,  entry["time"]?.toString()  ?: "")
                    secondaryLabel = "min"
                } else {
                    primaryEdit    = makeInputEdit("weight", true,  entry["weight"]?.toString() ?: "")
                    primaryLabel   = if (isBodyweightExercise(groupName)) "kg (opt.)" else "kg"
                    secondaryEdit  = makeInputEdit("reps",   false, entry["reps"]?.toString()   ?: "")
                    secondaryLabel = "reps"
                }

                // 1. ☐/✓ checkbox — LEFT side
                val checkbox = TextView(ctx).apply {
                    text      = if (alreadyDone) "✓" else "☐"
                    textSize  = 22f
                    setTextColor(if (alreadyDone) Color.parseColor("#45ba4b") else Color.parseColor("#AAAAAA"))
                    setPadding(0, 0, dp(8), 0)
                    setOnClickListener {
                        if (entryIdx in completedSets) return@setOnClickListener
                        completedSets.add(entryIdx)
                        text = "✓"
                        setTextColor(Color.parseColor("#45ba4b"))
                        primaryEdit.isEnabled = false
                        primaryEdit.setTextColor(Color.parseColor("#666666"))
                        secondaryEdit.isEnabled = false
                        secondaryEdit.setTextColor(Color.parseColor("#666666"))
                        val nextEntry = entries.getOrNull(entryIdx + 1)
                        if (nextEntry != null && nextEntry["type"] == "break") {
                            val durInt = parseDuration(nextEntry["durationMinutes"])
                            breakTimerViews[entryIdx + 1]?.let { tv ->
                                startBreakTimer(durInt * 60L * 1000L, tv, breakProgressViews[entryIdx + 1])
                            }
                        }
                    }
                }
                setRow.addView(checkbox)

                // 2. "Set N" label
                setRow.addView(TextView(ctx).apply {
                    text     = "Set ${setIdx + 1}"
                    textSize = 12f
                    setTextColor(Color.parseColor("#AAAAAA"))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { setMargins(0, 0, dp(8), 0) }
                })

                // 3. Primary input + label
                setRow.addView(primaryEdit)
                setRow.addView(TextView(ctx).apply {
                    text = primaryLabel; textSize = 11f
                    setTextColor(Color.parseColor("#AAAAAA"))
                    setPadding(dp(3), 0, dp(8), 0)
                })

                // 4. Separator: × for strength, · for cardio
                setRow.addView(TextView(ctx).apply {
                    text = if (isCardio) "·" else "×"; textSize = 14f
                    setTextColor(Color.parseColor("#AAAAAA"))
                    val m = dp(4); setPadding(m, 0, m, 0)
                })

                // 5. Secondary input + label
                setRow.addView(secondaryEdit)
                setRow.addView(TextView(ctx).apply {
                    text = secondaryLabel; textSize = 11f
                    setTextColor(Color.parseColor("#AAAAAA"))
                    setPadding(dp(3), 0, dp(6), 0)
                })

                // 6. ✕ remove
                setRow.addView(TextView(ctx).apply {
                    text = "✕"; textSize = 13f
                    setTextColor(Color.parseColor("#F44336"))
                    setOnClickListener {
                        entries.removeAt(entryIdx)
                        if (entryIdx < entries.size && entries[entryIdx]["type"] == "break")
                            entries.removeAt(entryIdx)
                        completedSets.remove(entryIdx)
                        activeTimer?.cancel(); activeTimer = null
                        rerender()
                    }
                })

                cardContent.addView(setRow)

                // Break row: vertical container with centered timer text + green progress bar
                val breakIdx = breakIndices.getOrNull(setIdx)
                if (breakIdx != null) {
                    val breakEntry = entries[breakIdx]
                    val durInt     = parseDuration(breakEntry["durationMinutes"])

                    val breakContainer = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { setMargins(0, dp(4), 0, dp(8)) }
                    }

                    val timerTv = TextView(ctx).apply {
                        text     = "Break  •  ${formatTime(durInt * 60L)}"
                        textSize = 13f
                        gravity  = Gravity.CENTER
                        setTextColor(Color.parseColor("#AAAAAA"))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(4) }
                        setOnClickListener {
                            showBreakEditDialog(durInt) { newMin ->
                                entries[breakIdx]["durationMinutes"] = newMin
                                rerender()
                            }
                        }
                    }

                    val progressBar = android.widget.ProgressBar(
                        ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
                        max      = 1000
                        progress = 0
                        progressTintList = android.content.res.ColorStateList
                            .valueOf(Color.parseColor("#45ba4b"))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, dp(5))
                    }

                    breakContainer.addView(timerTv)
                    breakContainer.addView(progressBar)
                    breakTimerViews[breakIdx]    = timerTv
                    breakProgressViews[breakIdx] = progressBar
                    cardContent.addView(breakContainer)
                }
            }

            // ── "Add Set" at bottom of card ──────────────────────────────────────
            val insertAfter  = breakIndices.lastOrNull() ?: setIndices.lastOrNull() ?: return@forEach
            val capturedName = groupName
            val capturedIsCardio = isCardioEntry(entries[setIndices.first()])
            cardContent.addView(TextView(ctx).apply {
                text     = "+ Add Set"
                textSize = 12f
                setTextColor(Color.parseColor("#45ba4b"))
                setPadding(0, dp(6), 0, dp(2))
                setOnClickListener {
                    entries.add(insertAfter + 1,
                        if (capturedIsCardio) newCardioEntry(capturedName)
                        else newStrengthEntry(capturedName))
                    entries.add(insertAfter + 2, mutableMapOf(
                        "type" to "break", "durationMinutes" to 2))
                    rerender()
                }
            })

            contentLayout.addView(card)
        }
    }

    private fun startBreakTimer(
        totalMillis: Long,
        timerTv: TextView,
        progressBar: android.widget.ProgressBar? = null
    ) {
        activeTimer?.cancel()
        activeProgressBar = progressBar
        activeTimerTv = timerTv
        breakTimerRemainingMillis = totalMillis
        progressBar?.progress = 0
        timerTv.setTextColor(Color.WHITE)

        activeTimer = object : CountDownTimer(totalMillis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                if (!isAdded) { cancel(); return }
                breakTimerRemainingMillis = millisUntilFinished
                timerTv.text = "Break  •  ${formatTime(millisUntilFinished / 1000)}"
                progressBar?.progress = ((1f - millisUntilFinished.toFloat() / totalMillis) * 1000).toInt()
            }
            override fun onFinish() {
                if (!isAdded) return
                breakTimerRemainingMillis = 0L
                activeTimerTv = null
                timerTv.text = "Break  •  Done!"
                timerTv.setTextColor(Color.parseColor("#45ba4b"))
                progressBar?.progress = 1000
                showBreakOverPopup()
            }
        }.start()
    }

    private fun showWorkoutCompletePopup(calories: Int, durationSeconds: Long, onDismiss: () -> Unit) {
        if (!isAdded) { onDismiss(); return }
        val ctx     = requireContext()
        val density = resources.displayMetrics.density
        fun dp(n: Int) = (n * density).toInt()

        val h = durationSeconds / 3600
        val m = (durationSeconds % 3600) / 60
        val s = durationSeconds % 60
        val durationText = when {
            h > 0 -> "${h}h ${m}m ${s}s"
            m > 0 -> "${m}m ${s}s"
            else  -> "${s}s"
        }

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background  = ContextCompat.getDrawable(ctx, R.drawable.bg_dialog_rounded)
            setPadding(dp(28), dp(24), dp(28), dp(24))
            gravity     = Gravity.CENTER
        }

        // Animated trophy emoji
        val trophyTv = TextView(ctx).apply {
            text     = "🏆"
            textSize = 48f
            gravity  = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        root.addView(trophyTv)

        root.addView(TextView(ctx).apply {
            text      = "Well done!"
            textSize  = 20f
            gravity   = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(4) }
        })

        root.addView(TextView(ctx).apply {
            text      = "Workout finished!"
            textSize  = 14f
            gravity   = Gravity.CENTER
            setTextColor(Color.parseColor("#AAAAAA"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18) }
        })

        // Stats row
        val statsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity     = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        if (calories > 0) {
            statsRow.addView(TextView(ctx).apply {
                text      = "🔥 ~$calories kcal"
                textSize  = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#FF7043"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(16) }
            })
        }

        statsRow.addView(TextView(ctx).apply {
            text      = "⏱ $durationText"
            textSize  = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#45ba4b"))
        })

        root.addView(statsRow)

        val popup = AlertDialog.Builder(ctx).setView(root).create()
        popup.show()
        popup.window?.setBackgroundDrawable(
            ContextCompat.getDrawable(ctx, R.drawable.bg_dialog_rounded))
        popup.window?.setLayout(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT)

        // Bouncing trophy animation
        val animX = android.animation.ObjectAnimator.ofFloat(trophyTv, "scaleX", 1f, 1.3f).apply {
            duration    = 500
            repeatCount = android.animation.ObjectAnimator.INFINITE
            repeatMode  = android.animation.ObjectAnimator.REVERSE
            interpolator = android.view.animation.OvershootInterpolator()
        }
        val animY = android.animation.ObjectAnimator.ofFloat(trophyTv, "scaleY", 1f, 1.3f).apply {
            duration    = 500
            repeatCount = android.animation.ObjectAnimator.INFINITE
            repeatMode  = android.animation.ObjectAnimator.REVERSE
            interpolator = android.view.animation.OvershootInterpolator()
        }
        android.animation.AnimatorSet().apply { playTogether(animX, animY); start() }

        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            animX.cancel(); animY.cancel()
            if (popup.isShowing) popup.dismiss()
            onDismiss()
        }, 3000)
    }

    private fun showBreakOverPopup() {
        if (!isAdded) return
        val ctx     = requireContext()
        val density = resources.displayMetrics.density
        fun dp(n: Int) = (n * density).toInt()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background  = ContextCompat.getDrawable(ctx, R.drawable.bg_dialog_rounded)
            setPadding(dp(28), dp(24), dp(28), dp(24))
            gravity     = Gravity.CENTER
        }

        val emojiTv = TextView(ctx).apply {
            text     = "🏋️"
            textSize = 44f
            gravity  = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        val msgTv = TextView(ctx).apply {
            text     = "Break is over!\nLet's get back to the next set!"
            textSize = 14f
            gravity  = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        root.addView(emojiTv)
        root.addView(msgTv)

        val popup = AlertDialog.Builder(ctx).setView(root).create()
        popup.show()
        popup.window?.setBackgroundDrawable(
            ContextCompat.getDrawable(ctx, R.drawable.bg_dialog_rounded))
        popup.window?.setLayout(dp(280), ViewGroup.LayoutParams.WRAP_CONTENT)

        // Bouncing dumbbell animation
        val animX = android.animation.ObjectAnimator.ofFloat(emojiTv, "scaleX", 1f, 1.35f).apply {
            duration    = 420
            repeatCount = android.animation.ObjectAnimator.INFINITE
            repeatMode  = android.animation.ObjectAnimator.REVERSE
            interpolator = android.view.animation.OvershootInterpolator()
        }
        val animY = android.animation.ObjectAnimator.ofFloat(emojiTv, "scaleY", 1f, 1.35f).apply {
            duration    = 420
            repeatCount = android.animation.ObjectAnimator.INFINITE
            repeatMode  = android.animation.ObjectAnimator.REVERSE
            interpolator = android.view.animation.OvershootInterpolator()
        }
        android.animation.AnimatorSet().apply { playTogether(animX, animY); start() }

        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (isAdded && popup.isShowing) {
                animX.cancel(); animY.cancel()
                popup.dismiss()
            }
        }, 3000)
    }

    private fun formatStopwatch(totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    private fun formatTime(totalSeconds: Long): String {
        val m = totalSeconds / 60
        val s = totalSeconds % 60
        return "%d:%02d".format(m, s)
    }

    private fun parseDuration(value: Any?): Int = when (value) {
        is Int  -> value
        is Long -> value.toInt()
        else    -> value?.toString()?.toIntOrNull() ?: 2
    }

    // Returns "cardio" for cardio exercises, or "" for strength.
    private fun categoryFor(exerciseName: String): String =
        allExercises.find { it.first == exerciseName }?.second ?: ""

    private fun isCardioEntry(entry: Map<String, Any>): Boolean =
        entry["category"]?.toString() == "cardio"

    // "distance_time" for locomotion exercises, "reps_time" for in-place cardio.
    private fun cardioMetricsFor(exerciseName: String): String {
        val n = exerciseName.lowercase()
        val distanceBased = listOf("run", "jog", "cycl", "bicycl", "bike", "swim",
            "walk", "row", "hike", "ski", "skat", "elliptical", "treadmill", "stair")
        return if (distanceBased.any { n.contains(it) }) "distance_time" else "reps_time"
    }

    private fun newCardioEntry(name: String): MutableMap<String, Any> {
        val base = mutableMapOf<String, Any>(
            "type" to "exercise", "exerciseName" to name, "category" to "cardio", "time" to "")
        return if (cardioMetricsFor(name) == "distance_time")
            base.also { it["distance"] = "" }
        else
            base.also { it["reps"] = "" }
    }

    private fun newStrengthEntry(name: String): MutableMap<String, Any> =
        mutableMapOf("type" to "exercise", "exerciseName" to name, "category" to "", "weight" to "", "reps" to "")

    private fun isBodyweightExercise(name: String): Boolean {
        val n = name.lowercase()
        return listOf("push", "pull-up", "pullup", "pull up", "chin-up", "chinup", "chin up",
            "dip", "sit-up", "situp", "sit up", "crunch", "plank", "mountain climber",
            "handstand", "nordic", "pistol", "bear crawl", "glute bridge", "hip thrust",
            "step up", "step-up", "l-sit", "muscle-up", "muscle up"
        ).any { n.contains(it) }
    }

    private fun formatLastDone(date: Date): String {
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { time = date }
        val diffDays = ((now.timeInMillis - then.timeInMillis) / 86_400_000L).toInt()
        return when {
            diffDays == 0 -> "Today"
            diffDays == 1 -> "Yesterday"
            diffDays < 7  -> "$diffDays days ago"
            diffDays < 14 -> "Last week"
            diffDays < 30 -> "${diffDays / 7} weeks ago"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        }
    }

    private fun formatValue(value: Any?): String = when (value) {
        is Double -> if (value % 1 == 0.0) value.toInt().toString() else value.toString()
        is Long   -> value.toString()
        is Int    -> value.toString()
        else      -> value?.toString()?.toDoubleOrNull()?.let {
            if (it % 1 == 0.0) it.toInt().toString() else it.toString()
        } ?: (value?.toString() ?: "0")
    }

    // ── Create / Edit Template dialog ─────────────────────────────────────────

    private fun openCreateTemplateDialog(existing: WorkoutTemplate? = null) {
        val currentEntries: MutableList<MutableMap<String, Any>> =
            existing?.entries?.map { it.toMutableMap() }?.toMutableList() ?: mutableListOf()

        val dialogView = LayoutInflater.from(requireContext())
            .inflate(R.layout.dialog_create_template, null)

        val titleText  = dialogView.findViewById<TextView>(R.id.text_dialog_title)
        val saveBtn    = dialogView.findViewById<TextView>(R.id.btn_save_template)
        val nameInput  = dialogView.findViewById<TextInputEditText>(R.id.input_template_name)
        val listLayout = dialogView.findViewById<LinearLayout>(R.id.list_entries)
        val addExBtn   = dialogView.findViewById<View>(R.id.btn_add_exercise)

        if (existing != null) {
            titleText.text = "Edit Template"
            saveBtn.text   = "Update"
            nameInput.setText(existing.name)
        }

        fun renderEntries(): Unit = renderEntriesList(listLayout, currentEntries) { renderEntries() }

        renderEntries()

        val dialog = AlertDialog.Builder(requireContext()).setView(dialogView).create()

        addExBtn.setOnClickListener {
            withExercises {
                showExercisePickerDialog { selectedNames ->
                    selectedNames.forEach { name ->
                        currentEntries.add(
                            if (categoryFor(name) == "cardio") newCardioEntry(name)
                            else newStrengthEntry(name))
                        currentEntries.add(mutableMapOf(
                            "type"            to "break",
                            "durationMinutes" to 2
                        ))
                    }
                    renderEntries()
                }
            }
        }

        saveBtn.setOnClickListener {
            val name = nameInput.text?.toString()?.trim() ?: ""
            if (name.isEmpty()) {
                Toast.makeText(requireContext(), "Enter a template name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            saveTemplate(existing?.id, name, currentEntries)
            dialog.dismiss()
        }

        dialog.show()
        dialog.window?.setBackgroundDrawable(
            ContextCompat.getDrawable(requireContext(), R.drawable.bg_dialog_rounded))
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun renderEntriesList(
        listLayout: LinearLayout,
        entries: MutableList<MutableMap<String, Any>>,
        rerender: () -> Unit
    ) {
        listLayout.removeAllViews()
        val density = resources.displayMetrics.density
        val indent  = (16 * density).toInt()
        val xPad    = (8  * density).toInt()

        var currentGroupName = ""
        var setNumber = 0

        entries.forEachIndexed { index, entry ->
            when (entry["type"]) {
                "exercise" -> {
                    val exerciseName = entry["exerciseName"] as? String ?: ""

                    // Show exercise name header only when group changes
                    if (exerciseName != currentGroupName) {
                        currentGroupName = exerciseName
                        setNumber = 1
                        listLayout.addView(TextView(requireContext()).apply {
                            text = exerciseName
                            textSize = 14f
                            setTextColor(Color.WHITE)
                            setTypeface(typeface, Typeface.BOLD)
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { setMargins(0, (14 * density).toInt(), 0, (4 * density).toInt()) }
                        })
                    } else {
                        setNumber++
                    }

                    // Set row: "Set N" label + inputs + ✕  (indented)
                    val isCardio    = isCardioEntry(entry)
                    val metricsType = if (isCardio) cardioMetricsFor(exerciseName) else ""

                    val setRow = LinearLayout(requireContext()).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = android.view.Gravity.CENTER_VERTICAL
                        setPadding(indent, (4 * density).toInt(), 0, (4 * density).toInt())
                    }

                    setRow.addView(TextView(requireContext()).apply {
                        text = "Set $setNumber"
                        textSize = 12f
                        setTextColor(Color.parseColor("#AAAAAA"))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { setMargins(0, 0, (8 * density).toInt(), 0) }
                    })

                    fun makeEdit(storeKey: String, initVal: String, decimal: Boolean): EditText =
                        EditText(requireContext()).apply {
                            hint = if (isCardio && storeKey == "time") "0" else "0"
                            setHintTextColor(Color.parseColor("#AAAAAA"))
                            setTextColor(Color.WHITE)
                            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                                if (decimal) android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL else 0
                            setBackgroundColor(Color.parseColor("#333333"))
                            val p = (6 * density).toInt(); setPadding(p, p, p, p)
                            setText(initVal)
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                            addTextChangedListener(object : TextWatcher {
                                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                                override fun afterTextChanged(s: Editable?) { entries[index][storeKey] = s?.toString() ?: "" }
                            })
                        }

                    val (primaryEdit, primaryLabel, secondaryEdit, secondaryLabel) = when {
                        isCardio && metricsType == "distance_time" -> listOf(
                            makeEdit("distance", entry["distance"]?.toString() ?: "", true), "km",
                            makeEdit("time",     entry["time"]?.toString()     ?: "", true), "min")
                        isCardio -> listOf(
                            makeEdit("reps", entry["reps"]?.toString() ?: "", false), "reps",
                            makeEdit("time", entry["time"]?.toString() ?: "", true),  "min")
                        else -> listOf(
                            makeEdit("weight", entry["weight"]?.toString() ?: "", true),
                            if (isBodyweightExercise(exerciseName)) "kg (opt.)" else "kg",
                            makeEdit("reps",   entry["reps"]?.toString()   ?: "", false), "reps")
                    }

                    @Suppress("UNCHECKED_CAST")
                    val pEdit = primaryEdit as EditText
                    @Suppress("UNCHECKED_CAST")
                    val sEdit = secondaryEdit as EditText

                    setRow.addView(pEdit)
                    setRow.addView(TextView(requireContext()).apply {
                        text = primaryLabel as String; textSize = 11f
                        setTextColor(Color.parseColor("#AAAAAA"))
                        val m = (6 * density).toInt(); setPadding(m, 0, m, 0)
                    })
                    setRow.addView(TextView(requireContext()).apply {
                        text = if (isCardio) "·" else "×"; textSize = 14f
                        setTextColor(Color.parseColor("#AAAAAA"))
                        val m = (6 * density).toInt(); setPadding(m, 0, m, 0)
                    })
                    setRow.addView(sEdit)
                    setRow.addView(TextView(requireContext()).apply {
                        text = secondaryLabel as String; textSize = 11f
                        setTextColor(Color.parseColor("#AAAAAA"))
                        val m = (6 * density).toInt(); setPadding(m, 0, m, 0)
                    })
                    setRow.addView(TextView(requireContext()).apply {
                        text = "✕"
                        textSize = 13f
                        setTextColor(Color.parseColor("#F44336"))
                        setPadding(xPad, 0, 0, 0)
                        setOnClickListener { entries.removeAt(index); rerender() }
                    })

                    listLayout.addView(setRow)
                }

                "break" -> {
                    val dur = entry["durationMinutes"]
                    val durInt = when (dur) {
                        is Int  -> dur
                        is Long -> dur.toInt()
                        else    -> dur?.toString()?.toIntOrNull() ?: 2
                    }

                    // Break row (indented, smaller)
                    val breakRow = LinearLayout(requireContext()).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = android.view.Gravity.CENTER_VERTICAL
                        setPadding(indent, (4 * density).toInt(), 0, (4 * density).toInt())
                    }
                    breakRow.addView(TextView(requireContext()).apply {
                        text = "Break  •  $durInt min"
                        textSize = 12f
                        setTextColor(Color.parseColor("#888888"))
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        setOnClickListener {
                            showBreakEditDialog(durInt) { newMin ->
                                entries[index]["durationMinutes"] = newMin
                                rerender()
                            }
                        }
                    })
                    breakRow.addView(TextView(requireContext()).apply {
                        text = "✕"
                        textSize = 12f
                        setTextColor(Color.parseColor("#F44336"))
                        setPadding(xPad, 0, 0, 0)
                        setOnClickListener { entries.removeAt(index); rerender() }
                    })
                    listLayout.addView(breakRow)

                    // "Add Set" appears once after the last break of a group
                    val nextEntry = entries.getOrNull(index + 1)
                    val isGroupEnd = nextEntry == null ||
                            (nextEntry["type"] == "exercise" && nextEntry["exerciseName"] != currentGroupName)

                    if (isGroupEnd && currentGroupName.isNotEmpty()) {
                        val capturedName     = currentGroupName
                        val capturedBreak    = index
                        val capturedIsCardio = entries.getOrNull(index - 1)?.let { isCardioEntry(it) } ?: false
                        listLayout.addView(TextView(requireContext()).apply {
                            text = "+ Add Set"
                            textSize = 12f
                            setTextColor(Color.parseColor("#45ba4b"))
                            setPadding(indent, (8 * density).toInt(), 0, (8 * density).toInt())
                            setOnClickListener {
                                entries.add(capturedBreak + 1,
                                    if (capturedIsCardio) newCardioEntry(capturedName)
                                    else newStrengthEntry(capturedName))
                                entries.add(capturedBreak + 2, mutableMapOf(
                                    "type" to "break", "durationMinutes" to 2))
                                rerender()
                            }
                        })
                    }
                }
            }
        }

        // Edge case: last entry is an exercise with no trailing break
        val last = entries.lastOrNull()
        if (last != null && last["type"] == "exercise" && currentGroupName.isNotEmpty()) {
            val capturedName     = currentGroupName
            val capturedIndex    = entries.size - 1
            val capturedIsCardio = isCardioEntry(last)
            listLayout.addView(TextView(requireContext()).apply {
                text = "+ Add Set"
                textSize = 12f
                setTextColor(Color.parseColor("#45ba4b"))
                setPadding(indent, (8 * density).toInt(), 0, (8 * density).toInt())
                setOnClickListener {
                    entries.add(capturedIndex + 1,
                        if (capturedIsCardio) newCardioEntry(capturedName)
                        else newStrengthEntry(capturedName))
                    entries.add(capturedIndex + 2, mutableMapOf(
                        "type" to "break", "durationMinutes" to 2))
                    rerender()
                }
            })
        }
    }

    private fun showBreakEditDialog(currentMinutes: Int, onConfirm: (Int) -> Unit) {
        val density = resources.displayMetrics.density
        val input = EditText(requireContext()).apply {
            setText(currentMinutes.toString())
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#AAAAAA"))
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            val pad = (12 * density).toInt()
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(Color.parseColor("#333333"))
        }
        val breakDialog = AlertDialog.Builder(requireContext())
            .setTitle("Edit Break")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                onConfirm(input.text.toString().toIntOrNull() ?: 2)
            }
            .setNegativeButton("Cancel", null)
            .create()
        breakDialog.show()
    }

    // ── Firestore ─────────────────────────────────────────────────────────────

    private fun computeCalories(completedSets: Set<Int>, workoutEntries: List<Map<String, Any>>): Int {
        var calories = 0.0
        completedSets.forEach { idx ->
            val entry = workoutEntries.getOrNull(idx) ?: return@forEach
            if (entry["type"] == "exercise") {
                if (isCardioEntry(entry)) {
                    val timeMins = entry["time"]?.toString()?.toDoubleOrNull() ?: 0.0
                    calories += timeMins * 8.0
                } else {
                    val additionalWeight = entry["weight"]?.toString()?.toDoubleOrNull() ?: 0.0
                    val reps = entry["reps"]?.toString()?.toIntOrNull() ?: 0
                    val exerciseName = entry["exerciseName"]?.toString() ?: ""
                    val effectiveWeight = if (isBodyweightExercise(exerciseName))
                        userBodyWeightKg + additionalWeight
                    else
                        additionalWeight
                    calories += effectiveWeight * reps * 0.02
                }
            }
        }
        return Math.round(calories).toInt()
    }

    private fun saveFinishedWorkout(
        templateId: String,
        templateName: String,
        durationSeconds: Long,
        caloriesBurned: Int,
        workoutEntries: List<Map<String, Any>>,
        completedSets: Set<Int>
    ) {
        val uid = uid ?: return
        db.collection("users").document(uid)
            .collection("finishedWorkouts")
            .add(hashMapOf(
                "templateId"      to templateId,
                "templateName"    to templateName,
                "durationSeconds" to durationSeconds,
                "caloriesBurned"  to caloriesBurned,
                "timestamp"       to com.google.firebase.Timestamp.now(),
                "exercises"       to buildExercisesPayload(workoutEntries, completedSets)
            ))
    }

    private fun buildExercisesPayload(
        entries: List<Map<String, Any>>,
        completedSets: Set<Int>
    ): List<Map<String, Any>> {
        // Per-exercise set counter — same name across breaks still increments the same counter
        val setCounterMap = mutableMapOf<String, Int>()
        // Ordered map to preserve workout sequence of exercises
        val exerciseMap = linkedMapOf<String, MutableList<Map<String, Any>>>()
        val exerciseMeta = mutableMapOf<String, Pair<Boolean, String>>() // name -> (isCardio, metricsType)

        entries.forEachIndexed { idx, entry ->
            if (entry["type"] != "exercise") return@forEachIndexed
            val name = entry["exerciseName"]?.toString() ?: return@forEachIndexed
            val isCardio = entry["category"]?.toString() == "cardio"
            val metricsType = if (isCardio) cardioMetricsFor(name) else ""

            val setNum = (setCounterMap[name] ?: 0) + 1
            setCounterMap[name] = setNum

            val setMap: Map<String, Any> = if (isCardio) {
                val time     = entry["time"]?.toString()?.toDoubleOrNull()     ?: 0.0
                val distance = entry["distance"]?.toString()?.toDoubleOrNull() ?: 0.0
                val reps     = entry["reps"]?.toString()?.toIntOrNull()        ?: 0
                if (metricsType == "distance_time") {
                    hashMapOf("setNumber" to setNum, "time" to time, "distance" to distance, "completed" to (idx in completedSets))
                } else {
                    hashMapOf("setNumber" to setNum, "time" to time, "reps" to reps, "completed" to (idx in completedSets))
                }
            } else {
                val weight = entry["weight"]?.toString()?.toDoubleOrNull() ?: 0.0
                val reps   = entry["reps"]?.toString()?.toIntOrNull()      ?: 0
                hashMapOf("setNumber" to setNum, "weight" to weight, "reps" to reps, "completed" to (idx in completedSets))
            }

            exerciseMap.getOrPut(name) { mutableListOf() }.add(setMap)
            exerciseMeta[name] = isCardio to metricsType
        }

        return exerciseMap.map { (name, sets) ->
            val (isCardio, metricsType) = exerciseMeta[name] ?: (false to "")
            hashMapOf("name" to name, "isCardio" to isCardio, "metricsType" to metricsType, "sets" to sets)
        }
    }

    private fun saveTemplate(
        existingId: String?,
        name: String,
        entries: List<MutableMap<String, Any>>
    ) {
        val uid = uid ?: return
        val col = db.collection("users").document(uid).collection("workoutTemplates")
        val ref = if (existingId != null) col.document(existingId) else col.document()

        val serialized = entries.map { entry ->
            if (entry["type"] == "exercise") {
                entry.toMutableMap().also {
                    if (isCardioEntry(it)) {
                        it["time"]     = it["time"]?.toString()?.toDoubleOrNull()     ?: 0.0
                        if (cardioMetricsFor(it["exerciseName"]?.toString() ?: "") == "distance_time")
                            it["distance"] = it["distance"]?.toString()?.toDoubleOrNull() ?: 0.0
                        else
                            it["reps"]     = it["reps"]?.toString()?.toIntOrNull()       ?: 0
                    } else {
                        it["weight"] = it["weight"].toString().toDoubleOrNull() ?: 0.0
                        it["reps"]   = it["reps"].toString().toIntOrNull()    ?: 0
                    }
                }
            } else entry
        }

        ref.set(hashMapOf(
            "name"      to name,
            "entries"   to serialized,
            "createdAt" to System.currentTimeMillis()
        )).addOnSuccessListener {
            if (!isAdded) return@addOnSuccessListener
            activity?.runOnUiThread { loadTemplates() }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun entryPreview(entry: Map<String, Any>): String = when (entry["type"]) {
        "exercise" -> {
            val n = entry["exerciseName"] as? String ?: ""
            if (isCardioEntry(entry)) {
                if (cardioMetricsFor(n) == "distance_time")
                    "$n ${formatValue(entry["distance"])}km · ${formatValue(entry["time"])}min"
                else
                    "$n ${formatValue(entry["reps"])} reps · ${formatValue(entry["time"])}min"
            } else {
                val weight = entry["weight"]?.toString()?.toDoubleOrNull() ?: 0.0
                val wStr = if (weight == 0.0 && isBodyweightExercise(n)) "bw" else "${formatValue(entry["weight"])}kg"
                "$n $wStr ×${formatValue(entry["reps"])}"
            }
        }
        "break" -> "Break ${parseDuration(entry["durationMinutes"])}min"
        else -> ""
    }

    private fun hasChanges(
        original: List<Map<String, Any>>,
        current: List<MutableMap<String, Any>>
    ): Boolean {
        if (original.size != current.size) return true
        return original.zip(current).any { (o, c) ->
            o["type"] != c["type"] ||
            o["exerciseName"] != c["exerciseName"] ||
            o["durationMinutes"]?.toString() != c["durationMinutes"]?.toString() ||
            if (isCardioEntry(c)) {
                o["time"]?.toString()     != c["time"]?.toString() ||
                o["distance"]?.toString() != c["distance"]?.toString() ||
                o["reps"]?.toString()     != c["reps"]?.toString()
            } else {
                o["weight"]?.toString() != c["weight"]?.toString() ||
                o["reps"]?.toString()   != c["reps"]?.toString()
            }
        }
    }

    private fun showSaveOptionsDialog(
        template: WorkoutTemplate,
        original: List<Map<String, Any>>,
        current: List<MutableMap<String, Any>>,
        onDone: () -> Unit
    ) {
        val ctx = requireContext()
        val dp8  = (8  * resources.displayMetrics.density).toInt()
        val dp12 = (12 * resources.displayMetrics.density).toInt()
        val dp20 = (20 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background  = ContextCompat.getDrawable(ctx, R.drawable.bg_dialog_rounded)
            setPadding(dp20, dp20, dp20, dp20)
        }

        // Title
        root.addView(TextView(ctx).apply {
            text      = "Save changes?"
            textSize  = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.bottomMargin = dp20
            layoutParams = lp
        })

        fun addBtn(label: String, bgColor: Int?, textColor: Int, action: () -> Unit): TextView =
            TextView(ctx).apply {
                text    = label
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(textColor)
                gravity = Gravity.CENTER
                setPadding(dp12, dp12, dp12, dp12)
                background = if (bgColor != null) {
                    android.graphics.drawable.GradientDrawable().apply {
                        shape        = android.graphics.drawable.GradientDrawable.RECTANGLE
                        setColor(bgColor)
                        cornerRadius = 40f * resources.displayMetrics.density
                    }
                } else {
                    android.graphics.drawable.GradientDrawable().apply {
                        shape        = android.graphics.drawable.GradientDrawable.RECTANGLE
                        setColor(Color.TRANSPARENT)
                        setStroke((1.5f * resources.displayMetrics.density).toInt(), Color.parseColor("#555555"))
                        cornerRadius = 40f * resources.displayMetrics.density
                    }
                }
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.bottomMargin = dp8
                layoutParams = lp
                tag = action
            }

        val dialog = AlertDialog.Builder(ctx).setView(root).create()

        root.addView(addBtn("Update Template", Color.parseColor("#45ba4b"), Color.WHITE) {
            saveTemplate(template.id, template.name, current)
            onDone(); dialog.dismiss()
        }.also { tv -> tv.setOnClickListener { (tv.tag as () -> Unit)() } })

        root.addView(addBtn("Update Values", null, Color.parseColor("#45ba4b")) {
            val merged = applyValuesOnly(original, current)
            saveTemplate(template.id, template.name, merged.map { it.toMutableMap() })
            onDone(); dialog.dismiss()
        }.also { tv -> tv.setOnClickListener { (tv.tag as () -> Unit)() } })

        root.addView(addBtn("Keep Original", Color.parseColor("#444444"), Color.parseColor("#CCCCCC")) {
            onDone(); dialog.dismiss()
        }.also { tv -> tv.setOnClickListener { (tv.tag as () -> Unit)() } })

        dialog.show()
        dialog.window?.setBackgroundDrawable(
            ContextCompat.getDrawable(ctx, R.drawable.bg_dialog_rounded))
    }

    private fun applyValuesOnly(
        original: List<Map<String, Any>>,
        current: List<MutableMap<String, Any>>
    ): List<Map<String, Any>> = original.mapIndexed { i, orig ->
        val cur = current.getOrNull(i)
        if (orig["type"] == "exercise" &&
            cur?.get("type") == "exercise" &&
            orig["exerciseName"] == cur["exerciseName"]) {
            orig.toMutableMap().also {
                if (isCardioEntry(cur)) {
                    it["time"] = cur["time"] ?: orig["time"] ?: 0.0
                    if (cardioMetricsFor(cur["exerciseName"]?.toString() ?: "") == "distance_time")
                        it["distance"] = cur["distance"] ?: orig["distance"] ?: 0.0
                    else
                        it["reps"] = cur["reps"] ?: orig["reps"] ?: 0
                } else {
                    it["weight"] = cur["weight"] ?: orig["weight"] ?: 0.0
                    it["reps"]   = cur["reps"]   ?: orig["reps"]   ?: 0
                }
            }
        } else orig
    }
}
