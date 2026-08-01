package nextpos.app.nextpos.service.impl;

import nextpos.app.nextpos.model.dto.request.CreateRequest.UserRegisterRequest;
import nextpos.app.nextpos.model.dto.response.JwtResponse;
import nextpos.app.nextpos.model.dto.response.UserResponse;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationType;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;
import nextpos.app.nextpos.security.onboarding.OnboardingContext;
import nextpos.app.nextpos.security.onboarding.OnboardingTokenService;
import nextpos.app.nextpos.service.interf.UserService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class OnboardingOwnerRegistrationServiceTest {
    @Test
    void ownerCreationAttachesAdminAndConsumesSignedContext() {
        UserService userService = mock(UserService.class);
        OnboardingTokenService tokenService = mock(OnboardingTokenService.class);
        OnboardingSessionRepository repository = mock(OnboardingSessionRepository.class);
        UUID sessionId = UUID.randomUUID();
        UUID nonce = UUID.randomUUID();
        OnboardingSession session = OnboardingSession.builder()
                .id(1L).publicId(sessionId).normalizedEmail("owner@example.test")
                .verificationPurpose(VerificationType.USER_REGISTRATION)
                .state(OnboardingState.EMAIL_VERIFIED).companyId(42L)
                .expiresAt(LocalDateTime.now().plusHours(1))
                .tokenNonce(nonce).tokenVersion(3).version(1L).build();
        OnboardingContext context = new OnboardingContext(sessionId, "owner@example.test",
                VerificationType.USER_REGISTRATION, nonce, 3, 42L);
        UserRegisterRequest request = UserRegisterRequest.builder()
                .firstname("Tenant").lastname("Owner").email("owner@example.test").phone("+10000000000").build();
        JwtResponse jwt = JwtResponse.builder().token("jwt")
                .user(UserResponse.builder().id(99L).email("owner@example.test").build()).build();
        when(tokenService.verify("context")).thenReturn(context);
        when(repository.findByPublicIdForUpdate(sessionId)).thenReturn(Optional.of(session));
        when(userService.signup(request, 42L)).thenReturn(jwt);

        JwtResponse result = new OnboardingOwnerRegistrationService(userService, tokenService, repository)
                .register(request, "context");

        assertThat(result).isSameAs(jwt);
        assertThat(session.getAdminUserId()).isEqualTo(99L);
        assertThat(session.getTokenVersion()).isEqualTo(4);
        assertThat(session.getTokenNonce()).isNotEqualTo(nonce);
        verify(repository).saveAndFlush(session);
    }
}
