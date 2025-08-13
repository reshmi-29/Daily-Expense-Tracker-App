package com.example.daily_expense_tracker.adapter

import android.app.AlertDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Spinner
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.daily_expense_tracker.R
import com.example.daily_expense_tracker.data.ExpenseDatabase
import com.example.daily_expense_tracker.model.Expense
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ExpenseAdapter(
    private var expenses: MutableList<Expense>,
    private val onDataChanged: () -> Unit  // Callback to notify MainActivity
) : RecyclerView.Adapter<ExpenseAdapter.ExpenseViewHolder>() {

    inner class ExpenseViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvCategory: TextView = view.findViewById(R.id.tvCategory)
        val tvAmount: TextView = view.findViewById(R.id.tvAmount)
        val tvDate: TextView = view.findViewById(R.id.tvDate)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ExpenseViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_expense, parent, false)
        return ExpenseViewHolder(view)
    }

    override fun onBindViewHolder(holder: ExpenseViewHolder, position: Int) {
        val expense = expenses[position]
        holder.tvCategory.text = expense.category
        holder.tvAmount.text = "৳ %.2f".format(expense.amount)
        holder.tvDate.text = expense.date

        // Click on item -> show Edit/Delete dialog
        holder.itemView.setOnClickListener {
            val context = holder.itemView.context
            val options = arrayOf("Edit", "Delete")
            AlertDialog.Builder(context)
                .setTitle("Choose Action")
                .setItems(options) { _, which ->
                    when (which) {
                        0 -> showEditDialog(context, expense)
                        1 -> deleteExpense(context, expense)
                    }
                }
                .show()
        }
    }

    override fun getItemCount(): Int = expenses.size

    private fun showEditDialog(context: Context, expense: Expense) {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_add_expense, null)
        val etAmount = view.findViewById<android.widget.EditText>(R.id.etAmount)
        val etDate = view.findViewById<android.widget.EditText>(R.id.etDate)
        val spCategory = view.findViewById<Spinner>(R.id.spCategory)

        // Pre-fill existing values
        etAmount.setText(expense.amount.toString())
        etDate.setText(expense.date)

        val categories = context.resources.getStringArray(R.array.expense_categories)
        val adapter = android.widget.ArrayAdapter(
            context,
            android.R.layout.simple_spinner_item,
            categories
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spCategory.adapter = adapter
        spCategory.setSelection(categories.indexOf(expense.category))

        etDate.setOnClickListener {
            val calendar = java.util.Calendar.getInstance()
            val year = calendar.get(java.util.Calendar.YEAR)
            val month = calendar.get(java.util.Calendar.MONTH)
            val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)

            android.app.DatePickerDialog(context, { _, y, m, d ->
                etDate.setText("%02d/%02d/%04d".format(d, m + 1, y))
            }, year, month, day).show()
        }

        AlertDialog.Builder(context)
            .setTitle("Edit Expense")
            .setView(view)
            .setPositiveButton("Update") { _, _ ->
                val newAmount = etAmount.text.toString().toDoubleOrNull() ?: 0.0
                val newCategory = spCategory.selectedItem.toString()
                val newDate = etDate.text.toString()

                expense.amount = newAmount
                expense.category = newCategory
                expense.date = newDate

                CoroutineScope(Dispatchers.IO).launch {
                    ExpenseDatabase.getDatabase(context).expenseDao().update(expense)
                    // Notify MainActivity to refresh RecyclerView, total, and chart
                    (context as? Runnable)?.run { onDataChanged() } ?: onDataChanged()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteExpense(context: Context, expense: Expense) {
        AlertDialog.Builder(context)
            .setTitle("Delete Expense")
            .setMessage("Are you sure you want to delete this expense?")
            .setPositiveButton("Yes") { _, _ ->
                CoroutineScope(Dispatchers.IO).launch {
                    ExpenseDatabase.getDatabase(context).expenseDao().delete(expense)
                    // Remove from list and notify
                    val index = expenses.indexOf(expense)
                    if (index >= 0) {
                        expenses.removeAt(index)
                    }
                    // Notify UI via callback
                    (context as? Runnable)?.run { onDataChanged() } ?: onDataChanged()
                }
            }
            .setNegativeButton("No", null)
            .show()
    }

    // Optional: Update the list from MainActivity after DB change
    fun updateList(newExpenses: List<Expense>) {
        expenses.clear()
        expenses.addAll(newExpenses)
        notifyDataSetChanged()
    }
}
