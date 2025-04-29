package com.palm.aura.data;

import androidx.annotation.Nullable;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import lombok.ToString;

import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.util.Currency;
import java.util.UUID;


@ToString
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PRIVATE) // Required for Builder
public class PaymentDetails {
    private final String transactionId = generateTransactionId();
    private final LocalDateTime timestamp = LocalDateTime.now();
    private String amount;
    private String currency;
    private Palm palm;
    private @Nullable String description;
    private @Nullable String referenceNumber;

    private static String generateTransactionId() {
        return "TXN_" + UUID.randomUUID().toString().substring(0, 12);
    }

    // Private constructor for Builder
    private PaymentDetails(String amount, String currency, Palm palm,
                           @Nullable String description, @Nullable String referenceNumber) {
        this.amount = amount;
        this.currency = currency;
        this.palm = palm;
        this.description = description;
        this.referenceNumber = referenceNumber;
    }

    @Builder(builderMethodName = "builder")
    public static PaymentDetails createPaymentDetails(
            @NonNull String amount,
            @NonNull String currency,
            @NonNull Palm palm,
            @Nullable String description,
            @Nullable String referenceNumber) {

        return new PaymentDetails(
                amount,
                currency,
                palm,
                description,
                referenceNumber
        );
    }

    // Explicit getters
    public String getTransactionId() {
        return transactionId;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public Palm getPalm() {
        return palm;
    }

    @Nullable
    public String getDescription() {
        return description;
    }

    @Nullable
    public String getReferenceNumber() {
        return referenceNumber;
    }

    public String getFormattedAmount() {
        NumberFormat formatter = NumberFormat.getCurrencyInstance();
        formatter.setCurrency(Currency.getInstance(currency));
        return formatter.format(amount);
    }

    public String getFormattedTimestamp() {
        return timestamp.toString(); // You can format this if needed
    }

    // Explicit setters for non-final fields
    public void setAmount(@NonNull String amount) {
        this.amount = amount;
    }

    public void setCurrency(@NonNull String currency) {
        this.currency = currency;
    }

    public void setPalm(@NonNull Palm palm) {
        this.palm = palm;
    }

    public void setDescription(@Nullable String description) {
        this.description = description;
    }

    public void setReferenceNumber(@Nullable String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }
}