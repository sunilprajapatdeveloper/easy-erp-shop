package nextpos.app.nextpos.model.dto.response;

import lombok.Builder;
import lombok.Value;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Value
@Builder
public class OnboardingStatusResponse {
    UUID sessionId;
    String email;
    VerificationType purpose;
    OnboardingState state;
    Long version;
    LocalDateTime expiresAt;
    List<String> allowedActions;
    String nextRequiredAction;
    Boolean retryable;
    Long retryAfterSeconds;
    String onboardingContext;
    EntitlementIntentResponse entitlementIntent;
    OnboardingPaymentIntentResponse paymentIntent;
}
