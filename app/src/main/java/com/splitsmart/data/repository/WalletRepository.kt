package com.splitsmart.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.splitsmart.data.model.Transaction

class WalletRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("splitsmart_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        private const val KEY_TRANSACTIONS = "ss_wallet_tx"
        private const val KEY_SCAN_COUNT   = "ss_scans"
        private const val KEY_MY_UPI       = "ss_my_upi"
    }

    fun getTransactions(): MutableList<Transaction> {
        val json = prefs.getString(KEY_TRANSACTIONS, "[]") ?: "[]"
        val type = object : TypeToken<MutableList<Transaction>>() {}.type
        return gson.fromJson(json, type) ?: mutableListOf()
    }

    fun saveTransactions(list: List<Transaction>) {
        prefs.edit().putString(KEY_TRANSACTIONS, gson.toJson(list)).apply()
    }

    fun addTransaction(tx: Transaction) {
        val list = getTransactions()
        list.add(tx)
        saveTransactions(list)
    }

    fun clearTransactions() {
        prefs.edit().remove(KEY_TRANSACTIONS).apply()
    }

    fun getScanCount(): Int = prefs.getInt(KEY_SCAN_COUNT, 0)

    fun incrementScanCount() {
        prefs.edit().putInt(KEY_SCAN_COUNT, getScanCount() + 1).apply()
    }

    fun getMyUpiId(): String = prefs.getString(KEY_MY_UPI, "me@oksbi") ?: "me@oksbi"

    fun saveMyUpiId(upiId: String) {
        prefs.edit().putString(KEY_MY_UPI, upiId).apply()
    }

    fun getBalance(): Double {
        val txList = getTransactions()
        return txList.fold(0.0) { acc, tx ->
            if (tx.type == com.splitsmart.data.model.TransactionType.CR) acc + tx.amount
            else acc - tx.amount
        }
    }

    fun getTotalIn(): Double =
        getTransactions()
            .filter { it.type == com.splitsmart.data.model.TransactionType.CR }
            .sumOf { it.amount }

    fun getTotalOut(): Double =
        getTransactions()
            .filter { it.type == com.splitsmart.data.model.TransactionType.DB }
            .sumOf { it.amount }

    fun getUpiPayCount(): Int =
        getTransactions()
            .count {
                it.method == com.splitsmart.data.model.PaymentMethod.UPI ||
                it.method == com.splitsmart.data.model.PaymentMethod.QR
            }
}
