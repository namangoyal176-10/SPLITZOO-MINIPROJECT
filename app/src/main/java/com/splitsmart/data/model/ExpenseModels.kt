package com.splitsmart.data.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlin.math.abs
import kotlin.math.roundToInt

// ─────────────────────────────────────────────
//  ENUMS
// ─────────────────────────────────────────────

enum class SplitType(val label: String) {
    EQUAL("Equal"),
    UNEQUAL("Unequal"),
    PERCENTAGE("Percentage"),
    SHARES("Shares")
}

enum class ExpenseCategory(val label: String, val emoji: String) {
    FOOD("Food", "🍔"),
    TRAVEL("Travel", "✈️"),
    RENT("Rent", "🏠"),
    UTILITIES("Utilities", "💡"),
    ENTERTAINMENT("Entertainment", "🎬"),
    SHOPPING("Shopping", "🛍️"),
    HEALTH("Health", "💊"),
    EDUCATION("Education", "📚"),
    OTHER("Other", "📌")
}

enum class Currency(val symbol: String, val code: String) {
    INR("₹", "INR"),
    USD("$", "USD"),
    EUR("€", "EUR"),
    GBP("£", "GBP"),
    AED("د.إ", "AED")
}

// ─────────────────────────────────────────────
//  MEMBER / PARTICIPANT
// ─────────────────────────────────────────────

@Parcelize
data class GroupMember(
    val id: String,
    val name: String,
    val avatarEmoji: String = "👤",
    val isActive: Boolean = true
) : Parcelable

// ─────────────────────────────────────────────
//  SPLIT SHARE — one participant's portion
// ─────────────────────────────────────────────

@Parcelize
data class SplitShare(
    val memberId: String,
    val memberName: String,
    // For UNEQUAL: exact amount; PERCENTAGE: percent value; SHARES: number of shares
    val value: Double = 0.0,
    // Resolved rupee amount (always filled after calculation)
    val owedAmount: Double = 0.0
) : Parcelable

// ─────────────────────────────────────────────
//  EXPENSE
// ─────────────────────────────────────────────

@Parcelize
data class Expense(
    val id: String = java.util.UUID.randomUUID().toString(),
    val description: String,
    val totalAmount: Double,
    val currency: Currency = Currency.INR,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val paidById: String,
    val paidByName: String,
    val splitType: SplitType = SplitType.EQUAL,
    val splits: List<SplitShare> = emptyList(),
    val dateMillis: Long = System.currentTimeMillis(),
    val notes: String = "",
    val tags: List<String> = emptyList(),
    val receiptUri: String = "",
    val isSettlement: Boolean = false
) : Parcelable {

    // Formatted date string
    fun formattedDate(): String {
        val sdf = java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(dateMillis))
    }

    fun formattedDateShort(): String {
        val sdf = java.text.SimpleDateFormat("dd MMM", java.util.Locale.getDefault())
        return sdf.format(java.util.Date(dateMillis))
    }

    fun formattedAmount(): String = "${currency.symbol}${"%.2f".format(totalAmount)}"
}

// ─────────────────────────────────────────────
//  BALANCE ENTRY — net owed between two users
// ─────────────────────────────────────────────

data class BalanceEntry(
    val fromId: String,
    val fromName: String,
    val toId: String,
    val toName: String,
    val amount: Double        // always positive; direction = from → to
)

// ─────────────────────────────────────────────
//  GROUP
// ─────────────────────────────────────────────

@Parcelize
data class ExpenseGroup(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val members: List<GroupMember> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) : Parcelable

// ─────────────────────────────────────────────
//  SETTLEMENT
// ─────────────────────────────────────────────

@Parcelize
data class Settlement(
    val id: String = java.util.UUID.randomUUID().toString(),
    val fromId: String,
    val fromName: String,
    val toId: String,
    val toName: String,
    val amount: Double,
    val dateMillis: Long = System.currentTimeMillis(),
    val note: String = ""
) : Parcelable

// ─────────────────────────────────────────────
//  SPLIT CALCULATOR  (pure logic, no Android deps)
// ─────────────────────────────────────────────

object SplitCalculator {

    /**
     * Given an expense, produce a list of SplitShare with owedAmount filled.
     * Handles rounding: remainder goes to first non-payer or first participant.
     */
    fun calculate(
        totalAmount: Double,
        paidById: String,
        splitType: SplitType,
        participants: List<SplitShare>
    ): List<SplitShare> {
        if (participants.isEmpty()) return emptyList()

        val result = when (splitType) {
            SplitType.EQUAL -> equalSplit(totalAmount, participants)
            SplitType.UNEQUAL -> unequalSplit(totalAmount, participants)
            SplitType.PERCENTAGE -> percentageSplit(totalAmount, participants)
            SplitType.SHARES -> sharesSplit(totalAmount, participants)
        }

        // Rounding fix: adjust last person to absorb any penny difference
        val sumCalculated = result.sumOf { it.owedAmount }
        val diff = roundToPaise(totalAmount - sumCalculated)
        if (diff != 0.0 && result.isNotEmpty()) {
            val last = result.last()
            return result.dropLast(1) + last.copy(owedAmount = roundToPaise(last.owedAmount + diff))
        }
        return result
    }

