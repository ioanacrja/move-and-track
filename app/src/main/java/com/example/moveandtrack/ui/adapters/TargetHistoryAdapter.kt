package com.example.moveandtrack.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.moveandtrack.R
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

data class TargetHistoryEntry(
    val date: Timestamp,
    val weight: Double,
    val goalType: String,
    val activityLevel: String,
    val weightLifting: Boolean
)

class TargetHistoryAdapter(
    private val entries: List<TargetHistoryEntry>
) : RecyclerView.Adapter<TargetHistoryAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val date: TextView = view.findViewById(R.id.text_target_date)
        val weight: TextView = view.findViewById(R.id.text_target_weight)
        val goal: TextView = view.findViewById(R.id.text_target_goal)
        val activity: TextView = view.findViewById(R.id.text_target_activity)
        val weightLifting: TextView = view.findViewById(R.id.text_target_weightlifting)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_target_history, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val entry = entries[position]
        holder.date.text = dateFormat.format(entry.date.toDate())
        holder.weight.text = "${entry.weight} kg"
        holder.goal.text = entry.goalType
        holder.activity.text = entry.activityLevel
        holder.weightLifting.text = if (entry.weightLifting) "Yes" else "No"
    }

    override fun getItemCount() = entries.size
}
