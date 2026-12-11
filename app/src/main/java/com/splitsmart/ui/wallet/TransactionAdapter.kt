package com.splitsmart.ui.wallet

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.splitsmart.data.model.PaymentMethod
import com.splitsmart.data.model.Transaction
import com.splitsmart.data.model.TransactionType
import com.splitsmart.databinding.ItemTransactionBinding

class TransactionAdapter : ListAdapter<Transaction, TransactionAdapter.VH>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Transaction>() {
            override fun areItemsTheSame(a: Transaction, b: Transaction) = a.id == b.id
            override fun areContentsTheSame(a: Transaction, b: Transaction) = a == b
        }
    }

    inner class VH(val binding: ItemTransactionBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val tx = getItem(position)
        val b  = holder.binding

        val isCredit = tx.type == TransactionType.CR
        b.tvTxIcon.text = when {
            isCredit              -> "⬇️"
            tx.method == PaymentMethod.QR -> "📷"
            else                  -> "⬆️"
        }

        val iconBg = when {
            isCredit -> "#E3F9EF"
            tx.method == PaymentMethod.QR -> "#FEF3DC"
            else     -> "#EFF6FF"
        }
        b.tvTxIcon.setBackgroundColor(Color.parseColor(iconBg))

        b.tvTxName.text = tx.description
        b.tvTxTime.text = tx.timestamp
        b.tvTxMethod.text = tx.method.name

        val methodBg = when (tx.method) {
            PaymentMethod.QR              -> "#FEF3DC" to "#A16207"
            PaymentMethod.UPI, PaymentMethod.GPAY,
            PaymentMethod.PHONEPE, PaymentMethod.PAYTM,
            PaymentMethod.BHIM            -> "#EFF6FF" to "#3B82F6"
            else                          -> "#E3F9EF" to "#0D7A52"
        }
        b.tvTxMethod.setBackgroundColor(Color.parseColor(methodBg.first))
        b.tvTxMethod.setTextColor(Color.parseColor(methodBg.second))

        val amtText  = "${if (isCredit) "+" else "-"}₹${"%.2f".format(tx.amount)}"
        val amtColor = if (isCredit) "#1BAB74" else "#E63946"
        b.tvTxAmount.text = amtText
        b.tvTxAmount.setTextColor(Color.parseColor(amtColor))

        if (tx.upiId.isNotEmpty()) {
            b.tvTxUpi.visibility = android.view.View.VISIBLE
            b.tvTxUpi.text = "• ${tx.upiId}"
        } else {
            b.tvTxUpi.visibility = android.view.View.GONE
        }
    }
}
