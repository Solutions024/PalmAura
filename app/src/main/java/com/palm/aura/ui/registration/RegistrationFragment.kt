package com.palm.aura.ui.registration

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.palm.aura.R
import com.palm.aura.utils.ShimmerBorderCardView

class RegistrationFragment : Fragment() {

    private lateinit var instructionsText: TextView
    private lateinit var scanButton: MaterialButton
    private lateinit var shimmerCardView: ShimmerBorderCardView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_registration, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        instructionsText = view.findViewById(R.id.instructions_text)
        scanButton = view.findViewById(R.id.scan_button)
        shimmerCardView = view.findViewById(R.id.cardView)

        setupScanButton()
    }

    private fun setupScanButton() {
        scanButton.setOnClickListener {
            scanButton.setText(R.string.scanning)
            scanButton.isEnabled = false
            shimmerCardView.startShimmer()

            // TODO: Implement scanning logic here
        }
    }
}
