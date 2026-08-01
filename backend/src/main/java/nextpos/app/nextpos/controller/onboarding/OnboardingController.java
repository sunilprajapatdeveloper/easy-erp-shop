package nextpos.app.nextpos.controller.onboarding;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import nextpos.app.nextpos.model.dto.request.BeginOnboardingRequest;
import nextpos.app.nextpos.model.dto.request.OnboardingVerificationRequest;
import nextpos.app.nextpos.model.dto.request.ValidateOnboardingVerificationRequest;
import nextpos.app.nextpos.model.dto.response.OnboardingStatusResponse;
import nextpos.app.nextpos.service.interf.OnboardingService;
import nextpos.app.nextpos.service.interf.OnboardingPlanService;
import nextpos.app.nextpos.model.dto.request.SelectOnboardingPlanRequest;
import nextpos.app.nextpos.model.dto.request.InitiateOnboardingPaymentRequest;
import nextpos.app.nextpos.model.dto.response.OnboardingPaymentIntentResponse;
import nextpos.app.nextpos.service.interf.OnboardingPaymentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/onboarding")
@RequiredArgsConstructor
public class OnboardingController {
    private final OnboardingService onboardingService;
    private final OnboardingPlanService onboardingPlanService;
    private final OnboardingPaymentService onboardingPaymentService;

    @PostMapping("/sessions")
    public ResponseEntity<OnboardingStatusResponse> begin(@Valid @RequestBody BeginOnboardingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(onboardingService.begin(request));
    }

    @PostMapping("/sessions/{sessionId}/verification")
    public ResponseEntity<OnboardingStatusResponse> requestVerification(
            @PathVariable UUID sessionId,
            @Valid @RequestBody OnboardingVerificationRequest request) {
        return ResponseEntity.accepted()
                .body(onboardingService.requestVerification(sessionId, request.getExpectedVersion(), false));
    }

    @PostMapping("/sessions/{sessionId}/verification/resend")
    public ResponseEntity<OnboardingStatusResponse> resend(
            @PathVariable UUID sessionId,
            @Valid @RequestBody OnboardingVerificationRequest request) {
        return ResponseEntity.accepted()
                .body(onboardingService.requestVerification(sessionId, request.getExpectedVersion(), true));
    }

    @PostMapping("/sessions/{sessionId}/verification/validate")
    public OnboardingStatusResponse validate(
            @PathVariable UUID sessionId,
            @Valid @RequestBody ValidateOnboardingVerificationRequest request) {
        return onboardingService.validate(sessionId, request.getToken(), request.getExpectedVersion());
    }

    @GetMapping("/sessions/{sessionId}")
    public OnboardingStatusResponse status(@PathVariable UUID sessionId) {
        return onboardingService.status(sessionId);
    }

    @GetMapping("/sessions/{sessionId}/resume")
    public OnboardingStatusResponse resume(@PathVariable UUID sessionId) {
        return onboardingService.status(sessionId);
    }

    @GetMapping("/current")
    @PreAuthorize("isAuthenticated()")
    public OnboardingStatusResponse current() {
        return onboardingService.current();
    }

    @PostMapping("/sessions/{sessionId}/revoke")
    public OnboardingStatusResponse revoke(
            @PathVariable UUID sessionId,
            @Valid @RequestBody OnboardingVerificationRequest request) {
        return onboardingService.revoke(sessionId, request.getExpectedVersion());
    }

    @PostMapping("/sessions/{sessionId}/plan")
    @PreAuthorize("isAuthenticated()")
    public OnboardingStatusResponse selectPlan(
            @PathVariable UUID sessionId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody SelectOnboardingPlanRequest request) {
        return onboardingPlanService.select(sessionId, idempotencyKey, request);
    }

    @PostMapping("/sessions/{sessionId}/payment")
    @PreAuthorize("isAuthenticated()")
    public OnboardingPaymentIntentResponse initiatePayment(@PathVariable UUID sessionId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody InitiateOnboardingPaymentRequest request) {
        return onboardingPaymentService.initiate(sessionId, idempotencyKey, request.getExpectedVersion());
    }
}
