package nextpos.app.nextpos.security.onboarding;

import nextpos.app.nextpos.model.enums.VerificationType;

import java.util.UUID;

public record OnboardingContext(
        UUID sessionId,
        String email,
        VerificationType purpose,
        UUID nonce,
        Integer tokenVersion,
        Long companyId) {
}
