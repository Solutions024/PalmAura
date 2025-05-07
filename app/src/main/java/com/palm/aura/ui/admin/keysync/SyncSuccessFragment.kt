package com.palm.aura.ui.admin.keysync

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.addCallback
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.palm.aura.databinding.FragmentKeySyncSuccessBinding

class SyncSuccessFragment : Fragment() {

    private val args: SyncSuccessFragmentArgs by navArgs()
    private var _binding: FragmentKeySyncSuccessBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentKeySyncSuccessBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            findNavController().navigate(
                SyncSuccessFragmentDirections.actionSyncSuccessFragmentToHomeFragment()
            )
        }

        // Start success animation
        binding.resultAnimation.apply {
            setAnimation(com.palm.aura.R.raw.success_animation)
            speed = 1.2f
            playAnimation()
        }

        // Now properly access the arguments
        binding.detailSyncedCount.text = args.syncedKeysCount.toString()
        binding.detailLastSync.text = args.lastSyncTimestamp

        setupClickListeners()
    }

    private fun setupClickListeners() {
        binding.actionButton.setOnClickListener {
            findNavController().navigate(
                SyncSuccessFragmentDirections.actionSyncSuccessFragmentToHomeFragment()
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.resultAnimation.cancelAnimation()
        _binding = null
    }
}


