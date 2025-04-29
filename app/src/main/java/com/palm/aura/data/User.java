// User.java
package com.palm.aura.data;

import androidx.annotation.NonNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;

import java.util.UUID;

/**
 * Represents a user with two palm biometrics.
 */
@Getter
@ToString
@EqualsAndHashCode
@AllArgsConstructor(access = lombok.AccessLevel.PRIVATE)   // private all-args ctor for builder
@Builder(builderMethodName = "builder")
public class User {
    private String username;
    private final String customerId = "CUST_ID_" + UUID.randomUUID().toString().substring(0, 8);
    private Palm leftPalm;
    private Palm rightPalm;

    public void setUsername(String username) {
        this.username = username;
    }

    public void setLeftPalm(@NonNull Palm leftPalm) {
        if (leftPalm.getPalmType() != Palm.LEFT_PALM) {
            throw new IllegalArgumentException("Left palm must be LEFT_HAND");
        }
        this.leftPalm = leftPalm;
    }

    public void setRightPalm(@NonNull Palm rightPalm) {
        if (rightPalm.getPalmType() != Palm.RIGHT_PALM) {
            throw new IllegalArgumentException("Right palm must be RIGHT_HAND");
        }
        this.rightPalm = rightPalm;
    }
}
