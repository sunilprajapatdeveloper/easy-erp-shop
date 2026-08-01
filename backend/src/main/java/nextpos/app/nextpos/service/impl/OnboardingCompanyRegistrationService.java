package nextpos.app.nextpos.service.impl;

import lombok.RequiredArgsConstructor;
import nextpos.app.nextpos.exception.OnboardingException;
import nextpos.app.nextpos.model.dto.request.CreateRequest.CreateCompanyRequest;
import nextpos.app.nextpos.model.dto.response.CompanyResponse;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;
import nextpos.app.nextpos.security.onboarding.OnboardingContext;
import nextpos.app.nextpos.security.onboarding.OnboardingTokenService;
import nextpos.app.nextpos.service.interf.CompanyService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OnboardingCompanyRegistrationService {
    private final CompanyService companyService;
    private final OnboardingTokenService tokenService;
    private final OnboardingSessionRepository sessionRepository;

    @Transactional
    public CompanyResponse create(CreateCompanyRequest request, String signedContext) {
        OnboardingContext context = tokenService.verify(signedContext);
        OnboardingSession session = sessionRepository.findByPublicIdForUpdate(context.sessionId())
                .orElseThrow(() -> failure("ONBOARDING_NOT_FOUND", "Onboarding session was not found", null));
        validateContext(session, context, request.getEmail());

        if (session.getCompanyId() != null) {
            throw failure("COMPANY_ALREADY_CREATED", "Company has already been created for this onboarding session",
                    session);
        }

        CompanyResponse company = companyService.createCompany(request);
        LocalDateTime now = LocalDateTime.now();
        session.setCompanyId(company.getId());
        session.setConsumedAt(now);
        session.setTokenNonce(UUID.randomUUID());
        session.setTokenVersion(session.getTokenVersion() + 1);
        session.setLastFailureCode(null);
        sessionRepository.saveAndFlush(session);
        company.setOnboardingToken(tokenService.issue(session));
        return company;
    }

    private void validateContext(OnboardingSession session, OnboardingContext context, String requestEmail) {
        String normalizedRequestEmail = requestEmail.trim().toLowerCase(Locale.ROOT);
        if (session.getState() != OnboardingState.EMAIL_VERIFIED
                || !session.getNormalizedEmail().equals(normalizedRequestEmail)
                || !session.getNormalizedEmail().equals(context.email())
                || session.getVerificationPurpose() != context.purpose()
                || !session.getTokenNonce().equals(context.nonce())
                || !session.getTokenVersion().equals(context.tokenVersion())
                || session.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw failure("INVALID_ONBOARDING_CONTEXT", "Onboarding context is invalid", session);
        }
    }

    private static OnboardingException failure(String code, String message, OnboardingSession session) {
        return new OnboardingException(HttpStatus.CONFLICT, code, message, false, null,
                session == null ? null : session.getState(), session == null ? null : session.getVersion());
    }
}
