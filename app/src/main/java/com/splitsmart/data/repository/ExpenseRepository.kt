package com.splitsmart.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.splitsmart.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.util.Log
import com.splitsmart.data.remote.ApiClient
import com.splitsmart.data.remote.ApiService
import com.splitsmart.data.remote.SyncRequest

class ExpenseRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("splitzoo_expense", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        private const val KEY_EXPENSES   = "expenses"
        private const val KEY_GROUPS     = "groups"
        private const val KEY_MEMBERS    = "members"
        private const val KEY_SETTLEMENTS = "settlements"
    }

    private val apiService by lazy { ApiClient.retrofit.create(ApiService::class.java) }

    fun pullFromCloud(onComplete: () -> Unit = {}) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val res = apiService.pullSync()
                if (res.isSuccessful && res.body() != null) {
                    val body = res.body()!!
                    if (body.expenses.isNotEmpty()) {
                        prefs.edit().putString(KEY_EXPENSES, gson.toJson(body.expenses)).apply()
                    }
                    if (body.members.isNotEmpty()) {
                        prefs.edit().putString(KEY_MEMBERS, gson.toJson(body.members)).apply()
                    }
                    Log.d("SplitZooSync", "Pulled from cloud successfully!")
                }
            } catch (e: Exception) {
                Log.e("SplitZooSync", "Cloud pull failed: ${e.message}")
            } finally {
                CoroutineScope(Dispatchers.Main).launch { onComplete() }
            }
        }
    }

    private fun pushToCloud() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val req = SyncRequest(getAllExpenses(), getAllMembers())
                val res = apiService.pushSync(req)
                if (res.isSuccessful) {
                    Log.d("SplitZooSync", "Pushed to cloud successfully!")
                }
            } catch (e: Exception) {
                Log.e("SplitZooSync", "Cloud push failed: ${e.message}")
            }
        }
    }

    // ── EXPENSES ──────────────────────────────────────────────

    fun getAllExpenses(): MutableList<Expense> {
        val json = prefs.getString(KEY_EXPENSES, "[]") ?: "[]"
        val type = object : TypeToken<MutableList<Expense>>() {}.type
        return try { gson.fromJson(json, type) ?: mutableListOf() }
        catch (e: Exception) { mutableListOf() }
    }

    fun getExpensesForGroup(groupId: String): List<Expense> =
        getAllExpenses().filter { it.id.startsWith(groupId) }

    /** Add new expense — validates and prevents duplicate IDs */
    fun addExpense(expense: Expense): Result<Expense> {
        // Validate
        val validationError = validateExpense(expense)
        if (validationError != null) return Result.failure(Exception(validationError))

        val list = getAllExpenses()
        // Prevent exact duplicate
        if (list.any { it.id == expense.id }) {
            return Result.failure(Exception("Duplicate expense ID"))
        }
        list.add(0, expense)   // newest first
        saveExpenses(list)
        return Result.success(expense)
    }

    /** Update existing expense — recalculates balances implicitly */
    fun updateExpense(updated: Expense): Result<Expense> {
        val validationError = validateExpense(updated)
        if (validationError != null) return Result.failure(Exception(validationError))

        val list = getAllExpenses()
        val idx = list.indexOfFirst { it.id == updated.id }
        if (idx == -1) return Result.failure(Exception("Expense not found"))
        list[idx] = updated
        saveExpenses(list)
        return Result.success(updated)
    }

    /** Delete expense — balances auto-recalculate on next fetch */
    fun deleteExpense(expenseId: String): Boolean {
        val list = getAllExpenses()
        val removed = list.removeAll { it.id == expenseId }
        if (removed) saveExpenses(list)
        return removed
    }

    fun getExpenseById(id: String): Expense? = getAllExpenses().find { it.id == id }

    private fun saveExpenses(list: List<Expense>) {
        prefs.edit().putString(KEY_EXPENSES, gson.toJson(list)).apply()
        pushToCloud()
    }

    private fun validateExpense(expense: Expense): String? {
        if (expense.description.isBlank())  return "Description cannot be empty"
        if (expense.totalAmount <= 0)       return "Amount must be greater than 0"
        if (expense.paidById.isBlank())     return "Payer must be selected"
        if (expense.splits.isEmpty())       return "At least one participant required"
        // Validate splits via calculator
        return SplitCalculator.validate(expense.totalAmount, expense.splitType, expense.splits)
    }

    // ── MEMBERS ───────────────────────────────────────────────

    fun getAllMembers(): MutableList<GroupMember> {
        val json = prefs.getString(KEY_MEMBERS, "[]") ?: "[]"
        val type = object : TypeToken<MutableList<GroupMember>>() {}.type
        return try { gson.fromJson(json, type) ?: mutableListOf() }
        catch (e: Exception) { mutableListOf() }
    }

    fun addMember(member: GroupMember): Boolean {
        val list = getAllMembers()
        if (list.any { it.id == member.id || it.name.equals(member.name, ignoreCase = true) }) return false
        list.add(member)
        prefs.edit().putString(KEY_MEMBERS, gson.toJson(list)).apply()
        pushToCloud()
        return true
    }

    fun updateMember(updated: GroupMember): Boolean {
        val list = getAllMembers()
        val idx = list.indexOfFirst { it.id == updated.id }
        if (idx == -1) return false
        list[idx] = updated
        prefs.edit().putString(KEY_MEMBERS, gson.toJson(list)).apply()
        pushToCloud()
        return true
    }

    fun deactivateMember(memberId: String): Boolean {
        val list = getAllMembers()
        val idx = list.indexOfFirst { it.id == memberId }
        if (idx == -1) return false
        list[idx] = list[idx].copy(isActive = false)
        prefs.edit().putString(KEY_MEMBERS, gson.toJson(list)).apply()
        pushToCloud()
        return true
    }

    fun seedDefaultMembers() {
        if (getAllMembers().isNotEmpty()) return
        val defaults = listOf(
            GroupMember("m1", "Rahul",  "👦"),
            GroupMember("m2", "Priya",  "👧"),
            GroupMember("m3", "Amit",   "🧑"),
            GroupMember("m4", "Sneha",  "👩"),
            GroupMember("m5", "You",    "😊")
        )
        defaults.forEach { addMember(it) }
    }

    // ── SETTLEMENTS ───────────────────────────────────────────

    fun getAllSettlements(): MutableList<Settlement> {
        val json = prefs.getString(KEY_SETTLEMENTS, "[]") ?: "[]"
        val type = object : TypeToken<MutableList<Settlement>>() {}.type
        return try { gson.fromJson(json, type) ?: mutableListOf() }
        catch (e: Exception) { mutableListOf() }
    }

    fun addSettlement(settlement: Settlement): Boolean {
        if (settlement.amount <= 0) return false
        val list = getAllSettlements()
        list.add(0, settlement)
        prefs.edit().putString(KEY_SETTLEMENTS, gson.toJson(list)).apply()
        // Also add as an expense so balances update
        val settlementExpense = Expense(
            id = "STL_${settlement.id}",
            description = "Settlement: ${settlement.fromName} → ${settlement.toName}",
            totalAmount = settlement.amount,
            paidById = settlement.fromId,
            paidByName = settlement.fromName,
            splitType = SplitType.EQUAL,
            splits = listOf(
                SplitShare(settlement.toId, settlement.toName,
                    value = settlement.amount, owedAmount = settlement.amount)
            ),
            dateMillis = settlement.dateMillis,
            notes = settlement.note,
            isSettlement = true
        )
        addExpense(settlementExpense)
        return true
    }

    // ── BALANCE QUERIES ───────────────────────────────────────

    fun getBalanceEntries(): List<BalanceEntry> {
        val expenses = getAllExpenses()
        val members  = getAllMembers()
        return SplitCalculator.computeBalanceEntries(expenses, members)
    }

    fun getMemberNetBalances(): Map<String, Double> {
        val expenses = getAllExpenses()
        val members  = getAllMembers()
        return SplitCalculator.memberNetBalances(expenses, members)
    }

    fun getTotalGroupSpend(): Double = getAllExpenses()
        .filter { !it.isSettlement }
        .sumOf { it.totalAmount }

    fun getExpensesByCategory(): Map<ExpenseCategory, Double> {
        return getAllExpenses()
            .filter { !it.isSettlement }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.totalAmount } }
    }

    fun clearAll() {
        prefs.edit()
            .remove(KEY_EXPENSES)
            .remove(KEY_SETTLEMENTS)
            .apply()
    }
}
