package nextpos.app.nextpos.service.interf;

import nextpos.app.nextpos.model.dto.request.SelectOnboardingPlanRequest;
import nextpos.app.nextpos.model.dto.response.OnboardingStatusResponse;

import java.util.UUID;

public interface OnboardingPlanService {
    OnboardingStatusResponse select(UUID sessionId, String idempotencyKey, SelectOnboardingPlanRequest request);
}
