package nextpos.app.nextpos.service.impl;

import lombok.RequiredArgsConstructor;
import nextpos.app.nextpos.exception.OnboardingException;
import nextpos.app.nextpos.model.dto.request.SelectOnboardingPlanRequest;
import nextpos.app.nextpos.model.dto.response.EntitlementIntentResponse;
import nextpos.app.nextpos.model.dto.response.OnboardingStatusResponse;
import nextpos.app.nextpos.model.entity.OnboardingEntitlementIntent;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.entity.SubscriptionPlan;
import nextpos.app.nextpos.model.enums.*;
import nextpos.app.nextpos.repository.CompanySubscriptionRepository;
import nextpos.app.nextpos.repository.OnboardingEntitlementIntentRepository;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;
import nextpos.app.nextpos.repository.SubscriptionPlanRepository;
import nextpos.app.nextpos.security.context.UserContext;
import nextpos.app.nextpos.service.interf.OnboardingPlanService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OnboardingPlanServiceImpl implements OnboardingPlanService {
    private static final Set<OnboardingState> SELECTABLE_STATES = Set.of(
            OnboardingState.EMAIL_VERIFIED, OnboardingState.PAYMENT_PENDING,
            OnboardingState.TENANT_BOOTSTRAPPING);
    private static final BigDecimal ZERO = new BigDecimal("0.0000");

    private final OnboardingSessionRepository sessionRepository;
    private final OnboardingEntitlementIntentRepository intentRepository;
    private final SubscriptionPlanRepository planRepository;
    private final CompanySubscriptionRepository companySubscriptionRepository;
    private final nextpos.app.nextpos.repository.OnboardingPaymentIntentRepository paymentIntentRepository;

    @Override
    @Transactional(noRollbackFor = OnboardingException.class)
    public OnboardingStatusResponse select(UUID sessionId, String idempotencyKey,
            SelectOnboardingPlanRequest request) {
        validateIdempotencyKey(idempotencyKey);
        OnboardingSession session = sessionRepository.findByPublicIdForUpdate(sessionId)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "ONBOARDING_NOT_FOUND",
                        "Onboarding session was not found", null));
        String requestHash = requestHash(request);

        var priorRequest = intentRepository.findByOnboardingSessionPublicIdAndIdempotencyKey(
                sessionId, idempotencyKey);
        if (priorRequest.isPresent()) {
            OnboardingEntitlementIntent existing = priorRequest.get();
            if (!existing.getRequestHash().equals(requestHash)) {
                throw error(HttpStatus.CONFLICT, "IDEMPOTENCY_CONFLICT",
                        "Idempotency key was already used for different plan selection", session);
            }
            return response(session, existing);
        }

        requireAuthenticatedOwner(session);
        expireIfNecessary(session);
        requireVersion(session, request.getExpectedVersion());
        if (!SELECTABLE_STATES.contains(session.getState())) {
            throw error(HttpStatus.CONFLICT, "ILLEGAL_ONBOARDING_TRANSITION",
                    "Plan selection is not allowed in the current state", session);
        }
        if (paymentIntentRepository.existsByOnboardingSessionPublicId(sessionId)) {
            throw error(HttpStatus.CONFLICT, "PLAN_CHANGE_AFTER_PAYMENT_INITIATION",
                    "Plan cannot be changed after payment initiation", session);
        }

        SubscriptionPlan plan = planRepository.findById(request.getPlanId())
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "Plan was not found", session));
        validatePlan(plan, request, session);

        LocalDateTime now = LocalDateTime.now();
        boolean trialGranted = Boolean.TRUE.equals(request.getTrialRequested());
        if (trialGranted) validateTrialEligibility(session, plan);

        BigDecimal listPrice = money(plan.getPrice());
        BigDecimal discount = ZERO;
        BigDecimal tax = ZERO;
        BigDecimal dueNow = trialGranted ? ZERO : listPrice;
        BigDecimal recurring = listPrice;
        boolean paymentRequired = dueNow.signum() > 0;
        OnboardingState resultingState = paymentRequired
                ? OnboardingState.PAYMENT_PENDING : OnboardingState.TENANT_BOOTSTRAPPING;

        intentRepository.findByOnboardingSessionPublicIdAndStatus(sessionId, EntitlementIntentStatus.ACTIVE)
                .ifPresent(previous -> {
                    previous.setStatus(EntitlementIntentStatus.SUPERSEDED);
                    intentRepository.save(previous);
                });

        session.setState(OnboardingState.PLAN_SELECTED);
        OnboardingEntitlementIntent intent = OnboardingEntitlementIntent.builder()
                .onboardingSession(session)
                .plan(plan)
                .planVersion(plan.getVersion() == null ? 0L : plan.getVersion())
                .planName(plan.getName())
                .billingCycle(plan.getBillingCycle())
                .currency(plan.getCurrency().toUpperCase(Locale.ROOT))
                .listPrice(listPrice)
                .discountAmount(discount)
                .taxAmount(tax)
                .amountDueNow(dueNow)
                .recurringAmount(recurring)
                .trialGranted(trialGranted)
                .trialDays(trialGranted ? plan.getTrialDays() : 0)
                .trialStartAt(trialGranted ? now : null)
                .trialEndAt(trialGranted ? now.plusDays(plan.getTrialDays()) : null)
                .paymentRequired(paymentRequired)
                .decidedAt(now)
                .status(EntitlementIntentStatus.ACTIVE)
                .resultingState(resultingState)
                .idempotencyKey(idempotencyKey)
                .requestHash(requestHash)
                .createdAt(now)
                .updatedAt(now)
                .build();
        intent = intentRepository.saveAndFlush(intent);
        session.setState(resultingState);
        session.setLastFailureCode(null);
        sessionRepository.saveAndFlush(session);
        return response(session, intent);
    }

    private void validatePlan(SubscriptionPlan plan, SelectOnboardingPlanRequest request,
            OnboardingSession session) {
        LocalDateTime now = LocalDateTime.now();
        if (plan.isDeleted() || plan.getStatus() != PlanStatus.ACTIVE) {
            throw error(HttpStatus.CONFLICT, "PLAN_INACTIVE", "Plan is not active", session);
        }
        if (!plan.isPubliclyAvailableForOnboarding()
                || (plan.getAvailableFrom() != null && plan.getAvailableFrom().isAfter(now))
                || (plan.getAvailableUntil() != null && !plan.getAvailableUntil().isAfter(now))) {
            throw error(HttpStatus.CONFLICT, "PLAN_UNAVAILABLE", "Plan is unavailable for onboarding", session);
        }
        if (plan.getBillingCycle() != request.getBillingCycle()) {
            throw error(HttpStatus.BAD_REQUEST, "UNSUPPORTED_BILLING_INTERVAL",
                    "Billing interval is not supported by the selected plan", session);
        }
        if (plan.getPrice() == null || plan.getPrice().signum() < 0
                || plan.getCurrency() == null || !plan.getCurrency().matches("(?i)[A-Z]{3}")) {
            throw error(HttpStatus.CONFLICT, "COMMERCIAL_CONFIGURATION_INVALID",
                    "Plan commercial configuration is invalid", session);
        }
    }

    private void validateTrialEligibility(OnboardingSession session, SubscriptionPlan plan) {
        if (!plan.isTrialAvailable() || plan.getTrialDays() <= 0) {
            throw error(HttpStatus.CONFLICT, "TRIAL_NOT_AVAILABLE",
                    "Trial is not available for the selected plan", session);
        }
        boolean priorIntent = intentRepository.existsPriorTrialForEmail(
                session.getNormalizedEmail(), session.getPublicId());
        boolean legacyTrial = companySubscriptionRepository.existsTrialByCompanyEmail(session.getNormalizedEmail());
        if (priorIntent || legacyTrial) {
            throw error(HttpStatus.CONFLICT, "TRIAL_ALREADY_USED",
                    "Verified identity is not eligible for another trial", session);
        }
    }

    private void requireAuthenticatedOwner(OnboardingSession session) {
        Long companyId;
        try {
            companyId = UserContext.getCurrentCompanyId();
        } catch (RuntimeException unauthenticated) {
            throw error(HttpStatus.UNAUTHORIZED, "ONBOARDING_AUTHENTICATION_REQUIRED",
                    "Authentication is required for plan selection", session);
        }
        if (session.getCompanyId() == null || session.getAdminUserId() == null
                || !session.getCompanyId().equals(companyId)) {
            throw error(HttpStatus.FORBIDDEN, "ONBOARDING_OWNER_REQUIRED",
                    "Authenticated user does not own this onboarding session", session);
        }
    }

    private void expireIfNecessary(OnboardingSession session) {
        if (session.getExpiresAt().isBefore(LocalDateTime.now())) {
            LocalDateTime now = LocalDateTime.now();
            session.setState(OnboardingState.EXPIRED);
            session.setExpiredAt(now);
            session.setTerminalAt(now);
            session.setLastFailureCode("ONBOARDING_EXPIRED");
            sessionRepository.saveAndFlush(session);
            throw error(HttpStatus.GONE, "ONBOARDING_EXPIRED", "Onboarding session has expired", session);
        }
    }

    private void requireVersion(OnboardingSession session, Long expectedVersion) {
        if (!session.getVersion().equals(expectedVersion)) {
            throw error(HttpStatus.CONFLICT, "STALE_ONBOARDING_VERSION",
                    "Onboarding state has changed", session);
        }
    }

    private OnboardingStatusResponse response(OnboardingSession session, OnboardingEntitlementIntent intent) {
        String next = intent.isPaymentRequired() ? "PAYMENT" : "TENANT_BOOTSTRAP";
        return OnboardingStatusResponse.builder()
                .sessionId(session.getPublicId())
                .email(session.getNormalizedEmail())
                .purpose(session.getVerificationPurpose())
                .state(intent.getResultingState())
                .version(session.getVersion())
                .expiresAt(session.getExpiresAt())
                .allowedActions(intent.isPaymentRequired()
                        ? List.of("RESELECT_PLAN", "START_PAYMENT", "RESUME")
                        : List.of("RESELECT_PLAN", "START_TENANT_BOOTSTRAP", "RESUME"))
                .nextRequiredAction(next)
                .retryable(false)
                .entitlementIntent(EntitlementIntentResponse.from(intent))
                .build();
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(4, RoundingMode.HALF_EVEN);
    }

    private static String requestHash(SelectOnboardingPlanRequest request) {
        try {
            String canonical = request.getPlanId() + "|" + request.getBillingCycle().name()
                    + "|" + request.getTrialRequested();
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static void validateIdempotencyKey(String key) {
        if (key == null || !key.matches("[A-Za-z0-9._:-]{16,100}")) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "INVALID_IDEMPOTENCY_KEY",
                    "Idempotency-Key must contain 16 to 100 safe characters", false, null, null, null);
        }
    }

    private static OnboardingException error(HttpStatus status, String code, String message,
            OnboardingSession session) {
        return new OnboardingException(status, code, message, false, null,
                session == null ? null : session.getState(), session == null ? null : session.getVersion());
    }
}
