package nextpos.app.nextpos.service.impl;

import lombok.RequiredArgsConstructor;
import nextpos.app.nextpos.exception.OnboardingException;
import nextpos.app.nextpos.model.dto.request.CreateRequest.UserRegisterRequest;
import nextpos.app.nextpos.model.dto.response.JwtResponse;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;
import nextpos.app.nextpos.security.onboarding.OnboardingContext;
import nextpos.app.nextpos.security.onboarding.OnboardingTokenService;
import nextpos.app.nextpos.service.interf.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OnboardingOwnerRegistrationService {
    private final UserService userService;
    private final OnboardingTokenService tokenService;
    private final OnboardingSessionRepository sessionRepository;

    @Transactional
    public JwtResponse register(UserRegisterRequest request, String signedContext) {
        OnboardingContext context = tokenService.verify(signedContext);
        OnboardingSession session = sessionRepository.findByPublicIdForUpdate(context.sessionId())
                .orElseThrow(() -> failure("ONBOARDING_NOT_FOUND", "Onboarding session was not found", null));
        if (session.getState() != OnboardingState.EMAIL_VERIFIED
                || session.getCompanyId() == null
                || session.getAdminUserId() != null
                || !session.getNormalizedEmail().equalsIgnoreCase(request.getEmail())
                || !session.getNormalizedEmail().equals(context.email())
                || !session.getTokenNonce().equals(context.nonce())
                || !session.getTokenVersion().equals(context.tokenVersion())
                || session.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw failure("INVALID_ONBOARDING_CONTEXT", "Onboarding context is invalid", session);
        }

        JwtResponse response = userService.signup(request, session.getCompanyId());
        session.setAdminUserId(response.getUser().getId());
        // Owner creation consumes the compatibility context. Later setup uses the
        // authenticated JWT and backend tenant principal.
        session.setTokenNonce(UUID.randomUUID());
        session.setTokenVersion(session.getTokenVersion() + 1);
        sessionRepository.saveAndFlush(session);
        return response;
    }

    private static OnboardingException failure(String code, String message, OnboardingSession session) {
        return new OnboardingException(HttpStatus.CONFLICT, code, message, false, null,
                session == null ? null : session.getState(), session == null ? null : session.getVersion());
    }
}
