package com.palm.aura.ui.payment

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.Navigation
import com.airbnb.lottie.LottieAnimationView
import com.palm.aura.R
import com.palm.aura.data.Palm
import com.palm.aura.data.PaymentDetails
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import androidx.navigation.findNavController

class PaymentLoadingFragment : Fragment() {

    companion object {
        const val ARG_AMOUNT = "payment_amount"
        const val ARG_CURRENCY = "payment_currency"
        const val ARG_PALM = "payment_palm"

        private const val DEFAULT_AMOUNT = "0.00"
        private const val DEFAULT_CURRENCY = "USD"
        private const val TAG = "PaymentLoadingFragment"
    }

    private lateinit var loadingAnimation: LottieAnimationView
    private lateinit var loadingText: TextView
    private lateinit var amountValue: TextView
    private lateinit var dateValue: TextView
    private lateinit var paymentDetails: PaymentDetails

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: Fragment created")
        initializeArguments()
    }

    private fun initializeArguments() {
        val args = arguments ?: throw IllegalArgumentException("PaymentLoadingFragment requires arguments.")
        val amount = args.getString(ARG_AMOUNT, DEFAULT_AMOUNT)
        val currency = args.getString(ARG_CURRENCY, DEFAULT_CURRENCY)
        val palm = args.getSerializable(ARG_PALM) as? Palm
            ?: throw IllegalArgumentException("Palm object is required.")

        paymentDetails = PaymentDetails.Companion.create(amount, currency, palm, null, null)
        Log.d(TAG, "initializeArguments: Loaded arguments - Amount: $amount, Currency: $currency")
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        Log.d(TAG, "onCreateView: Inflating layout")
        val view = inflater.inflate(R.layout.fragment_payment_loading, container, false)
        setupUI(view)
        return view
    }

    private fun setupUI(view: View) {
        loadingAnimation = view.findViewById(R.id.loading_animation)
        loadingText = view.findViewById(R.id.loading_text)
        amountValue = view.findViewById(R.id.amount_value)
        dateValue = view.findViewById(R.id.date_value)

        loadingAnimation.setAnimation(R.raw.payment_processing_animation)
        loadingAnimation.playAnimation()
        Log.d(TAG, "setupUI: Animation started")
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d(TAG, "onViewCreated: Setting up transaction details and starting process")
        showTransactionDetails()
        startPaymentProcess()
    }

    private fun showTransactionDetails() {
        val formattedAmount = "${paymentDetails.getCurrency()} ${paymentDetails.getAmount()}"
        amountValue.text = formattedAmount

        val formattedDate = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date())
        dateValue.text = formattedDate

        Log.d(TAG, "showTransactionDetails: Displayed Amount: $formattedAmount, Date: $formattedDate")
    }

    private fun startPaymentProcess() {
        Log.d(TAG, "startPaymentProcess: Beginning simulated payment steps")
        executor.execute {
            updateLoadingText(R.string.verifying_payment)
            Log.d(TAG, "startPaymentProcess: Verifying payment...")
            Thread.sleep(1500)

            updateLoadingText(R.string.authorizing_transaction)
            Log.d(TAG, "startPaymentProcess: Authorizing transaction...")
            Thread.sleep(1500)

            val paymentSuccess = processPayment(paymentDetails)
            Log.d(TAG, "startPaymentProcess: Payment processing result: ${if (paymentSuccess) "Success" else "Failure"}")
            Thread.sleep(500)

            mainHandler.post {
                if (paymentSuccess) {
                    navigateToSuccessScreen()
                } else {
                    navigateToFailureScreen()
                }
            }
        }
    }

    private fun updateLoadingText(stringResId: Int) {
        mainHandler.post {
            loadingText.setText(stringResId)
            Log.d(TAG, "updateLoadingText: Updated loading text to: ${getString(stringResId)}")
        }
    }

    private fun processPayment(details: PaymentDetails): Boolean {
        // Simulate payment processing logic (to be replaced with actual logic)
        Log.d(TAG, "processPayment: Simulating payment processing for ${details.getAmount()} ${details.getCurrency()}")
        return details.getPalm().palmType == 1
    }

    private fun navigateToSuccessScreen() {
        val bundle = Bundle().apply {
            putString(ARG_AMOUNT, paymentDetails.getAmount().toString())
            putString(ARG_CURRENCY, paymentDetails.getCurrency().toString())
            putString("transactionId", generateTransactionId())
        }
        Log.d(TAG, "navigateToSuccessScreen: Navigating to success screen with transactionId: ${bundle.getString("transactionId")}")
        requireView().findNavController()
            .navigate(R.id.action_paymentLoadingFragment_to_paymentSuccessFragment, bundle)
    }

    private fun navigateToFailureScreen() {
        Log.d(TAG, "navigateToFailureScreen: Navigating to failure screen")
        requireView().findNavController()
            .navigate(R.id.action_paymentLoadingFragment_to_paymentFailureFragment)
    }

    private fun generateTransactionId(): String {
        val trxId = "TRX${UUID.randomUUID().toString().substring(0, 8).uppercase(Locale.US)}"
        Log.d(TAG, "generateTransactionId: Generated transaction ID: $trxId")
        return trxId
    }
}
