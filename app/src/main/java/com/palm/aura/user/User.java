package com.palm.aura.user;

import androidx.annotation.NonNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Represents a user with biometric palm information.
 */
public final class User {
    private String username;
    private final String customerId;
    private final Palm leftPalm;
    private final Palm rightPalm;

    /**
     * Builder for User objects
     */
    public static class Builder {
        // Optional parameter
        private String username;

        // Required parameters
        private final Palm leftPalm;
        private final Palm rightPalm;

        /**
         * Constructor with required parameters
         * @param leftPalm the user's left palm biometric data
         * @param rightPalm the user's right palm biometric data
         */
        public Builder(Palm leftPalm, Palm rightPalm) {
            this.leftPalm = Objects.requireNonNull(leftPalm, "Left palm cannot be null");
            this.rightPalm = Objects.requireNonNull(rightPalm, "Right palm cannot be null");
        }

        /**
         * Set the username
         * @param username the username to set
         * @return this builder instance
         */
        public Builder username(String username) {
            this.username = username;
            return this;
        }

        /**
         * Build a new User instance
         * @return a new User instance
         */
        public User build() {
            return new User(this);
        }
    }

    /**
     * Private constructor used by the Builder
     * @param builder the builder with configuration
     */
    private User(Builder builder) {
        this.username = builder.username;
        this.customerId = generateCustomerId();
        this.leftPalm = builder.leftPalm;
        this.rightPalm = builder.rightPalm;
    }

    /**
     * Generates a unique customer ID
     * @return a unique customer ID string
     */
    private String generateCustomerId() {
        String uniqueId = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return "CUST_ID_" + uniqueId;
    }

    /**
     * Get the username
     * @return the username
     */
    public String getUsername() {
        return this.username;
    }

    /**
     * Get the customer ID
     * @return the customer ID
     */
    public String getCustomerId() {
        return this.customerId;
    }

    /**
     * Get the left palm biometric data
     * @return the left palm biometric data
     */
    public Palm getLeftPalm() {
        return this.leftPalm;
    }

    /**
     * Get the right palm biometric data
     * @return the right palm biometric data
     */
    public Palm getRightPalm() {
        return this.rightPalm;
    }

    /**
     * Set a new username
     * @param username the new username
     */
    public void setUsername(String username) {
        this.username = username;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        User user = (User) o;

        return Objects.equals(username, user.username) &&
                Objects.equals(customerId, user.customerId) &&
                Objects.equals(leftPalm, user.leftPalm) &&
                Objects.equals(rightPalm, user.rightPalm);
    }

    @Override
    public int hashCode() {
        return Objects.hash(username, customerId, leftPalm, rightPalm);
    }

    @NonNull
    @Override
    public String toString() {
        return "User{" +
                "username='" + username + '\'' +
                ", customerId='" + customerId + '\'' +
                ", leftPalm=" + leftPalm +
                ", rightPalm=" + rightPalm +
                '}';
    }
}