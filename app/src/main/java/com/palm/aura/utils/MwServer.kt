package com.palm.aura.utils

/**
 * Represents a middleware server configuration with connection details.
 */
class MwServer private constructor(
    val serverIp: String,
    val restPort: String,
    val wsPort: String,
    val restProtocol: String,
    val wsProtocol: String
) {

    companion object {
        /**
         * Builder for MwServer instances.
         */
        class Builder(
            serverIp: String,
            private val restPort: String,
            private val wsPort: String,
            private val restProtocol: String,
            private val wsProtocol: String
        ) {
            private val serverIp: String = requireNotNull(serverIp) { "Server IP cannot be null" }

            fun build(): MwServer {
                return MwServer(serverIp, restPort, wsPort, restProtocol, wsProtocol)
            }
        }
    }

    /**
     * Get the complete REST API URL (protocol://serverIp:port)
     */
    val restUrl: String
        get() = "$restProtocol://$serverIp:$restPort"

    /**
     * Get the complete WebSocket URL (protocol://serverIp:port)
     */
    val wsUrl: String
        get() = "$wsProtocol://$serverIp:$wsPort"

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MwServer) return false

        return serverIp == other.serverIp &&
                restPort == other.restPort &&
                wsPort == other.wsPort &&
                restProtocol == other.restProtocol &&
                wsProtocol == other.wsProtocol
    }

    override fun hashCode(): Int {
        return listOf(serverIp, restPort, wsPort, restProtocol, wsProtocol).hashCode()
    }

    override fun toString(): String {
        return "MwServer(serverIp='$serverIp', restUrl='$restUrl', wsUrl='$wsUrl')"
    }
}
