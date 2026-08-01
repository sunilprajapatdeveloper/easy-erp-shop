package nextpos.app.nextpos.service.interf;

import nextpos.app.nextpos.model.dto.request.BeginOnboardingRequest;
import nextpos.app.nextpos.model.dto.response.OnboardingStatusResponse;

import java.util.UUID;

public interface OnboardingService {
    OnboardingStatusResponse begin(BeginOnboardingRequest request);
    OnboardingStatusResponse requestVerification(UUID sessionId, long expectedVersion, boolean resend);
    OnboardingStatusResponse validate(UUID sessionId, String token, long expectedVersion);
    OnboardingStatusResponse status(UUID sessionId);
    OnboardingStatusResponse current();
    OnboardingStatusResponse revoke(UUID sessionId, long expectedVersion);
}
