package com.palm.aura.factory

import android.content.Context
import androidx.fragment.app.Fragment
import com.palm.aura.R
import com.palm.aura.utils.MwServer

object MwServerFactory {
    fun fromResources(context: Context): MwServer {
        return MwServer.Companion.Builder(
            serverIp = context.getString(R.string.SERVER_IP),
            restPort = context.getString(R.string.REST_PORT),
            wsPort = context.getString(R.string.WS_PORT),
            restProtocol = context.getString(R.string.REST_PROTOCOL),
            wsProtocol = context.getString(R.string.WS_PROTOCOL)
        ).build()
    }
}
