package com.palm.aura.utils;

import java.util.Objects;

/**
 * Represents a palm biometric server configuration with connection details.
 */
public final class PalmServer {
    private final String serverCompanyId;
    private final String serverSn;
    private final String serverIp;
    private final String serverPort;
    private final String serverHostname;

    /**
     * Builder for PalmServer objects
     */
    public static class Builder {
        private final String serverCompanyId;
        private final String serverSn;
        private final String serverIp;
        private final String serverPort;
        private final String serverHostname;

        /**
         * Constructor with the required server IP
         * @param serverIp the server IP address
         */
        public Builder(String serverCompanyId, String serverSn, String serverIp, String serverPort, String serverHostname) {
            this.serverCompanyId = serverCompanyId;
            this.serverSn = serverSn;
            this.serverIp = Objects.requireNonNull(serverIp, "Server IP cannot be null");
            this.serverPort = serverPort;
            this.serverHostname = serverHostname;
        }

        /**
         * Build a new PalmServer instance
         * @return a new PalmServer instance
         */
        public PalmServer build() {
            return new PalmServer(this);
        }
    }

    /**
     * Private constructor used by the Builder
     * @param builder the builder with configuration
     */
    private PalmServer(Builder builder) {
        this.serverCompanyId = builder.serverCompanyId;
        this.serverSn = builder.serverSn;
        this.serverIp = builder.serverIp;
        this.serverPort = builder.serverPort;
        this.serverHostname = builder.serverHostname;
    }

    /**
     * Get the server company ID
     * @return the server company ID
     */
    public String getServerCompanyId() {
        return serverCompanyId;
    }

    /**
     * Get the server serial number
     * @return the server serial number
     */
    public String getServerSn() {
        return serverSn;
    }

    /**
     * Get the server IP address
     * @return the server IP address
     */
    public String getServerIp() {
        return serverIp;
    }

    /**
     * Get the server port
     * @return the server port
     */
    public String getServerPort() {
        return serverPort;
    }

    /**
     * Get the server hostname
     * @return the server hostname
     */
    public String getServerHostname() {
        return serverHostname;
    }

    /**
     * Get the server's display name, preferring hostname if available
     * @return the hostname if available, otherwise the IP address
     */
    public String getDisplayName() {
        return !serverHostname.isEmpty() ? serverHostname : serverIp;
    }

    /**
     * Get the complete server URL
     * @return the server URL (ip:port)
     */
    public String getServerUrl() {
        return serverIp + ":" + serverPort;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        PalmServer that = (PalmServer) o;

        return Objects.equals(serverCompanyId, that.serverCompanyId) &&
                Objects.equals(serverSn, that.serverSn) &&
                Objects.equals(serverIp, that.serverIp) &&
                Objects.equals(serverPort, that.serverPort) &&
                Objects.equals(serverHostname, that.serverHostname);
    }

    @Override
    public int hashCode() {
        return Objects.hash(serverCompanyId, serverSn, serverIp, serverPort, serverHostname);
    }

    @Override
    public String toString() {
        return "PalmServer{" +
                "companyId='" + serverCompanyId + '\'' +
                ", sn='" + serverSn + '\'' +
                ", ip='" + serverIp + '\'' +
                ", port='" + serverPort + '\'' +
                ", hostname='" + serverHostname + '\'' +
                '}';
    }
}