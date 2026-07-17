package com.example.moveandtrack.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.moveandtrack.R
import com.example.moveandtrack.model.FinishedWorkout
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Locale

class FinishedWorkoutsActivity : AppCompatActivity() {

    private val db  = FirebaseFirestore.getInstance()
    private val uid get() = FirebaseAuth.getInstance().currentUser?.uid

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_finished_workouts)

        findViewById<TextView>(R.id.btn_back).setOnClickListener { finish() }

        loadFinishedWorkouts()
    }

    private fun loadFinishedWorkouts() {
        val uid = uid ?: return
        val listLayout = findViewById<LinearLayout>(R.id.list_finished_workouts)

        db.collection("users").document(uid)
            .collection("finishedWorkouts")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                listLayout.removeAllViews()

                if (snapshot.isEmpty) {
                    listLayout.addView(TextView(this).apply {
                        text      = "No finished workouts yet."
                        textSize  = 15f
                        setTextColor(Color.parseColor("#888888"))
                        gravity   = Gravity.CENTER
                        setPadding(0, 40, 0, 0)
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT)
                    })
                    return@addOnSuccessListener
                }

                val density    = resources.displayMetrics.density
                fun dp(n: Int) = (n * density).toInt()
                val dayFormat  = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
                val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

                fun dayLabel(date: java.util.Date): String {
                    val cal = java.util.Calendar.getInstance()
                    val today     = dayFormat.format(cal.time)
                    cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                    val yesterday = dayFormat.format(cal.time)
                    return when (val d = dayFormat.format(date)) {
                        today     -> "Today"
                        yesterday -> "Yesterday"
                        else      -> d
                    }
                }

                var lastDayLabel = ""

                snapshot.documents.forEach { doc ->
                    val workout = FinishedWorkout(
                        id              = doc.id,
                        templateName    = doc.getString("templateName") ?: "Workout",
                        templateId      = doc.getString("templateId") ?: "",
                        durationSeconds = doc.getLong("durationSeconds") ?: 0L,
                        timestamp       = doc.getTimestamp("timestamp")
                    )
                    val caloriesBurned: Int? = doc.getLong("caloriesBurned")?.toInt()
                        ?: doc.getDouble("caloriesBurned")?.toInt()

                    // Date group header
                    val docDate   = doc.getTimestamp("timestamp")?.toDate()
                    val thisLabel = docDate?.let { dayLabel(it) } ?: "Unknown date"
                    if (thisLabel != lastDayLabel) {
                        lastDayLabel = thisLabel
                        listLayout.addView(TextView(this).apply {
                            text      = thisLabel
                            textSize  = 13f
                            setTypeface(null, Typeface.BOLD)
                            setTextColor(Color.parseColor("#45ba4b"))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { setMargins(0, dp(8), 0, dp(6)) }
                        })
                    }

                    val card = MaterialCardView(this).apply {
                        setCardBackgroundColor(Color.parseColor("#2A2A2A"))
                        radius        = dp(14).toFloat()
                        cardElevation = dp(2).toFloat()
                        strokeColor   = Color.parseColor("#3A3A3A")
                        strokeWidth   = dp(1)
                        layoutParams  = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { setMargins(0, 0, 0, dp(12)) }
                    }

                    val cardContent = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(16), dp(14), dp(16), dp(14))
                    }

                    // Header row: template name + delete button
                    val headerRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity     = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(6) }
                    }
                    headerRow.addView(TextView(this).apply {
                        text      = workout.templateName
                        textSize  = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.WHITE)
                        layoutParams = LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    val docId        = doc.id
                    val capturedCard = card
                    headerRow.addView(TextView(this).apply {
                        text     = "🗑"
                        textSize = 18f
                        setTextColor(Color.parseColor("#F44336"))
                        setPadding(dp(8), 0, 0, 0)
                        setOnClickListener {
                            showDeleteConfirmation(docId, capturedCard, listLayout)
                        }
                    })
                    cardContent.addView(headerRow)

                    // Time row (date is shown in the group header above)
                    val dateText = docDate?.let { timeFormat.format(it) } ?: "Time unavailable"
                    cardContent.addView(TextView(this).apply {
                        text      = dateText
                        textSize  = 13f
                        setTextColor(Color.parseColor("#AAAAAA"))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(4) }
                    })

                    // Bottom row: duration + calories
                    val bottomRow = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity     = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT)
                    }

                    bottomRow.addView(TextView(this).apply {
                        text      = "⏱  ${formatDuration(workout.durationSeconds)}"
                        textSize  = 13f
                        setTextColor(Color.parseColor("#45ba4b"))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(16) }
                    })

                    if (caloriesBurned != null) {
                        bottomRow.addView(TextView(this).apply {
                            text     = "🔥  ~$caloriesBurned kcal"
                            textSize = 13f
                            setTextColor(Color.parseColor("#FF7043"))
                        })
                    }

                    cardContent.addView(bottomRow)

                    card.addView(cardContent)
                    listLayout.addView(card)
                }
            }
    }

    private fun showDeleteConfirmation(
        docId: String,
        card: com.google.android.material.card.MaterialCardView,
        listLayout: LinearLayout
    ) {
        val density = resources.displayMetrics.density
        fun dp(n: Int) = (n * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background  = androidx.core.content.ContextCompat.getDrawable(
                this@FinishedWorkoutsActivity, R.drawable.bg_dialog_rounded)
            setPadding(dp(24), dp(22), dp(24), dp(20))
        }

        root.addView(TextView(this).apply {
            text      = "Delete workout"
            textSize  = 17f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        })

        root.addView(TextView(this).apply {
            text      = "Do you want to delete this workout?"
            textSize  = 14f
            setTextColor(android.graphics.Color.parseColor("#AAAAAA"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(20) }
        })

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity     = Gravity.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val dialog = android.app.AlertDialog.Builder(this).setView(root).create()

        btnRow.addView(TextView(this).apply {
            text      = "No"
            textSize  = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.parseColor("#AAAAAA"))
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener { dialog.dismiss() }
        })

        btnRow.addView(TextView(this).apply {
            text      = "Yes, delete"
            textSize  = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.parseColor("#F44336"))
            setPadding(dp(16), dp(10), 0, dp(10))
            setOnClickListener {
                dialog.dismiss()
                listLayout.removeView(card)          // immediate removal
                val uid = uid ?: return@setOnClickListener
                db.collection("users").document(uid)
                    .collection("finishedWorkouts").document(docId)
                    .delete()
            }
        })

        root.addView(btnRow)
        dialog.show()
        dialog.window?.setBackgroundDrawable(
            androidx.core.content.ContextCompat.getDrawable(
                this, R.drawable.bg_dialog_rounded))
    }

    private fun formatDuration(totalSeconds: Long): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%dh %02dm %02ds".format(h, m, s)
        else if (m > 0) "%dm %02ds".format(m, s)
        else "${s}s"
    }
}
