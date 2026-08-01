package nextpos.app.nextpos.security.onboarding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationType;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OnboardingTokenServiceTest {

    private static final String SECRET = "test-secret-that-is-at-least-thirty-two-bytes";

    @Test
    void tokenCryptographicallyBindsSessionEmailPurposeAndNonce() {
        OnboardingSessionRepository repository = mock(OnboardingSessionRepository.class);
        OnboardingSession session = verifiedSession(LocalDateTime.now().plusMinutes(5));
        when(repository.findByPublicId(session.getPublicId())).thenReturn(Optional.of(session));
        OnboardingTokenService service = new OnboardingTokenService(SECRET, 60_000, repository);
        OnboardingContext context = service.verify(service.issue(session));

        assertThat(context.sessionId()).isEqualTo(session.getPublicId());
        assertThat(context.companyId()).isEqualTo(42L);
        assertThat(context.email()).isEqualTo("owner@example.test");
        assertThat(context.purpose()).isEqualTo(VerificationType.USER_REGISTRATION);
        assertThat(context.nonce()).isEqualTo(session.getTokenNonce());
    }

    @Test
    void rejectsExpiredAndTamperedTokens() {
        // JWT timestamps are serialized with second precision; keep the expiry safely
        // behind the current second so this assertion cannot race the clock boundary.
        OnboardingSessionRepository repository = mock(OnboardingSessionRepository.class);
        OnboardingSession expiredSession = verifiedSession(LocalDateTime.now().minusSeconds(1));
        when(repository.findByPublicId(expiredSession.getPublicId())).thenReturn(Optional.of(expiredSession));
        OnboardingTokenService expiredService = new OnboardingTokenService(SECRET, -2_000, repository);
        assertThatThrownBy(() -> expiredService.verify(expiredService.issue(expiredSession)))
                .isInstanceOf(BadCredentialsException.class);

        OnboardingSession session = verifiedSession(LocalDateTime.now().plusMinutes(5));
        when(repository.findByPublicId(session.getPublicId())).thenReturn(Optional.of(session));
        OnboardingTokenService service = new OnboardingTokenService(SECRET, 60_000, repository);
        String token = service.issue(session);
        int signatureStart = token.lastIndexOf('.') + 1;
        char original = token.charAt(signatureStart);
        String tampered = token.substring(0, signatureStart)
                + (original == 'a' ? 'b' : 'a')
                + token.substring(signatureStart + 1);
        assertThatThrownBy(() -> service.verify(tampered)).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void rejectsRevokedOrRotatedContext() {
        OnboardingSessionRepository repository = mock(OnboardingSessionRepository.class);
        OnboardingSession session = verifiedSession(LocalDateTime.now().plusMinutes(5));
        OnboardingTokenService service = new OnboardingTokenService(SECRET, 60_000, repository);
        String token = service.issue(session);
        session.setTokenNonce(UUID.randomUUID());
        when(repository.findByPublicId(session.getPublicId())).thenReturn(Optional.of(session));
        assertThatThrownBy(() -> service.verify(token)).isInstanceOf(BadCredentialsException.class);

        OnboardingSession revoked = verifiedSession(LocalDateTime.now().plusMinutes(5));
        String revokedToken = service.issue(revoked);
        revoked.setState(OnboardingState.REVOKED);
        when(repository.findByPublicId(revoked.getPublicId())).thenReturn(Optional.of(revoked));
        assertThatThrownBy(() -> service.verify(revokedToken)).isInstanceOf(BadCredentialsException.class);
    }

    private OnboardingSession verifiedSession(LocalDateTime expiresAt) {
        return OnboardingSession.builder()
                .id(7L)
                .publicId(UUID.randomUUID())
                .normalizedEmail("owner@example.test")
                .verificationPurpose(VerificationType.USER_REGISTRATION)
                .state(OnboardingState.EMAIL_VERIFIED)
                .verifiedAt(LocalDateTime.now())
                .expiresAt(expiresAt)
                .tokenNonce(UUID.randomUUID())
                .tokenVersion(2)
                .companyId(42L)
                .version(1L)
                .build();
    }
}
