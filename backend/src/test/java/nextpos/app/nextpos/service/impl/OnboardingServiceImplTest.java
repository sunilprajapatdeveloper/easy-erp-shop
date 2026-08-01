package nextpos.app.nextpos.service.impl;

import nextpos.app.nextpos.config.VerificationProperties;
import nextpos.app.nextpos.exception.OnboardingException;
import nextpos.app.nextpos.model.dto.request.BeginOnboardingRequest;
import nextpos.app.nextpos.model.entity.EmailVerification;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationStatus;
import nextpos.app.nextpos.model.enums.VerificationType;
import nextpos.app.nextpos.repository.EmailVerificationRepository;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;
import nextpos.app.nextpos.security.onboarding.OnboardingTokenService;
import nextpos.app.nextpos.service.queue.VerificationQueuePublisher;
import nextpos.app.nextpos.util.TokenGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.read.ListAppender;
import org.slf4j.LoggerFactory;

@ExtendWith(MockitoExtension.class)
class OnboardingServiceImplTest {
    @Mock OnboardingSessionRepository sessionRepository;
    @Mock nextpos.app.nextpos.repository.OnboardingEntitlementIntentRepository entitlementIntentRepository;
    @Mock nextpos.app.nextpos.repository.OnboardingPaymentIntentRepository paymentIntentRepository;
    @Mock EmailVerificationRepository verificationRepository;
    @Mock VerificationQueuePublisher queuePublisher;
    @Mock TokenGenerator tokenGenerator;
    @Mock OnboardingTokenService tokenService;

    private VerificationProperties properties;
    private BCryptPasswordEncoder encoder;
    private OnboardingServiceImpl service;

