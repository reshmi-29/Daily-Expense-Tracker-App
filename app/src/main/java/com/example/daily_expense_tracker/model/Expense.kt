package com.example.daily_expense_tracker.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    var amount: Double,
    var category: String,
    var date: String
)
