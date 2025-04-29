package com.palm.aura.ui.admin

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.palm.aura.R

class AdminFragment : Fragment() {

    private lateinit var passwordInput: EditText
    private lateinit var submitButton: MaterialButton
    private lateinit var errorMessage: TextView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        Log.d(TAG, "onCreateView called")
        return inflater.inflate(R.layout.fragment_admin, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        passwordInput = view.findViewById(R.id.admin_password_input)
        submitButton = view.findViewById(R.id.admin_submit_button)
        errorMessage = view.findViewById(R.id.error_message)

        submitButton.setOnClickListener {
            handlePasswordSubmission()
        }
    }

    private fun handlePasswordSubmission() {
        val password = passwordInput.text.toString().trim()

        when {
            password.isEmpty() -> showError(getString(R.string.error_password_empty))
            verifyAdminPassword(password) -> {
                errorMessage.visibility = View.GONE
                Log.d(TAG, "Access granted. Navigating to AdminOptionsFragment.")
                findNavController().navigate(R.id.action_adminFragment_to_adminOptionsFragment)
            }
            else -> showError(getString(R.string.error_password_incorrect))
        }
    }

    private fun showError(message: String) {
        errorMessage.text = message
        errorMessage.visibility = View.VISIBLE
    }

    private fun verifyAdminPassword(password: String): Boolean {
        // TODO: Replace with secure authentication mechanism (e.g., encrypted check or API call)
        return password == "admin123"
    }

    companion object {
        private const val TAG = "AdminFragment"
    }
}
