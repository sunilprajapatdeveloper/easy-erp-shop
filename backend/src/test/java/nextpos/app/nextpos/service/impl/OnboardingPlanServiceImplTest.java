package nextpos.app.nextpos.service.impl;

import nextpos.app.nextpos.exception.OnboardingException;
import nextpos.app.nextpos.model.dto.request.SelectOnboardingPlanRequest;
import nextpos.app.nextpos.model.entity.OnboardingEntitlementIntent;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.entity.SubscriptionPlan;
import nextpos.app.nextpos.model.enums.*;
import nextpos.app.nextpos.repository.*;
import nextpos.app.nextpos.security.principal.AuthenticatedUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OnboardingPlanServiceImplTest {
    @Mock OnboardingSessionRepository sessionRepository;
    @Mock OnboardingEntitlementIntentRepository intentRepository;
    @Mock SubscriptionPlanRepository planRepository;
    @Mock CompanySubscriptionRepository companySubscriptionRepository;
    @Mock OnboardingPaymentIntentRepository paymentIntentRepository;

    private OnboardingPlanServiceImpl service;
    private OnboardingSession session;

    @BeforeEach
    void setUp() {
        service = new OnboardingPlanServiceImpl(sessionRepository, intentRepository,
                planRepository, companySubscriptionRepository, paymentIntentRepository);
        session = OnboardingSession.builder()
                .id(1L).publicId(UUID.randomUUID()).normalizedEmail("owner@example.test")
                .verificationPurpose(VerificationType.USER_REGISTRATION)
                .state(OnboardingState.EMAIL_VERIFIED).companyId(42L).adminUserId(9L)
                .expiresAt(LocalDateTime.now().plusHours(1)).version(3L).build();
        var principal = new AuthenticatedUser(9L, 42L, null, "owner", "", true, Set.of(), Set.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        lenient().when(sessionRepository.findByPublicIdForUpdate(session.getPublicId()))
                .thenReturn(Optional.of(session));
        lenient().when(intentRepository.findByOnboardingSessionPublicIdAndIdempotencyKey(any(), any()))
                .thenReturn(Optional.empty());
        lenient().when(intentRepository.findByOnboardingSessionPublicIdAndStatus(any(), any()))
                .thenReturn(Optional.empty());
        lenient().when(intentRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            OnboardingEntitlementIntent intent = invocation.getArgument(0);
            intent.setId(11L);
            intent.setPublicId(UUID.randomUUID());
            intent.setVersion(0L);
            return intent;
        });
        lenient().when(sessionRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void selectsFreePlanWithoutPayment() {
        SubscriptionPlan plan = plan(new BigDecimal("0.00"), false, 0);
        when(planRepository.findById(7L)).thenReturn(Optional.of(plan));

        var response = service.select(session.getPublicId(), key("free"), request(false));

        assertThat(response.getState()).isEqualTo(OnboardingState.TENANT_BOOTSTRAPPING);
        assertThat(response.getNextRequiredAction()).isEqualTo("TENANT_BOOTSTRAP");
        assertThat(response.getEntitlementIntent().isPaymentRequired()).isFalse();
        assertThat(response.getEntitlementIntent().getAmountDueNow()).isEqualByComparingTo("0.0000");
        verifyNoInteractions(companySubscriptionRepository);
    }

    @Test
    void grantsEligibleTrialUsingServerDatesAndDuration() {
        SubscriptionPlan plan = plan(new BigDecimal("19.99995"), true, 14);
        when(planRepository.findById(7L)).thenReturn(Optional.of(plan));
        when(intentRepository.existsPriorTrialForEmail("owner@example.test", session.getPublicId())).thenReturn(false);
        when(companySubscriptionRepository.existsTrialByCompanyEmail("owner@example.test")).thenReturn(false);

        var response = service.select(session.getPublicId(), key("trial"), request(true));

        var intent = response.getEntitlementIntent();
        assertThat(intent.isTrialGranted()).isTrue();
        assertThat(intent.getTrialDays()).isEqualTo(14);
        assertThat(intent.getTrialEndAt()).isEqualTo(intent.getTrialStartAt().plusDays(14));
        assertThat(intent.getListPrice()).isEqualByComparingTo("20.0000");
        assertThat(intent.getAmountDueNow()).isEqualByComparingTo("0.0000");
        assertThat(response.getState()).isEqualTo(OnboardingState.TENANT_BOOTSTRAPPING);
    }

    @Test
    void selectsPaidPlanAndRequiresPaymentWithoutActivatingSubscription() {
        when(planRepository.findById(7L)).thenReturn(Optional.of(plan(new BigDecimal("29.99"), true, 14)));

        var response = service.select(session.getPublicId(), key("paid"), request(false));

        assertThat(response.getState()).isEqualTo(OnboardingState.PAYMENT_PENDING);
        assertThat(response.getEntitlementIntent().isPaymentRequired()).isTrue();
        assertThat(response.getEntitlementIntent().getAmountDueNow()).isEqualByComparingTo("29.9900");
        verify(companySubscriptionRepository, never()).save(any());
    }

    @Test
    void rejectsMissingInactiveAndUnsupportedPlans() {
        when(planRepository.findById(7L)).thenReturn(Optional.empty());
        assertCode(request(false), key("missing"), "PLAN_NOT_FOUND");

        SubscriptionPlan inactive = plan(BigDecimal.TEN, false, 0);
        inactive.setStatus(PlanStatus.INACTIVE);
        when(planRepository.findById(7L)).thenReturn(Optional.of(inactive));
        assertCode(request(false), key("inactive"), "PLAN_INACTIVE");

        SubscriptionPlan monthly = plan(BigDecimal.TEN, false, 0);
        when(planRepository.findById(7L)).thenReturn(Optional.of(monthly));
        SelectOnboardingPlanRequest yearly = request(false);
        yearly.setBillingCycle(BillingCycle.YEARLY);
        assertCode(yearly, key("interval"), "UNSUPPORTED_BILLING_INTERVAL");
    }

    @Test
    void rejectsRepeatedTrialAndClientCannotSupplyCommercialValues() {
        when(planRepository.findById(7L)).thenReturn(Optional.of(plan(BigDecimal.TEN, true, 14)));
        when(intentRepository.existsPriorTrialForEmail("owner@example.test", session.getPublicId())).thenReturn(true);
        assertCode(request(true), key("used-trial"), "TRIAL_ALREADY_USED");

        // The request DTO contains no price, currency, trial date, duration, payment,
        // or subscription-status fields. The persisted values come from the plan.
        assertThat(SelectOnboardingPlanRequest.class.getDeclaredFields())
                .extracting(java.lang.reflect.Field::getName)
                .containsExactlyInAnyOrder("planId", "billingCycle", "trialRequested", "expectedVersion");
    }

    @Test
    void sameIdempotencyKeyReturnsSnapshotAndDifferentIntentConflicts() {
        OnboardingEntitlementIntent existing = existingIntent("hash-placeholder");
        SelectOnboardingPlanRequest request = request(false);
        String key = key("same");
        // Obtain the service hash by first saving once, then reuse captured value.
        when(planRepository.findById(7L)).thenReturn(Optional.of(plan(BigDecimal.TEN, false, 0)));
        var first = service.select(session.getPublicId(), key, request);
        var captor = org.mockito.ArgumentCaptor.forClass(OnboardingEntitlementIntent.class);
        verify(intentRepository).saveAndFlush(captor.capture());
        existing = captor.getValue();
        when(intentRepository.findByOnboardingSessionPublicIdAndIdempotencyKey(session.getPublicId(), key))
                .thenReturn(Optional.of(existing));

        var retry = service.select(session.getPublicId(), key, request);
        assertThat(retry.getEntitlementIntent().getIntentId()).isEqualTo(first.getEntitlementIntent().getIntentId());

        SelectOnboardingPlanRequest different = request(true);
        assertCode(different, key, "IDEMPOTENCY_CONFLICT");
    }

    @Test
    void rejectsStaleVersionAndAllowsPlanChangeBeforeProcessingStarts() {
        when(planRepository.findById(7L)).thenReturn(Optional.of(plan(BigDecimal.TEN, false, 0)));
        SelectOnboardingPlanRequest stale = request(false);
        stale.setExpectedVersion(2L);
        assertCode(stale, key("stale"), "STALE_ONBOARDING_VERSION");

        session.setState(OnboardingState.PAYMENT_PENDING);
        OnboardingEntitlementIntent previous = existingIntent("old");
        when(intentRepository.findByOnboardingSessionPublicIdAndStatus(
                session.getPublicId(), EntitlementIntentStatus.ACTIVE)).thenReturn(Optional.of(previous));
        var changed = service.select(session.getPublicId(), key("change"), request(false));
        assertThat(previous.getStatus()).isEqualTo(EntitlementIntentStatus.SUPERSEDED);
        assertThat(changed.getEntitlementIntent().getStatus()).isEqualTo(EntitlementIntentStatus.ACTIVE);
    }

    private void assertCode(SelectOnboardingPlanRequest request, String key, String code) {
        assertThatThrownBy(() -> service.select(session.getPublicId(), key, request))
                .isInstanceOfSatisfying(OnboardingException.class,
                        error -> assertThat(error.getCode()).isEqualTo(code));
    }

    private SelectOnboardingPlanRequest request(boolean trial) {
        SelectOnboardingPlanRequest request = new SelectOnboardingPlanRequest();
        request.setPlanId(7L);
        request.setBillingCycle(BillingCycle.MONTHLY);
        request.setTrialRequested(trial);
        request.setExpectedVersion(3L);
        return request;
    }

    private SubscriptionPlan plan(BigDecimal price, boolean trial, int days) {
        return SubscriptionPlan.builder().id(7L).name("Professional").price(price).currency("usd")
                .billingCycle(BillingCycle.MONTHLY).trialAvailable(trial).trialDays(days)
                .status(PlanStatus.ACTIVE).isDeleted(false).publiclyAvailableForOnboarding(true)
                .version(5L).build();
    }

    private OnboardingEntitlementIntent existingIntent(String hash) {
        SubscriptionPlan plan = plan(BigDecimal.TEN, false, 0);
        return OnboardingEntitlementIntent.builder().id(10L).publicId(UUID.randomUUID())
                .onboardingSession(session).plan(plan).planVersion(5L).planName(plan.getName())
                .billingCycle(BillingCycle.MONTHLY).currency("USD")
                .listPrice(new BigDecimal("10.0000")).discountAmount(BigDecimal.ZERO)
                .taxAmount(BigDecimal.ZERO).amountDueNow(BigDecimal.TEN).recurringAmount(BigDecimal.TEN)
                .trialGranted(false).trialDays(0).paymentRequired(true).decidedAt(LocalDateTime.now())
                .status(EntitlementIntentStatus.ACTIVE).resultingState(OnboardingState.PAYMENT_PENDING)
                .idempotencyKey(key("existing")).requestHash(hash).version(0L).build();
    }

    private String key(String suffix) {
        return "onboarding-plan-" + suffix + "-0001";
    }
}
