package nextpos.app.nextpos.model.enums;

public enum OnboardingState {
    PENDING_VERIFICATION,
    EMAIL_VERIFIED,
    PLAN_SELECTED,
    PAYMENT_PENDING,
    PAYMENT_COMPLETED,
    TENANT_BOOTSTRAPPING,
    EXPIRED,
    REVOKED,
    LOCKED;

    public boolean isTerminal() {
        return this == EXPIRED || this == REVOKED || this == LOCKED;
    }
}
