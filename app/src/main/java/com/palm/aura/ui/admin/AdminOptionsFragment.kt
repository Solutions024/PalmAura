package com.palm.aura.ui.admin

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.palm.aura.R

class AdminOptionsFragment : Fragment() {

    private lateinit var keySyncButton: MaterialButton
    private lateinit var changeLanguageButton: MaterialButton
    private lateinit var changePasswordButton: MaterialButton

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        Log.d(TAG, "onCreateView called!")
        return inflater.inflate(R.layout.fragment_admin_options, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        keySyncButton = view.findViewById(R.id.key_sync_button)
        changeLanguageButton = view.findViewById(R.id.change_language_button)
        changePasswordButton = view.findViewById(R.id.change_password_button)

        setupClickListeners()
    }

    private fun setupClickListeners() {
        keySyncButton.setOnClickListener {
            handleKeySync()
        }

        changeLanguageButton.setOnClickListener {
            handleChangeLanguage()
        }

        changePasswordButton.setOnClickListener {
            handleChangePassword()
        }
    }

    private fun handleKeySync() {
        Log.d(TAG, "Key Sync option selected")
        findNavController().navigate(
            AdminOptionsFragmentDirections.actionAdminOptionsFragmentToKeySyncFragment()
        )
    }

    private fun handleChangeLanguage() {
        // TODO: Replace with real implementation
        showToast("Change Language selected")
        Log.d(TAG, "Change Language option selected")
    }

    private fun handleChangePassword() {
        // TODO: Replace with real implementation
        showToast("Change Password selected")
        Log.d(TAG, "Change Password option selected")
    }

    private fun showToast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val TAG = "AdminOptionsFragment"
    }
}
