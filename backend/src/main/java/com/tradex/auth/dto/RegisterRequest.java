package com.tradex.auth.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Backward-compatible registration DTO.
 * Supports both legacy minimal registration (email, username, password) and the
 * 6-step v1.1.0 guided onboarding wizard.
 */
public record RegisterRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Please enter a valid email")
        String email,

        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 32, message = "Username must be between 3 and 32 characters")
        String username,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
        String password,

        String fullName,

        @DecimalMin(value = "10000.00", message = "Initial capital must be at least 10,000")
        @DecimalMax(value = "100000000.00", message = "Initial capital cannot exceed 10,00,00,000")
        BigDecimal initialCapital,

        // Optional Step 1: Personal information
        String phone,
        String country,
        String stateRegion,
        String preferredLanguage,
        String avatarUrl,

        // Optional Step 2 & 4: Trading profile & preferences
        String experienceLevel,
        String priorExperience,
        String preferredMarkets,
        String preferredStyles,
        String primaryGoals,
        String defaultExchange,
        String preferredBenchmark,
        String preferredOrderType,

        // Optional Step 3: Range-only financial profile (never exact amounts or bank credentials)
        Boolean financialProfileSkipped,
        String monthlyIncomeRange,
        String monthlySavingsRange,
        String investingExperience,
        String riskTolerance,
        String investmentHorizon,

        // Optional Step 5: Learning preferences
        String preferredLearningMethods,
        String learningGoals,

        // Optional Step 6: Acknowledgements
        Boolean termsAccepted,
        Boolean privacyAccepted,
        Boolean paperTradingAcknowledged
) {
    /** Convenience constructor for legacy 5-arg callers and existing tests. */
    public RegisterRequest(String email, String username, String password, String fullName, BigDecimal initialCapital) {
        this(email, username, password, fullName, initialCapital,
                null, null, null, null, null,
                null, null, null, null, null, null, null, null,
                null, null, null, null, null, null,
                null, null,
                null, null, null);
    }
}
