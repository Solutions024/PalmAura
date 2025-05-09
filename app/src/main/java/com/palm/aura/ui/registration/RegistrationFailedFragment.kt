package com.palm.aura.ui.registration

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.palm.aura.databinding.FragmentRegistrationFailureBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.getValue


class RegistrationFailedFragment : Fragment() {

    private var _binding: FragmentRegistrationFailureBinding? = null
    private val binding get() = _binding!!
    private val args: RegistrationFailedFragmentArgs by navArgs()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegistrationFailureBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.homeButton.setOnClickListener {
            navigate(
                RegistrationFailedFragmentDirections.actionRegistrationFailureToHome()
            )
        }

        binding.retryButton.setOnClickListener {
            navigate(
                RegistrationFailedFragmentDirections.actionRegistrationFailureToTryAgain()
            )
        }

        binding.errorMessage.text = args.errorMessage
    }

    private fun navigate(direction: androidx.navigation.NavDirections) {
        lifecycleScope.launch(Dispatchers.Main) {
            findNavController().navigate(direction)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
