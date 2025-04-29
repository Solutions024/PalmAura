package com.palm.aura.utils

/**
 * Represents a palm biometric server configuration with connection details.
 */
class PalmServer private constructor(
    val serverCompanyId: String,
    val serverSn: String,
    val serverIp: String,
    val serverPort: String,
    val serverHostname: String
) {
    companion object {
        /**
         * Builder for PalmServer instances.
         */
        class Builder(
            private val serverCompanyId: String,
            private val serverSn: String,
            serverIp: String,
            private val serverPort: String,
            private val serverHostname: String
        ) {
            private val serverIp: String = requireNotNull(serverIp) { "Server IP cannot be null" }

            fun build(): PalmServer {
                return PalmServer(serverCompanyId, serverSn, serverIp, serverPort, serverHostname)
            }
        }
    }

    /**
     * Get the server's display name, preferring hostname if available.
     */
    val displayName: String
        get() = if (serverHostname.isNotEmpty()) serverHostname else serverIp

    /**
     * Get the complete server URL (ip:port).
     */
    val serverUrl: String
        get() = "$serverIp:$serverPort"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PalmServer) return false

        return serverCompanyId == other.serverCompanyId &&
                serverSn == other.serverSn &&
                serverIp == other.serverIp &&
                serverPort == other.serverPort &&
                serverHostname == other.serverHostname
    }

    override fun hashCode(): Int {
        return listOf(serverCompanyId, serverSn, serverIp, serverPort, serverHostname).hashCode()
    }

    override fun toString(): String {
        return "PalmServer(companyId='$serverCompanyId', sn='$serverSn', ip='$serverIp', port='$serverPort', hostname='$serverHostname')"
    }
}
