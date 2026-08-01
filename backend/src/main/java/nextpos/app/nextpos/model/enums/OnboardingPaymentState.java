package nextpos.app.nextpos.model.enums;

public enum OnboardingPaymentState {
    PAYMENT_INITIATING, PAYMENT_PENDING, PAYMENT_AUTHORISED, PAYMENT_COMPLETED,
    PAYMENT_FAILED, PAYMENT_CANCELLED, PAYMENT_EXPIRED;

    public boolean terminal() {
        return this == PAYMENT_COMPLETED || this == PAYMENT_FAILED
                || this == PAYMENT_CANCELLED || this == PAYMENT_EXPIRED;
    }
}
