package com.example.moveandtrack.data.repository

import com.example.moveandtrack.data.model.DayLog
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class FoodLogRepository {

    private val db = FirebaseFirestore.getInstance()
    private val uid = FirebaseAuth.getInstance().currentUser?.uid

    fun saveDayLog(dayLog: DayLog, onComplete: (Boolean) -> Unit) {
        if (uid == null) {
            onComplete(false)
            return
        }

        val docId = dayLog.date.toDate().toString().substring(0,10) // "yyyy-MM-dd"
        db.collection("users").document(uid)
            .collection("foodLogs")
            .document(docId)
            .set(dayLog)
            .addOnSuccessListener { onComplete(true) }
            .addOnFailureListener { onComplete(false) }
    }

    fun getDayLog(date: Timestamp, onResult: (DayLog?) -> Unit) {
        if (uid == null) {
            onResult(null)
            return
        }

        val docId = date.toDate().toString().substring(0,10)
        db.collection("users").document(uid)
            .collection("foodLogs")
            .document(docId)
            .get()
            .addOnSuccessListener { snapshot ->
                val dayLog = snapshot.toObject(DayLog::class.java)
                onResult(dayLog)
            }
            .addOnFailureListener { onResult(null) }
    }
}