    private fun equalSplit(total: Double, participants: List<SplitShare>): List<SplitShare> {
        val each = roundToPaise(total / participants.size)
        return participants.map { it.copy(owedAmount = each) }
    }

    private fun unequalSplit(total: Double, participants: List<SplitShare>): List<SplitShare> {
        // value = exact amount for each participant
        return participants.map { it.copy(owedAmount = roundToPaise(it.value)) }
    }

    private fun percentageSplit(total: Double, participants: List<SplitShare>): List<SplitShare> {
        return participants.map {
            it.copy(owedAmount = roundToPaise(total * it.value / 100.0))
        }
    }

    private fun sharesSplit(total: Double, participants: List<SplitShare>): List<SplitShare> {
        val totalShares = participants.sumOf { it.value }
        if (totalShares == 0.0) return equalSplit(total, participants)
        return participants.map {
            it.copy(owedAmount = roundToPaise(total * it.value / totalShares))
        }
    }

    /** Validate splits before saving */
    fun validate(
        total: Double,
        splitType: SplitType,
        participants: List<SplitShare>
    ): String? {
        if (total <= 0) return "Amount must be greater than 0"
        if (participants.isEmpty()) return "Add at least one participant"

        return when (splitType) {
            SplitType.UNEQUAL -> {
                val sum = participants.sumOf { it.value }
                val diff = abs(sum - total)
                if (diff > 0.01) "Unequal amounts (${String.format("%.2f", sum)}) must equal total (${String.format("%.2f", total)})"
                else null
            }
            SplitType.PERCENTAGE -> {
                val sum = participants.sumOf { it.value }
                val diff = abs(sum - 100.0)
                if (diff > 0.01) "Percentages (${String.format("%.1f", sum)}%) must add up to 100%"
                else null
            }
            SplitType.SHARES -> {
                val sum = participants.sumOf { it.value }
                if (sum <= 0) "Total shares must be greater than 0"
                else null
            }
            SplitType.EQUAL -> null
        }
    }

    /** Compute net balances from a list of expenses.
     *  Returns map: (fromId to toId) → net amount owed */
    fun computeNetBalances(expenses: List<Expense>): Map<Pair<String, String>, Double> {
        // Raw ledger: debt[A][B] = A owes B
        val debt = mutableMapOf<String, MutableMap<String, Double>>()

        for (expense in expenses) {
            val payerId = expense.paidById
            for (split in expense.splits) {
                val participantId = split.memberId
                if (participantId == payerId) continue  // payer doesn't owe themselves
                val owed = split.owedAmount
                // participantId owes payerId
                val from = participantId
                val to   = payerId
                debt.getOrPut(from) { mutableMapOf() }
                    .merge(to, owed) { a, b -> a + b }
            }
        }

        // Simplify: cancel mutual debts
        val simplified = mutableMapOf<Pair<String, String>, Double>()
        val ids = debt.keys.toMutableSet()
        debt.values.forEach { ids.addAll(it.keys) }

        for (a in ids) {
            for (b in ids) {
                if (a >= b) continue
                val aOwesB = debt[a]?.get(b) ?: 0.0
                val bOwesA = debt[b]?.get(a) ?: 0.0
                val net = roundToPaise(aOwesB - bOwesA)
                when {
                    net > 0  -> simplified[Pair(a, b)] = net  // a still owes b
                    net < 0  -> simplified[Pair(b, a)] = -net // b owes a
                }
            }
        }
        return simplified
    }

    /** Produce human-readable balance list */
    fun computeBalanceEntries(
        expenses: List<Expense>,
        members: List<GroupMember>
    ): List<BalanceEntry> {
        val memberMap = members.associateBy { it.id }
        val netBalances = computeNetBalances(expenses)
        return netBalances.mapNotNull { (pair, amount) ->
            if (amount < 0.01) return@mapNotNull null
            val from = memberMap[pair.first] ?: return@mapNotNull null
            val to   = memberMap[pair.second] ?: return@mapNotNull null
            BalanceEntry(from.id, from.name, to.id, to.name, amount)
        }.sortedByDescending { it.amount }
    }

    /** Per-member net balance: positive = is owed money, negative = owes money */
    fun memberNetBalances(
        expenses: List<Expense>,
        members: List<GroupMember>
    ): Map<String, Double> {
        val result = members.associate { it.id to 0.0 }.toMutableMap()
        for (expense in expenses) {
            for (split in expense.splits) {
                val participantId = split.memberId
                val payerId = expense.paidById
                if (participantId == payerId) continue
                val amt = split.owedAmount
                result[payerId] = (result[payerId] ?: 0.0) + amt     // payer gets +
                result[participantId] = (result[participantId] ?: 0.0) - amt  // participant gets -
            }
        }
        return result.mapValues { roundToPaise(it.value) }
    }

    private fun roundToPaise(value: Double): Double =
        (value * 100.0).roundToInt() / 100.0
}
