package nextpos.app.nextpos.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nextpos.app.nextpos.config.VerificationProperties;
import nextpos.app.nextpos.exception.OnboardingException;
import nextpos.app.nextpos.model.dto.request.BeginOnboardingRequest;
import nextpos.app.nextpos.model.dto.response.OnboardingStatusResponse;
import nextpos.app.nextpos.model.entity.EmailVerification;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationStatus;
import nextpos.app.nextpos.model.enums.VerificationType;
import nextpos.app.nextpos.repository.EmailVerificationRepository;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;
import nextpos.app.nextpos.repository.OnboardingEntitlementIntentRepository;
import nextpos.app.nextpos.security.onboarding.OnboardingTokenService;
import nextpos.app.nextpos.security.context.UserContext;
import nextpos.app.nextpos.service.interf.OnboardingService;
import nextpos.app.nextpos.service.queue.VerificationQueuePublisher;
import nextpos.app.nextpos.util.TokenGenerator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OnboardingServiceImpl implements OnboardingService {
    private static final Set<OnboardingState> ACTIVE_STATES =
            Set.of(OnboardingState.PENDING_VERIFICATION, OnboardingState.EMAIL_VERIFIED);
    private static final Duration SESSION_LIFETIME = Duration.ofHours(24);

    private final OnboardingSessionRepository sessionRepository;
    private final OnboardingEntitlementIntentRepository entitlementIntentRepository;
    private final nextpos.app.nextpos.repository.OnboardingPaymentIntentRepository paymentIntentRepository;
    private final EmailVerificationRepository verificationRepository;
    private final VerificationQueuePublisher queuePublisher;
    private final TokenGenerator tokenGenerator;
    private final BCryptPasswordEncoder passwordEncoder;
    private final VerificationProperties properties;
    private final OnboardingTokenService tokenService;

    @Override
    @Transactional
    public OnboardingStatusResponse begin(BeginOnboardingRequest request) {
        requireRegistrationPurpose(request.getPurpose());
        String email = normalizeEmail(request.getEmail());
        LocalDateTime now = LocalDateTime.now();
        sessionRepository.acquireRegistrationLock(email + "|" + request.getPurpose().name());

        var active = sessionRepository.findActiveForUpdate(email, request.getPurpose(), ACTIVE_STATES);
        if (active.isPresent()) {
            OnboardingSession existing = active.get();
            expireIfNecessary(existing, now);
            if (!existing.getState().isTerminal()) {
                return response(existing, null, null);
            }
            sessionRepository.flush();
        }

        OnboardingSession session = OnboardingSession.builder()
                .normalizedEmail(email)
                .verificationPurpose(request.getPurpose())
                .state(OnboardingState.PENDING_VERIFICATION)
                .expiresAt(now.plus(SESSION_LIFETIME))
                .createdAt(now)
                .updatedAt(now)
                .build();
        try {
            return response(sessionRepository.saveAndFlush(session), null, null);
        } catch (DataIntegrityViolationException conflict) {
            return sessionRepository.findActiveForUpdate(email, request.getPurpose(), ACTIVE_STATES)
                    .map(value -> response(value, null, null))
                    .orElseThrow(() -> conflict("ONBOARDING_BEGIN_CONFLICT", "Unable to begin onboarding safely", null));
        }
    }

    @Override
    @Transactional
    public OnboardingStatusResponse requestVerification(UUID sessionId, long expectedVersion, boolean resend) {
        OnboardingSession session = lockedSession(sessionId);
        requireVersion(session, expectedVersion);
        requirePending(session);
        LocalDateTime now = LocalDateTime.now();
        expireIfNecessary(session, now);
        requirePending(session);

        EmailVerification current = verificationRepository.findBySessionPublicIdForUpdate(sessionId).orElse(null);
        if (current != null && current.getStatus() == VerificationStatus.PENDING) {
            long remaining = Duration.between(now, current.getCreatedAt().plus(properties.getSecurity().getCooldownPeriod()))
                    .getSeconds();
            if (remaining > 0) {
                throw new OnboardingException(HttpStatus.TOO_MANY_REQUESTS, "VERIFICATION_COOLDOWN",
                        "A verification was sent recently", true, remaining, session.getState(), session.getVersion());
            }
            current.setStatus(VerificationStatus.REVOKED);
            // One challenge per session is a database invariant. Reuse the row for resends.
        }

        if (session.getRequestCount() >= properties.getSecurity().getMaxRequestsPerHour()) {
            throw new OnboardingException(HttpStatus.TOO_MANY_REQUESTS, "VERIFICATION_RATE_LIMITED",
                    "Verification request limit reached", true, 3600L,
                    session.getState(), session.getVersion());
        }

        String rawOtp = tokenGenerator.generateNumericOTP(6);
        Duration challengeLifetime = properties.getToken().getDefaultExpiry();
        EmailVerification challenge = current == null ? new EmailVerification() : current;
        challenge.setOnboardingSession(session);
        challenge.setEmail(session.getNormalizedEmail());
        challenge.setVerificationType(session.getVerificationPurpose());
        challenge.setTokenHash(passwordEncoder.encode(rawOtp));
        challenge.setStatus(VerificationStatus.PENDING);
        challenge.setCreatedAt(now);
        challenge.setExpiresAt(now.plus(challengeLifetime));
        challenge.setAttemptCount(0);
        challenge.setMaxAttempts(properties.getToken().getDefaultMaxAttempts());
        challenge.setLastAttemptAt(null);
        challenge.setVerifiedAt(null);
        verificationRepository.save(challenge);

        session.setRequestCount(session.getRequestCount() + 1);
        session.setLastAttemptAt(now);
        session.setLastFailureCode(null);
        sessionRepository.saveAndFlush(session);

        queuePublisher.publishVerificationEmail(challenge.getId(), session.getNormalizedEmail(), rawOtp,
                session.getVerificationPurpose(), challengeLifetime);
        log.info("Onboarding verification queued sessionId={} resend={}", session.getPublicId(), resend);
        return response(session, null, null);
    }

    @Override
    @Transactional(noRollbackFor = OnboardingException.class)
    public OnboardingStatusResponse validate(UUID sessionId, String token, long expectedVersion) {
        OnboardingSession session = lockedSession(sessionId);
        requireVersion(session, expectedVersion);
        requirePending(session);
        LocalDateTime now = LocalDateTime.now();
        expireIfNecessary(session, now);
        requirePending(session);

        EmailVerification challenge = verificationRepository.findBySessionPublicIdForUpdate(sessionId)
                .orElseThrow(() -> conflict("VERIFICATION_NOT_REQUESTED", "No active verification exists", session));
        if (challenge.getStatus() != VerificationStatus.PENDING) {
            throw conflict("VERIFICATION_NOT_ACTIVE", "Verification is not active", session);
        }
        if (challenge.getExpiresAt().isBefore(now)) {
            challenge.setStatus(VerificationStatus.EXPIRED);
            session.setLastFailureCode("VERIFICATION_EXPIRED");
            throw new OnboardingException(HttpStatus.GONE, "VERIFICATION_EXPIRED",
                    "Verification has expired", false, null, session.getState(), session.getVersion());
        }

        challenge.setAttemptCount(challenge.getAttemptCount() + 1);
        challenge.setLastAttemptAt(now);
        session.setValidationAttemptCount(session.getValidationAttemptCount() + 1);
        session.setLastAttemptAt(now);

        if (!passwordEncoder.matches(token, challenge.getTokenHash())) {
            session.setLastFailureCode("INVALID_OTP");
            if (challenge.getAttemptCount() >= challenge.getMaxAttempts()) {
                challenge.setStatus(VerificationStatus.LOCKED);
                session.setState(OnboardingState.LOCKED);
                session.setLockedAt(now);
                session.setTerminalAt(now);
                throw new OnboardingException(HttpStatus.LOCKED, "VERIFICATION_LOCKED",
                        "Verification attempt limit reached", false, null,
                        session.getState(), session.getVersion());
            }
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "INVALID_OTP",
                    "Verification code is invalid", true, null, session.getState(), session.getVersion());
        }

        challenge.setStatus(VerificationStatus.VERIFIED);
        challenge.setVerifiedAt(now);
        session.setState(OnboardingState.EMAIL_VERIFIED);
        session.setVerifiedAt(now);
        session.setLastFailureCode(null);
        session.setTokenNonce(UUID.randomUUID());
        session.setTokenVersion(session.getTokenVersion() + 1);
        verificationRepository.save(challenge);
        sessionRepository.saveAndFlush(session);
        String context = tokenService.issue(session);
        log.info("Onboarding email verified sessionId={} purpose={}", sessionId, session.getVerificationPurpose());
        return response(session, context, null);
    }

    @Override
    @Transactional
    public OnboardingStatusResponse status(UUID sessionId) {
        OnboardingSession session = lockedSession(sessionId);
        expireIfNecessary(session, LocalDateTime.now());
        sessionRepository.saveAndFlush(session);
        return response(session, null, null);
    }

    @Override
    @Transactional
    public OnboardingStatusResponse current() {
        Long companyId = UserContext.getCurrentCompanyId();
        Long userId = UserContext.getCurrentUserId();
        OnboardingSession session = sessionRepository
                .findFirstByCompanyIdAndAdminUserIdOrderByCreatedAtDesc(companyId, userId)
                .orElseThrow(() -> new OnboardingException(HttpStatus.NOT_FOUND, "ONBOARDING_NOT_FOUND",
                        "No onboarding session belongs to the authenticated company owner",
                        false, null, null, null));
        expireIfNecessary(session, LocalDateTime.now());
        sessionRepository.saveAndFlush(session);
        return response(session, null, null);
    }

    @Override
    @Transactional
    public OnboardingStatusResponse revoke(UUID sessionId, long expectedVersion) {
        OnboardingSession session = lockedSession(sessionId);
        requireVersion(session, expectedVersion);
        if (session.getState().isTerminal()) return response(session, null, null);
        LocalDateTime now = LocalDateTime.now();
        session.setState(OnboardingState.REVOKED);
        session.setRevokedAt(now);
        session.setTerminalAt(now);
        session.setTokenNonce(UUID.randomUUID());
        session.setTokenVersion(session.getTokenVersion() + 1);
        verificationRepository.findBySessionPublicIdForUpdate(sessionId).ifPresent(challenge -> {
            if (challenge.getStatus() == VerificationStatus.PENDING) challenge.setStatus(VerificationStatus.REVOKED);
        });
        sessionRepository.saveAndFlush(session);
        return response(session, null, null);
    }

    private OnboardingSession lockedSession(UUID id) {
        return sessionRepository.findByPublicIdForUpdate(id)
                .orElseThrow(() -> new OnboardingException(HttpStatus.NOT_FOUND, "ONBOARDING_NOT_FOUND",
                        "Onboarding session was not found", false, null, null, null));
    }

    private void requireVersion(OnboardingSession session, long expected) {
        if (!Long.valueOf(expected).equals(session.getVersion())) {
            throw conflict("STALE_ONBOARDING_VERSION", "Onboarding state has changed", session);
        }
    }

    private void requirePending(OnboardingSession session) {
        if (session.getState() != OnboardingState.PENDING_VERIFICATION) {
            throw conflict("ILLEGAL_ONBOARDING_TRANSITION", "Action is not allowed in the current state", session);
        }
    }

    private void expireIfNecessary(OnboardingSession session, LocalDateTime now) {
        if (!session.getState().isTerminal() && session.getExpiresAt().isBefore(now)) {
            session.setState(OnboardingState.EXPIRED);
            session.setExpiredAt(now);
            session.setTerminalAt(now);
            session.setLastFailureCode("ONBOARDING_EXPIRED");
            session.setTokenNonce(UUID.randomUUID());
            session.setTokenVersion(session.getTokenVersion() + 1);
        }
    }

    private OnboardingStatusResponse response(OnboardingSession session, String context, Long retryAfter) {
        var paymentEntity = paymentIntentRepository
                .findFirstByOnboardingSessionPublicIdOrderByCreatedAtDesc(session.getPublicId());
        List<String> actions = switch (session.getState()) {
            case PENDING_VERIFICATION -> List.of("REQUEST_VERIFICATION", "VALIDATE_VERIFICATION", "REVOKE");
            case EMAIL_VERIFIED -> List.of("CREATE_COMPANY", "RESUME", "REVOKE");
            case PLAN_SELECTED -> List.of("RESUME");
            case PAYMENT_PENDING -> paymentEntity.isPresent()
                    ? List.of("RETRY_PAYMENT", "RESUME")
                    : List.of("RESELECT_PLAN", "START_PAYMENT", "RESUME");
            case PAYMENT_COMPLETED -> List.of("START_TENANT_BOOTSTRAP", "RESUME");
            case TENANT_BOOTSTRAPPING -> paymentEntity.isPresent()
                    ? List.of("START_TENANT_BOOTSTRAP", "RESUME")
                    : List.of("RESELECT_PLAN", "START_TENANT_BOOTSTRAP", "RESUME");
            default -> List.of();
        };
        String next = switch (session.getState()) {
            case PENDING_VERIFICATION -> "VERIFY_EMAIL";
            case EMAIL_VERIFIED -> session.getCompanyId() == null ? "CREATE_COMPANY" : "CREATE_ADMIN";
            case PLAN_SELECTED -> "COMMERCIAL_DECISION";
            case PAYMENT_PENDING -> "PAYMENT";
            case PAYMENT_COMPLETED -> "TENANT_BOOTSTRAP";
            case TENANT_BOOTSTRAPPING -> "TENANT_BOOTSTRAP";
            default -> null;
        };
        var entitlement = entitlementIntentRepository
                .findByOnboardingSessionPublicIdAndStatus(session.getPublicId(),
                        nextpos.app.nextpos.model.enums.EntitlementIntentStatus.ACTIVE)
                .map(nextpos.app.nextpos.model.dto.response.EntitlementIntentResponse::from)
                .orElse(null);
        var payment = paymentEntity
                .map(value -> nextpos.app.nextpos.model.dto.response.OnboardingPaymentIntentResponse.from(value,
                        null))
                .orElse(null);
        return OnboardingStatusResponse.builder()
                .sessionId(session.getPublicId())
                .email(session.getNormalizedEmail())
                .purpose(session.getVerificationPurpose())
                .state(session.getState())
                .version(session.getVersion())
                .expiresAt(session.getExpiresAt())
                .allowedActions(actions)
                .nextRequiredAction(next)
                .retryable(retryAfter != null)
                .retryAfterSeconds(retryAfter)
                .onboardingContext(context)
                .entitlementIntent(entitlement)
                .paymentIntent(payment)
                .build();
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static void requireRegistrationPurpose(VerificationType purpose) {
        if (purpose != VerificationType.USER_REGISTRATION) {
            throw new OnboardingException(HttpStatus.BAD_REQUEST, "UNSUPPORTED_ONBOARDING_PURPOSE",
                    "Purpose is not supported for onboarding", false, null, null, null);
        }
    }

    private static OnboardingException conflict(String code, String message, OnboardingSession session) {
        return OnboardingException.conflict(code, message,
                session == null ? null : session.getState(), session == null ? null : session.getVersion());
    }
}
