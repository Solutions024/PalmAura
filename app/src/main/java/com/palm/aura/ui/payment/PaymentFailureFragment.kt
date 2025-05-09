package com.palm.aura.ui.payment

import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.airbnb.lottie.LottieDrawable
import com.palm.aura.R
import com.palm.aura.databinding.FragmentPaymentFailureBinding

class PaymentFailureFragment : Fragment(R.layout.fragment_payment_failure) {

    private val args: PaymentFailureFragmentArgs by navArgs()
    private var _binding: FragmentPaymentFailureBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPaymentFailureBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.errorAnimation.apply {
            repeatCount = LottieDrawable.INFINITE
            playAnimation()
        }
        binding.failureMessage.text = args.failureMessage
        binding.reasonCode.text = args.ReasonCode
        setupClickListeners()
    }

    private fun setupClickListeners() {
        binding.retryButton.setOnClickListener {
            findNavController().navigate(
                PaymentFailureFragmentDirections.actionPaymentFailureFragmentToPaymentFragment()
            )
        }

        binding.homeButton.setOnClickListener {
            findNavController().navigate(
                PaymentFailureFragmentDirections.actionPaymentFailureFragmentToHomeFragment2()
            )
        }
    }

    override fun onDestroyView() {
        binding.errorAnimation.cancelAnimation()
        _binding = null
        super.onDestroyView()
    }
}
