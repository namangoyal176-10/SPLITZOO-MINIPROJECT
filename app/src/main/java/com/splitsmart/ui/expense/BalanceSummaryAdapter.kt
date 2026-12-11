package com.splitsmart.ui.expense

import android.view.*
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.splitsmart.data.model.BalanceEntry
import com.splitsmart.databinding.ItemBalanceBinding

class BalanceSummaryAdapter(
    private val onSettle: (BalanceEntry) -> Unit
) : ListAdapter<BalanceEntry, BalanceSummaryAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<BalanceEntry>() {
            override fun areItemsTheSame(a: BalanceEntry, b: BalanceEntry) =
                a.fromId == b.fromId && a.toId == b.toId
            override fun areContentsTheSame(a: BalanceEntry, b: BalanceEntry) = a == b
        }
    }

    inner class VH(val binding: ItemBalanceBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemBalanceBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val entry = getItem(position)
        val b = holder.binding

        b.tvBalanceText.text   = "${entry.fromName} owes ${entry.toName}"
        b.tvBalanceAmount.text = "₹${"%.2f".format(entry.amount)}"
        b.tvBalanceArrow.text  = "${entry.fromName} → ${entry.toName}"

        b.btnSettle.setOnClickListener { onSettle(entry) }
    }
}
