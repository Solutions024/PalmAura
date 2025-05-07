package com.palm.aura.ui.admin.keysync

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.airbnb.lottie.LottieDrawable
import com.palm.aura.databinding.FragmentKeySyncFailureBinding

class SyncFailureFragment : Fragment() {
    private val args: SyncFailureFragmentArgs by navArgs()
    private var _binding: FragmentKeySyncFailureBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentKeySyncFailureBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.resultAnimation.apply {
            repeatCount = LottieDrawable.INFINITE
            playAnimation()
        }
        binding.errorMessage.text = args.errorMessage
        binding.errorTimestamp.text = getFormattedTimestamp()

        setupClickListeners()
    }

    private fun getFormattedTimestamp(): String {
        return "Failed at: ${args.errorTimestamp}"
    }

    private fun setupClickListeners() {
        binding.retryButton.setOnClickListener {
            findNavController().navigate(
                SyncFailureFragmentDirections.actionSyncFailureFragmentToKeySyncFragment()
            )
        }

        binding.homeButton.setOnClickListener {
            findNavController().navigate(
                SyncFailureFragmentDirections.actionSyncFailureFragmentToHomeFragment()
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.resultAnimation.cancelAnimation()
        _binding = null
    }
}