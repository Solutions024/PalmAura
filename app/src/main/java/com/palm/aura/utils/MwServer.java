package com.palm.aura.utils;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Represents a middleware server configuration with connection details.
 */
public final class MwServer {
    private final String serverIp;
    private final String restPort;
    private final String wsPort;
    private final String restProtocol;
    private final String wsProtocol;

    /**
     * Builder for MwServer objects
     */
    public static class Builder {
        // Required parameters
        private final String serverIp;
        private final String restPort;
        private final String wsPort;
        private final String restProtocol;
        private final String wsProtocol;

        /**
         * Constructor with the required server IP
         * @param serverIp the server IP address or hostname
         */
        public Builder(String serverIp, String restPort, String wsPort, String restProtocol, String wsProtocol) {
            this.serverIp = Objects.requireNonNull(serverIp, "Server IP cannot be null");
            this.restPort = restPort;
            this.wsPort = wsPort;
            this.restProtocol = restProtocol;
            this.wsProtocol = wsProtocol;
        }

        /**
         * Build a new MwServer instance
         * @return a new MwServer instance
         */
        public MwServer build() {
            return new MwServer(this);
        }
    }

    /**
     * Private constructor used by the Builder
     * @param builder the builder with configuration
     */
    private MwServer(Builder builder) {
        this.serverIp = builder.serverIp;
        this.restPort = builder.restPort;
        this.wsPort = builder.wsPort;
        this.restProtocol = builder.restProtocol;
        this.wsProtocol = builder.wsProtocol;
    }

    /**
     * Get the server IP address or hostname
     * @return the server IP address
     */
    public String getServerIp() {
        return serverIp;
    }

    /**
     * Get the REST API port
     * @return the REST port
     */
    public String getRestPort() {
        return restPort;
    }

    /**
     * Get the WebSocket port
     * @return the WebSocket port
     */
    public String getWsPort() {
        return wsPort;
    }

    /**
     * Get the REST protocol (http/https)
     * @return the REST protocol
     */
    public String getRestProtocol() {
        return restProtocol;
    }

    /**
     * Get the WebSocket protocol (ws/wss)
     * @return the WebSocket protocol
     */
    public String getWsProtocol() {
        return wsProtocol;
    }

    /**
     * Get the complete REST API URL
     * @return the complete REST API URL (protocol://serverIp:port)
     */
    public String getRestUrl() {
        return restProtocol + "://" + serverIp + ":" + restPort;
    }

    /**
     * Get the complete WebSocket URL
     * @return the complete WebSocket URL (protocol://serverIp:port)
     */
    public String getWsUrl() {
        return wsProtocol + "://" + serverIp + ":" + wsPort;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        MwServer mwServer = (MwServer) o;

        return Objects.equals(serverIp, mwServer.serverIp) &&
                Objects.equals(restPort, mwServer.restPort) &&
                Objects.equals(wsPort, mwServer.wsPort) &&
                Objects.equals(restProtocol, mwServer.restProtocol) &&
                Objects.equals(wsProtocol, mwServer.wsProtocol);
    }

    @Override
    public int hashCode() {
        return Objects.hash(serverIp, restPort, wsPort, restProtocol, wsProtocol);
    }

    @NonNull
    @Override
    public String toString() {
        return "MwServer{" +
                "serverIp='" + serverIp + '\'' +
                ", restUrl='" + getRestUrl() + '\'' +
                ", wsUrl='" + getWsUrl() + '\'' +
                '}';
    }
}