package com.palm.aura.ui.payment

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.palm.aura.R
import com.palm.aura.data.TransactionStatus
import com.palm.aura.data.toEntity
import com.palm.aura.repository.PalmRepository
import com.palm.aura.repository.TransactionDetailsHistoryRepository
import com.palm.aura.repository.TransactionDetailsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class PaymentLoadingFragment : Fragment() {

    @Inject
    lateinit var palmRepository: PalmRepository

    @Inject
    lateinit var transactionDetailsRepository: TransactionDetailsRepository

    @Inject
    lateinit var transactionDetailsHistoryRepository: TransactionDetailsHistoryRepository

    private lateinit var loadingAnimation: LottieAnimationView
    private lateinit var loadingText: TextView
    private lateinit var amountValue: TextView
    private lateinit var dateValue: TextView

    private var paymentJob: Job? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    companion object {
        private const val TAG = "PaymentLoadingFragment"
        private const val ANIMATION_FILE_NAME = "payment_processing_animation.json"
        private const val ANIMATION_SPEED = 1.5f
        private const val VERIFICATION_DELAY_MS = 1500L
        private const val AUTHORIZATION_DELAY_MS = 1500L
        private const val PROCESSING_DELAY_MS = 500L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "Fragment created")
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_payment_loading, container, false).also {
            Log.d(TAG, "Layout inflated")
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupViews(view)
        showTransactionDetails()
        startPaymentProcess()
    }

    private fun setupViews(view: View) {
        loadingAnimation = view.findViewById(R.id.loading_animation)
        loadingText = view.findViewById(R.id.loading_text)
        amountValue = view.findViewById(R.id.amount_value)
        dateValue = view.findViewById(R.id.date_value)

        configureLottieAnimation()
    }

    private fun configureLottieAnimation() {
        with(loadingAnimation) {
            setAnimation(R.raw.payment_processing_animation)
            repeatCount = LottieDrawable.INFINITE
            speed = ANIMATION_SPEED
            enableMergePathsForKitKatAndAbove(true)
            playAnimation()
        }
        Log.d(TAG, "Lottie animation configured and started")
    }

    private fun showTransactionDetails() {
        amountValue.text = transactionDetailsRepository.getTransaction()?.getFormattedAmount() ?: "None"
        dateValue.text = transactionDetailsRepository.getTransaction()?.getFormattedTimestamp() ?: "None"
        Log.d(TAG, "Transaction details displayed")
    }

    private fun startPaymentProcess() {
        paymentJob = coroutineScope.launch {
            updateLoadingState(R.string.verifying_payment)
            delay(VERIFICATION_DELAY_MS)

            updateLoadingState(R.string.authorizing_transaction)
            delay(AUTHORIZATION_DELAY_MS)

            val paymentSuccess = processPayment()
            delay(PROCESSING_DELAY_MS)

            navigateToResultScreen(paymentSuccess)
        }
    }

    private fun updateLoadingState(stringResId: Int) {
        loadingText.setText(stringResId)
        Log.d(TAG, "Loading text updated to: ${getString(stringResId)}")
    }

    private fun processPayment(): Boolean {
        // Simulated payment processing
        transactionDetailsRepository.getTransaction()?.transactionId = generateTransactionId()
        return (palmRepository.getPalm()?.palmType?:0) == 1
    }

    private suspend fun navigateToResultScreen(success: Boolean) {
        if (success) {
            transactionDetailsRepository.getTransaction()?.transactionStatus = TransactionStatus.SUCCESS
            findNavController().navigate(
                PaymentLoadingFragmentDirections.actionPaymentLoadingFragmentToPaymentSuccessFragment()
            )
        } else {
            transactionDetailsRepository.getTransaction()?.transactionStatus = TransactionStatus.FAILURE
            findNavController().navigate(
                PaymentLoadingFragmentDirections.actionPaymentLoadingFragmentToPaymentFailureFragment()
            )
        }

        transactionDetailsRepository.getTransaction()?.let {
            transactionDetailsHistoryRepository.addToHistory(
                it.toEntity()
            )
        }

        Log.d(TAG, "Navigated to ${if (success) "success" else "failure"} screen")
    }

    private fun generateTransactionId(): String {
        return "TRX${UUID.randomUUID().toString().take(8).uppercase(Locale.US)}".also {
            Log.d(TAG, "Generated transaction ID: $it")
        }
    }

    override fun onDestroyView() {
        paymentJob?.cancel()
        loadingAnimation.cancelAnimation()
        loadingAnimation.clearAnimation()
        super.onDestroyView()
        Log.d(TAG, "View destroyed and resources cleaned up")
    }
}