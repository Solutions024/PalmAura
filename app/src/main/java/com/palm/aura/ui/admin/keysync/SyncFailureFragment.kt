package com.palm.aura.ui.admin.keysync

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.navArgs
import com.airbnb.lottie.LottieDrawable
import com.palm.aura.databinding.FragmentKeySyncFailureBinding

class SyncFailureFragment : Fragment() {
    private var _binding: FragmentKeySyncFailureBinding? = null
    private val binding get() = _binding!!
    private val args: SyncFailureFragmentArgs by navArgs()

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

        // Configure error animation
        binding.resultAnimation.apply {
            repeatCount = LottieDrawable.INFINITE
            playAnimation()
        }

        // Set error details
//        binding.errorMessage.text = args.errorMessage
//        binding.errorTimestamp.text = getFormattedTimestamp()

//        setupClickListeners()
    }

//    private fun getFormattedTimestamp(): String {
//        // Add your timestamp formatting logic here
//        return "Failed at: ${args.errorTimestamp}"
//    }

//    private fun setupClickListeners() {
//        binding.retryButton.setOnClickListener {
//            // Trigger retry logic
//            (activity as? KeySyncActivity)?.viewModel?.retrySync()
//        }
//
//        binding.supportButton.setOnClickListener {
//            openSupportEmail()
//        }
//    }

//    private fun openSupportEmail() {
//        val intent = Intent(Intent.ACTION_SENDTO).apply {
//            data = Uri.parse("mailto:")
//            putExtra(Intent.EXTRA_EMAIL, arrayOf("support@palm.aura"))
//            putExtra(Intent.EXTRA_SUBJECT, "Key Sync Failure - Code ${args.errorCode}")
//            putExtra(Intent.EXTRA_TEXT, """
//                Error Details:
//                Code: ${args.errorCode}
//                Message: ${args.errorMessage}
//                Timestamp: ${args.errorTimestamp}
//            """.trimIndent())
//        }
//        startActivity(Intent.createChooser(intent, "Contact Support"))
//    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.resultAnimation.cancelAnimation()
        _binding = null
    }
}