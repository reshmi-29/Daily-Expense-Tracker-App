package com.example.daily_expense_tracker

import android.os.Bundle
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.daily_expense_tracker.adapter.ExpenseAdapter
import com.example.daily_expense_tracker.data.ExpenseDatabase
import com.example.daily_expense_tracker.model.Expense
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.utils.ColorTemplate
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var barChart: BarChart
    private lateinit var rv: RecyclerView
    private lateinit var tvTotal: TextView
    private lateinit var db: ExpenseDatabase
    private var expenses = mutableListOf<Expense>()
    private lateinit var adapter: ExpenseAdapter

    private val monthLabels = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        barChart = findViewById(R.id.barChart)
        rv = findViewById(R.id.rvExpenses)
        tvTotal = findViewById(R.id.tvTotal)
        val fabAdd: FloatingActionButton = findViewById(R.id.fabAdd)

        rv.layoutManager = LinearLayoutManager(this)
        db = ExpenseDatabase.getDatabase(this)

        adapter = ExpenseAdapter(expenses) {
            loadExpenses() // Callback: refresh after edit/delete
        }
        rv.adapter = adapter

        fabAdd.setOnClickListener { showAddDialog() }
        loadExpenses()
    }

    private fun showAddDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_add_expense, null)

        val etAmount = view.findViewById<EditText>(R.id.etAmount)
        val etDate = view.findViewById<EditText>(R.id.etDate)
        val spCategory = view.findViewById<Spinner>(R.id.spCategory)

        val categories = resources.getStringArray(R.array.expense_categories)
        val spinnerAdapter = android.widget.ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            categories
        )
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spCategory.adapter = spinnerAdapter

        etDate.setOnClickListener {
            val calendar = java.util.Calendar.getInstance()
            val year = calendar.get(java.util.Calendar.YEAR)
            val month = calendar.get(java.util.Calendar.MONTH)
            val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)

            val dpd = android.app.DatePickerDialog(this,
                { _, selectedYear, selectedMonth, selectedDay ->
                    val formatted = "%02d/%02d/%04d".format(
                        selectedDay,
                        selectedMonth + 1,
                        selectedYear
                    )
                    etDate.setText(formatted)
                }, year, month, day
            )
            dpd.show()
        }

        AlertDialog.Builder(this)
            .setTitle("Add Expense")
            .setView(view)
            .setPositiveButton("Add") { _, _ ->
                val amount = etAmount.text.toString().toDoubleOrNull() ?: 0.0
                val category = spCategory.selectedItem.toString()
                val date = etDate.text.toString()

                CoroutineScope(Dispatchers.IO).launch {
                    db.expenseDao().insert(
                        Expense(amount = amount, category = category, date = date)
                    )
                    loadExpenses()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMonthlySummary() {
        CoroutineScope(Dispatchers.IO).launch {
            val allExpenses = db.expenseDao().getAll()
            val monthlyTotals = mutableMapOf<Int, Float>()
            for (i in 1..12) monthlyTotals[i] = 0f

            allExpenses.forEach { expense ->
                try {
                    val month = expense.date.split("/")[1].toInt()
                    monthlyTotals[month] = monthlyTotals[month]!! + expense.amount.toFloat()
                } catch (_: Exception) {}
            }

            val entries = monthlyTotals.map { (month, total) ->
                BarEntry(month.toFloat() - 1, total)
            }

            val dataSet = BarDataSet(entries, "Monthly Expenses")
            dataSet.colors = ColorTemplate.MATERIAL_COLORS.toList()
            dataSet.valueTextSize = 12f

            val barData = BarData(dataSet)

            runOnUiThread {
                barChart.data = barData
                barChart.description.isEnabled = false
                barChart.setFitBars(true)

                val xAxis = barChart.xAxis
                xAxis.valueFormatter = IndexAxisValueFormatter(monthLabels)
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.granularity = 1f
                xAxis.labelCount = monthLabels.size

                barChart.axisRight.isEnabled = false
                barChart.invalidate()
            }
        }
    }

    private fun loadExpenses() {
        CoroutineScope(Dispatchers.IO).launch {
            expenses = db.expenseDao().getAll().toMutableList()
            val total = db.expenseDao().getTotal() ?: 0.0
            runOnUiThread {
                adapter.updateList(expenses)
                tvTotal.text = "Total: ৳ %.2f".format(total)
            }
            showMonthlySummary()
        }
    }
}
