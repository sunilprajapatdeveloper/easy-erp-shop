package nextpos.app.nextpos.service.impl;

import lombok.RequiredArgsConstructor;
import nextpos.app.nextpos.model.dto.request.BeginOnboardingRequest;
import nextpos.app.nextpos.model.dto.request.VerificationRequest;
import nextpos.app.nextpos.model.dto.request.VerificationValidationRequest;
import nextpos.app.nextpos.model.dto.response.OnboardingStatusResponse;
import nextpos.app.nextpos.model.dto.response.VerificationCreationResponse;
import nextpos.app.nextpos.model.dto.response.VerificationResult;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationStatus;
import nextpos.app.nextpos.model.enums.VerificationType;
import nextpos.app.nextpos.service.interf.OnboardingService;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Temporary adapter for the pre-Slice-1 verification contract. It delegates all
 * correctness decisions to the durable onboarding state service and must not be
 * extended with independent verification behavior.
 */
@Service
@RequiredArgsConstructor
public class OnboardingVerificationCompatibilityService {
    private final OnboardingService onboardingService;

    public VerificationCreationResponse request(VerificationRequest legacyRequest) {
        OnboardingStatusResponse session = begin(legacyRequest.getEmail(), legacyRequest.getVerificationType());
        OnboardingStatusResponse requested = onboardingService.requestVerification(
                session.getSessionId(), session.getVersion(), false);
        return VerificationCreationResponse.builder()
                .verificationId(requested.getSessionId())
                .expiresAt(requested.getExpiresAt())
                .message("Verification email sent")
                .build();
    }

    public VerificationResult validate(VerificationValidationRequest legacyRequest) {
        OnboardingStatusResponse session = begin(legacyRequest.getEmail(), legacyRequest.getVerificationType());
        OnboardingStatusResponse verified = onboardingService.validate(
                session.getSessionId(), legacyRequest.getToken(), session.getVersion());
        VerificationResult result = new VerificationResult();
        result.setSuccess(verified.getState() == OnboardingState.EMAIL_VERIFIED);
        result.setEmail(verified.getEmail());
        result.setStatus(VerificationStatus.VERIFIED);
        result.setReferenceId(verified.getSessionId().toString());
        result.setReferenceType("ONBOARDING_SESSION");
        result.setMessage("Successfully verified");
        result.setOnboardingContext(verified.getOnboardingContext());
        result.setOnboardingVersion(verified.getVersion());
        return result;
    }

    public VerificationCreationResponse resend(String email, VerificationType purpose) {
        OnboardingStatusResponse session = begin(email, purpose);
        OnboardingStatusResponse requested = onboardingService.requestVerification(
                session.getSessionId(), session.getVersion(), true);
        return VerificationCreationResponse.builder()
                .verificationId(requested.getSessionId())
                .expiresAt(requested.getExpiresAt())
                .message("Verification email resent")
                .build();
    }

    public VerificationStatus status(UUID sessionId) {
        return mapStatus(onboardingService.status(sessionId).getState());
    }

    public void revoke(UUID sessionId) {
        OnboardingStatusResponse current = onboardingService.status(sessionId);
        onboardingService.revoke(sessionId, current.getVersion());
    }

    private OnboardingStatusResponse begin(String email, VerificationType purpose) {
        BeginOnboardingRequest request = new BeginOnboardingRequest();
        request.setEmail(email);
        request.setPurpose(purpose);
        return onboardingService.begin(request);
    }

    private VerificationStatus mapStatus(OnboardingState state) {
        return switch (state) {
            case PENDING_VERIFICATION -> VerificationStatus.PENDING;
            case EMAIL_VERIFIED -> VerificationStatus.VERIFIED;
            case PLAN_SELECTED, PAYMENT_PENDING, PAYMENT_COMPLETED, TENANT_BOOTSTRAPPING -> VerificationStatus.VERIFIED;
            case EXPIRED -> VerificationStatus.EXPIRED;
            case REVOKED -> VerificationStatus.REVOKED;
            case LOCKED -> VerificationStatus.LOCKED;
        };
    }
}
