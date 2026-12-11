package com.splitsmart.ui.expense

import android.graphics.Color
import android.view.*
import android.widget.PopupMenu
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.splitsmart.R
import com.splitsmart.data.model.Expense
import com.splitsmart.databinding.ItemExpenseBinding

class ExpenseListAdapter(
    private val onEdit:   (Expense) -> Unit,
    private val onDelete: (Expense) -> Unit
) : ListAdapter<Expense, ExpenseListAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Expense>() {
            override fun areItemsTheSame(a: Expense, b: Expense) = a.id == b.id
            override fun areContentsTheSame(a: Expense, b: Expense) = a == b
        }
    }

    inner class VH(val binding: ItemExpenseBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemExpenseBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val expense = getItem(position)
        val b = holder.binding

        // Category emoji + color strip
        b.tvCategoryEmoji.text = expense.category.emoji
        b.tvDescription.text   = expense.description
        b.tvDate.text          = expense.formattedDateShort()
        b.tvPaidBy.text        = "Paid by ${expense.paidByName}"
        b.tvAmount.text        = expense.formattedAmount()
        b.tvSplitType.text     = expense.splitType.label

        // Settlement badge
        if (expense.isSettlement) {
            b.tvSettlementBadge.visibility = View.VISIBLE
            b.tvSplitType.visibility = View.GONE
        } else {
            b.tvSettlementBadge.visibility = View.GONE
            b.tvSplitType.visibility = View.VISIBLE
        }

        // Category color strip
        val stripColor = when (expense.category) {
            com.splitsmart.data.model.ExpenseCategory.FOOD          -> "#1BAB74"
            com.splitsmart.data.model.ExpenseCategory.TRAVEL        -> "#3B82F6"
            com.splitsmart.data.model.ExpenseCategory.RENT          -> "#534AB7"
            com.splitsmart.data.model.ExpenseCategory.UTILITIES     -> "#F4A22D"
            com.splitsmart.data.model.ExpenseCategory.ENTERTAINMENT -> "#E63946"
            com.splitsmart.data.model.ExpenseCategory.SHOPPING      -> "#EC4899"
            com.splitsmart.data.model.ExpenseCategory.HEALTH        -> "#10B981"
            com.splitsmart.data.model.ExpenseCategory.EDUCATION     -> "#8B5CF6"
            com.splitsmart.data.model.ExpenseCategory.OTHER         -> "#8592A3"
        }
        b.colorStrip.setBackgroundColor(Color.parseColor(stripColor))

        // Splits preview
        val splitsPreview = expense.splits.take(3).joinToString("  ") {
            "${it.memberName.split(" ").first()}: ${expense.currency.symbol}${"%.0f".format(it.owedAmount)}"
        }
        val more = if (expense.splits.size > 3) " +${expense.splits.size - 3} more" else ""
        b.tvSplitsPreview.text = splitsPreview + more

        // Tags
        if (expense.tags.isNotEmpty()) {
            b.tvTags.visibility = View.VISIBLE
            b.tvTags.text = expense.tags.joinToString("  ") { "#$it" }
        } else {
            b.tvTags.visibility = View.GONE
        }

        // Notes
        if (expense.notes.isNotEmpty()) {
            b.tvNotes.visibility = View.VISIBLE
            b.tvNotes.text = "📝 ${expense.notes}"
        } else {
            b.tvNotes.visibility = View.GONE
        }

        // Long press menu
        b.root.setOnLongClickListener {
            if (!expense.isSettlement) {
                val popup = PopupMenu(it.context, it)
                popup.menu.add(0, 0, 0, "✏️ Edit")
                popup.menu.add(0, 1, 1, "🗑️ Delete")
                popup.setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        0 -> onEdit(expense)
                        1 -> onDelete(expense)
                    }
                    true
                }
                popup.show()
            }
            true
        }

        b.btnMore.setOnClickListener { btn ->
            if (!expense.isSettlement) {
                val popup = PopupMenu(btn.context, btn)
                popup.menu.add(0, 0, 0, "✏️ Edit")
                popup.menu.add(0, 1, 1, "🗑️ Delete")
                popup.setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        0 -> onEdit(expense)
                        1 -> onDelete(expense)
                    }
                    true
                }
                popup.show()
            }
        }
    }
}
