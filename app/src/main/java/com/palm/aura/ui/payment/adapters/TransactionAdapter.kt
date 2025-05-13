package com.palm.aura.ui.payment.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.palm.aura.R
import com.palm.aura.data.TransactionDetails
import com.palm.aura.data.TransactionStatus
import com.palm.aura.data.TransactionType
import com.palm.aura.databinding.TransactionItemBinding

class TransactionAdapter(
    private val transactions: List<TransactionDetails>
) : RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {

    inner class TransactionViewHolder(private val binding: TransactionItemBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(transaction: TransactionDetails) {
            binding.transactionTitle.text = formatTransactionTitle(transaction)
            binding.transactionWallet.text = transaction.walletNumber
            binding.transactionAmount.text = transaction.getFormattedAmount()
            binding.transactionDate.text = transaction.getFormattedTimestamp()

            val colorRes = if (transaction.transactionStatus == TransactionStatus.SUCCESS) {
                R.color.transaction_success
            } else {
                R.color.transaction_failed
            }

            binding.indicatorColor.setBackgroundColor(
                ContextCompat.getColor(binding.root.context, colorRes)
            )
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = TransactionItemBinding.inflate(inflater, parent, false)
        return TransactionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        holder.bind(transactions[position])
    }

    override fun getItemCount(): Int = transactions.size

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
}
