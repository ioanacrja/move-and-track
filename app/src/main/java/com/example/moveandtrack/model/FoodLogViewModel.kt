package com.example.moveandtrack.ui.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.example.moveandtrack.data.model.DayLog
import com.example.moveandtrack.data.repository.FoodLogRepository
import com.google.firebase.Timestamp

class FoodLogViewModel : ViewModel() {

    private val repository = FoodLogRepository()

    private val _dayLog = MutableLiveData<DayLog?>()
    val dayLog: LiveData<DayLog?> = _dayLog

    fun loadDayLog(date: Timestamp) {
        repository.getDayLog(date) {
            _dayLog.value = it
        }
    }

    fun saveDayLog(dayLog: DayLog) {
        repository.saveDayLog(dayLog) {
            // optional: notify success/failure
        }
    }
}