package nextpos.app.nextpos.service.impl;

import nextpos.app.nextpos.exception.OnboardingException;
import nextpos.app.nextpos.model.dto.request.CreateRequest.CreateCompanyRequest;
import nextpos.app.nextpos.model.dto.response.CompanyResponse;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationType;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;
import nextpos.app.nextpos.security.onboarding.OnboardingContext;
import nextpos.app.nextpos.security.onboarding.OnboardingTokenService;
import nextpos.app.nextpos.service.interf.CompanyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OnboardingCompanyRegistrationServiceTest {
    @Mock CompanyService companyService;
    @Mock OnboardingTokenService tokenService;
    @Mock OnboardingSessionRepository sessionRepository;

    private OnboardingCompanyRegistrationService service;
    private OnboardingSession session;
    private OnboardingContext context;

    @BeforeEach
    void setUp() {
        service = new OnboardingCompanyRegistrationService(companyService, tokenService, sessionRepository);
        session = OnboardingSession.builder()
                .id(1L)
                .publicId(UUID.randomUUID())
                .normalizedEmail("owner@example.test")
                .verificationPurpose(VerificationType.USER_REGISTRATION)
                .state(OnboardingState.EMAIL_VERIFIED)
                .verifiedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(1))
                .tokenNonce(UUID.randomUUID())
                .tokenVersion(2)
                .version(0L)
                .build();
        context = new OnboardingContext(session.getPublicId(), session.getNormalizedEmail(),
                session.getVerificationPurpose(), session.getTokenNonce(), session.getTokenVersion(), null);
    }

    @Test
    void verifiedSessionCreatesOneCompanyAndRotatesContext() {
        CreateCompanyRequest request = request("OWNER@EXAMPLE.TEST");
        CompanyResponse company = CompanyResponse.builder().id(42L).email("owner@example.test").build();
        when(tokenService.verify("verified-context")).thenReturn(context);
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));
        when(companyService.createCompany(request)).thenReturn(company);
        when(tokenService.issue(session)).thenReturn("rotated-context");

        CompanyResponse result = service.create(request, "verified-context");

        assertThat(result.getId()).isEqualTo(42L);
        assertThat(result.getOnboardingToken()).isEqualTo("rotated-context");
        assertThat(session.getCompanyId()).isEqualTo(42L);
        assertThat(session.getConsumedAt()).isNotNull();
        assertThat(session.getTokenVersion()).isEqualTo(3);
        verify(sessionRepository).saveAndFlush(session);
    }

    @Test
    void rejectsEmailMismatchAndAnotherSessionsProof() {
        when(tokenService.verify("verified-context")).thenReturn(context);
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.create(request("attacker@example.test"), "verified-context"))
                .isInstanceOfSatisfying(OnboardingException.class,
                        error -> assertThat(error.getCode()).isEqualTo("INVALID_ONBOARDING_CONTEXT"));
        verifyNoInteractions(companyService);
    }

    @Test
    void rejectsReplayAfterCompanyWasAttached() {
        session.setCompanyId(42L);
        session.setConsumedAt(LocalDateTime.now());
        context = new OnboardingContext(session.getPublicId(), session.getNormalizedEmail(),
                session.getVerificationPurpose(), session.getTokenNonce(), session.getTokenVersion(), 42L);
        when(tokenService.verify("rotated-context")).thenReturn(context);
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.create(request("owner@example.test"), "rotated-context"))
                .isInstanceOfSatisfying(OnboardingException.class,
                        error -> assertThat(error.getCode()).isEqualTo("COMPANY_ALREADY_CREATED"));
        verifyNoInteractions(companyService);
    }

    @Test
    void rejectsUnverifiedOrPurposeMismatchedSession() {
        session.setState(OnboardingState.PENDING_VERIFICATION);
        when(tokenService.verify("context")).thenReturn(context);
        when(sessionRepository.findByPublicIdForUpdate(session.getPublicId())).thenReturn(Optional.of(session));
        assertThatThrownBy(() -> service.create(request("owner@example.test"), "context"))
                .isInstanceOf(OnboardingException.class);
        verifyNoInteractions(companyService);
    }

    private CreateCompanyRequest request(String email) {
        return CreateCompanyRequest.builder()
                .companyName("Example Company")
                .email(email)
                .phone("+10000000000")
                .build();
    }
}
