package com.palm.aura.ui.payment.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import androidx.recyclerview.widget.RecyclerView
import com.palm.aura.R
import com.palm.aura.data.Transaction
import com.palm.aura.data.TransactionDetails
import com.palm.aura.data.TransactionStatus
import com.palm.aura.data.TransactionType

class TransactionAdapter(private val transactions: List<TransactionDetails>) :
    RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {

    inner class TransactionViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.transactionTitle)
        val wallet: TextView = view.findViewById(R.id.transactionWallet)
        val amount: TextView = view.findViewById(R.id.transactionAmount)
        val date: TextView = view.findViewById(R.id.transactionDate)
        val indicatorColor: View = view.findViewById(R.id.indicatorColor)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.transaction_item, parent, false)
        return TransactionViewHolder(view)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        val transaction = transactions[position]
        holder.title.text = formatTransactionTitle(transaction)
        holder.wallet.text = transaction.walletNumber
        holder.amount.text = transaction.amount
        holder.date.text = transaction.getFormattedTimestamp()
        val color = if (transaction.transactionStatus == TransactionStatus.SUCCESS) {
            "#66BB6A".toColorInt() // Softer Green
        } else {
            "#FF7043".toColorInt() // Softer Red
        }
        holder.indicatorColor.setBackgroundColor(color)
    }

    private fun formatTransactionTitle(transaction: TransactionDetails): String {
        val type = when (transaction.transactionType) {
            TransactionType.PAYMENT -> "Payment"
            else -> "Registration"
        }

        val status = when (transaction.transactionStatus) {
            TransactionStatus.SUCCESS -> "Successful"
            else -> "Failed"
        }

        return "$type $status"
    }


    override fun getItemCount(): Int = transactions.size
}
