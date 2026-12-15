package com.banking.dto.validation;

/** Validation shared by the customer request DTOs. */
public final class CustomerFieldRules {

    private static final int MAX_NAME = 100;
    private static final int MAX_EMAIL = 100;
    private static final int MAX_PHONE = 20;

    private CustomerFieldRules() {
    }

    public static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public static void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Customer name is required.");
        }
        if (name.length() > MAX_NAME) {
            throw new IllegalArgumentException("Customer name must be 100 characters or fewer (got %d)."
                .formatted(name.length()));
        }
    }

    public static void validateEmail(String email) {
        if (email != null && !email.isBlank()
                && (email.length() > MAX_EMAIL || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))) {
            throw new IllegalArgumentException("'%s' is not a valid email address (max 100 characters)."
                .formatted(email));
        }
    }

    public static void validatePhone(String phone) {
        if (phone != null && phone.length() > MAX_PHONE) {
            throw new IllegalArgumentException("Phone must be 20 characters or fewer (got %d)."
                .formatted(phone.length()));
        }
    }

    public static void validate(String name, String email, String phone) {
        validateName(name);
        validateEmail(email);
        validatePhone(phone);
    }
}