    @BeforeEach
    void setUp() {
        properties = new VerificationProperties();
        encoder = new BCryptPasswordEncoder(4);
        service = new OnboardingServiceImpl(sessionRepository, entitlementIntentRepository,
                paymentIntentRepository,
                verificationRepository, queuePublisher,
                tokenGenerator, encoder, properties, tokenService);
        lenient().when(sessionRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            OnboardingSession session = invocation.getArgument(0);
            if (session.getPublicId() == null) session.setPublicId(UUID.randomUUID());
            if (session.getTokenNonce() == null) session.setTokenNonce(UUID.randomUUID());
            if (session.getVersion() == null) session.setVersion(0L);
            return session;
        });
    }

    @Test
    void beginNormalizesEmailAndReturnsExistingActiveSessionIdempotently() {
        OnboardingSession existing = session(OnboardingState.PENDING_VERIFICATION);
        when(sessionRepository.findActiveForUpdate("owner@example.test", VerificationType.USER_REGISTRATION,
                java.util.Set.of(OnboardingState.PENDING_VERIFICATION, OnboardingState.EMAIL_VERIFIED)))
                .thenReturn(Optional.of(existing));

        var response = service.begin(beginRequest("  Owner@Example.Test "));

        assertThat(response.getSessionId()).isEqualTo(existing.getPublicId());
        assertThat(response.getEmail()).isEqualTo("owner@example.test");
        verify(sessionRepository).acquireRegistrationLock("owner@example.test|USER_REGISTRATION");
        verify(sessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void requestStoresOnlyHashAndQueuesOtpWithoutLoggingIt() {
        Logger logger = (Logger) LoggerFactory.getLogger(OnboardingServiceImpl.class);
        ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
        OnboardingSession session = session(OnboardingState.PENDING_VERIFICATION);
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));
        when(verificationRepository.findBySessionPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.empty());
        when(tokenGenerator.generateNumericOTP(6)).thenReturn("123456");

        service.requestVerification(session.getPublicId(), 0L, false);

        var captor = org.mockito.ArgumentCaptor.forClass(EmailVerification.class);
        verify(verificationRepository).save(captor.capture());
        assertThat(captor.getValue().getTokenHash()).isNotEqualTo("123456");
        assertThat(encoder.matches("123456", captor.getValue().getTokenHash())).isTrue();
        verify(queuePublisher).publishVerificationEmail(any(), eq("owner@example.test"), eq("123456"),
                eq(VerificationType.USER_REGISTRATION), any());
        assertThat(logs.list).extracting(event -> event.getFormattedMessage())
                .noneMatch(message -> message.contains("123456"));
        logger.detachAppender(logs);
    }

    @Test
    void successfulValidationConsumesChallengeOnceAndIssuesBoundContext() {
        OnboardingSession session = session(OnboardingState.PENDING_VERIFICATION);
        EmailVerification challenge = challenge(session, "123456", 0, 5);
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));
        when(verificationRepository.findBySessionPublicIdForUpdate(session.getPublicId()))
                .thenReturn(Optional.of(challenge));
        when(tokenService.issue(session)).thenReturn("signed-context");

        var response = service.validate(session.getPublicId(), "123456", 0L);

        assertThat(response.getState()).isEqualTo(OnboardingState.EMAIL_VERIFIED);
        assertThat(response.getOnboardingContext()).isEqualTo("signed-context");
        assertThat(challenge.getStatus()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(session.getVerifiedAt()).isNotNull();
    }

    @Test
    void invalidOtpAtomicallyLocksAtMaximumAttempt() {
        OnboardingSession session = session(OnboardingState.PENDING_VERIFICATION);
        EmailVerification challenge = challenge(session, "123456", 4, 5);
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));
        when(verificationRepository.findBySessionPublicIdForUpdate(session.getPublicId()))
                .thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> service.validate(session.getPublicId(), "000000", 0L))
                .isInstanceOfSatisfying(OnboardingException.class,
                        error -> assertThat(error.getCode()).isEqualTo("VERIFICATION_LOCKED"));
        assertThat(session.getState()).isEqualTo(OnboardingState.LOCKED);
        assertThat(challenge.getStatus()).isEqualTo(VerificationStatus.LOCKED);
        assertThat(challenge.getAttemptCount()).isEqualTo(5);
    }

    @Test
    void expiredOtpCanBeReplacedWhileSessionRemainsResumable() {
        OnboardingSession session = session(OnboardingState.PENDING_VERIFICATION);
        EmailVerification challenge = challenge(session, "123456", 0, 5);
        challenge.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));
        when(verificationRepository.findBySessionPublicIdForUpdate(session.getPublicId()))
                .thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> service.validate(session.getPublicId(), "123456", 0L))
                .isInstanceOfSatisfying(OnboardingException.class,
                        error -> assertThat(error.getCode()).isEqualTo("VERIFICATION_EXPIRED"));
        assertThat(session.getState()).isEqualTo(OnboardingState.PENDING_VERIFICATION);
        assertThat(challenge.getStatus()).isEqualTo(VerificationStatus.EXPIRED);
    }

    @Test
    void rejectsStaleVersionAndIllegalTransition() {
        OnboardingSession stale = session(OnboardingState.PENDING_VERIFICATION);
        stale.setVersion(3L);
        when(sessionRepository.findByPublicIdForUpdate(stale.getPublicId())).thenReturn(Optional.of(stale));
        assertThatThrownBy(() -> service.requestVerification(stale.getPublicId(), 2L, false))
                .isInstanceOfSatisfying(OnboardingException.class,
                        error -> assertThat(error.getCode()).isEqualTo("STALE_ONBOARDING_VERSION"));

        OnboardingSession verified = session(OnboardingState.EMAIL_VERIFIED);
        when(sessionRepository.findByPublicIdForUpdate(verified.getPublicId())).thenReturn(Optional.of(verified));
        assertThatThrownBy(() -> service.requestVerification(verified.getPublicId(), 0L, false))
                .isInstanceOfSatisfying(OnboardingException.class,
                        error -> assertThat(error.getCode()).isEqualTo("ILLEGAL_ONBOARDING_TRANSITION"));
    }

    @Test
    void expiresSessionAuthoritativelyOnResume() {
        OnboardingSession session = session(OnboardingState.PENDING_VERIFICATION);
        session.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));

        var response = service.status(session.getPublicId());

        assertThat(response.getState()).isEqualTo(OnboardingState.EXPIRED);
        assertThat(response.getAllowedActions()).isEmpty();
        assertThat(session.getTerminalAt()).isNotNull();
    }

    @Test
    void resendDuringCooldownReturnsStableRetryInformation() {
        OnboardingSession session = session(OnboardingState.PENDING_VERIFICATION);
        EmailVerification challenge = challenge(session, "123456", 0, 5);
        challenge.setCreatedAt(LocalDateTime.now());
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));
        when(verificationRepository.findBySessionPublicIdForUpdate(session.getPublicId()))
                .thenReturn(Optional.of(challenge));

        assertThatThrownBy(() -> service.requestVerification(session.getPublicId(), 0L, true))
                .isInstanceOfSatisfying(OnboardingException.class, error -> {
                    assertThat(error.getCode()).isEqualTo("VERIFICATION_COOLDOWN");
                    assertThat(error.isRetryable()).isTrue();
                    assertThat(error.getRetryAfterSeconds()).isPositive();
                });
    }

    private BeginOnboardingRequest beginRequest(String email) {
        BeginOnboardingRequest request = new BeginOnboardingRequest();
        request.setEmail(email);
        request.setPurpose(VerificationType.USER_REGISTRATION);
        return request;
    }

    private OnboardingSession session(OnboardingState state) {
        return OnboardingSession.builder()
                .id(1L)
                .publicId(UUID.randomUUID())
                .normalizedEmail("owner@example.test")
                .verificationPurpose(VerificationType.USER_REGISTRATION)
                .state(state)
                .expiresAt(LocalDateTime.now().plusHours(1))
                .tokenNonce(UUID.randomUUID())
                .tokenVersion(1)
                .requestCount(0)
                .validationAttemptCount(0)
                .version(0L)
                .build();
    }

    private EmailVerification challenge(OnboardingSession session, String otp, int attempts, int maxAttempts) {
        return EmailVerification.builder()
                .id(UUID.randomUUID())
                .onboardingSession(session)
                .email(session.getNormalizedEmail())
                .verificationType(session.getVerificationPurpose())
                .tokenHash(encoder.encode(otp))
                .status(VerificationStatus.PENDING)
                .createdAt(LocalDateTime.now().minusMinutes(1))
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .attemptCount(attempts)
                .maxAttempts(maxAttempts)
                .version(0L)
                .build();
    }
}
