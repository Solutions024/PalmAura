package com.palm.aura.ui.registration

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.palm.aura.databinding.FragmentRegistrationSuccessBinding
import com.palm.aura.repository.TransactionDetailsHistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject


class RegistrationSuccessFragment : Fragment() {
    @Inject lateinit var transactionDetailsHistoryRepository: TransactionDetailsHistoryRepository

    private var _binding: FragmentRegistrationSuccessBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegistrationSuccessBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.continueButton.setOnClickListener {
            navigate(
                RegistrationSuccessFragmentDirections.actionRegistrationSuccessToHome()
            )
        }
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
