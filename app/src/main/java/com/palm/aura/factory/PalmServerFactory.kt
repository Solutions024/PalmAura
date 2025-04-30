package com.palm.aura.factory

import com.palm.aura.R
import com.palm.aura.ui.payment.PaymentScanFragment
import com.palm.aura.utils.PalmServer

object PalmServerFactory {
    fun fromResources(context: PaymentScanFragment): PalmServer {
        return PalmServer.Companion.Builder(
            context.getString(R.string.PALM_SERVER_COMPANY_ID),
            context.getString(R.string.PALM_SERVER_SN),
            context.getString(R.string.PALM_SERVER_IP),
            context.getString(R.string.PALM_SERVER_PORT),
            context.getString(R.string.PALM_SERVER_HOSTNAME)
        ).build()
    }
}
