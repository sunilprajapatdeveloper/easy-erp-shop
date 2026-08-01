package nextpos.app.nextpos.model.enums;

public enum OnboardingState {
    PENDING_VERIFICATION,
    EMAIL_VERIFIED,
    EXPIRED,
    REVOKED,
    LOCKED;

    public boolean isTerminal() {
        return this == EXPIRED || this == REVOKED || this == LOCKED;
    }
}
