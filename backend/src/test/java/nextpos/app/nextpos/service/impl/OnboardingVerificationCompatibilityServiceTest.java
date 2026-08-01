package nextpos.app.nextpos.service.impl;

import nextpos.app.nextpos.model.dto.request.VerificationValidationRequest;
import nextpos.app.nextpos.model.dto.response.OnboardingStatusResponse;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationType;
import nextpos.app.nextpos.service.interf.OnboardingService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

class OnboardingVerificationCompatibilityServiceTest {
    @Test
    void legacyValidationDelegatesToDurableSessionAndReturnsOnlyItsContext() {
        OnboardingService onboardingService = mock(OnboardingService.class);
        UUID sessionId = UUID.randomUUID();
        OnboardingStatusResponse pending = status(sessionId, OnboardingState.PENDING_VERIFICATION, 4L, null);
        OnboardingStatusResponse verified = status(sessionId, OnboardingState.EMAIL_VERIFIED, 5L, "bound-context");
        when(onboardingService.begin(argThat(request ->
                request.getEmail().equals("owner@example.test")
                        && request.getPurpose() == VerificationType.USER_REGISTRATION)))
                .thenReturn(pending);
        when(onboardingService.validate(sessionId, "123456", 4L)).thenReturn(verified);
        VerificationValidationRequest request = new VerificationValidationRequest();
        request.setEmail("owner@example.test");
        request.setVerificationType(VerificationType.USER_REGISTRATION);
        request.setToken("123456");

        var result = new OnboardingVerificationCompatibilityService(onboardingService).validate(request);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getReferenceId()).isEqualTo(sessionId.toString());
        assertThat(result.getOnboardingContext()).isEqualTo("bound-context");
        assertThat(result.getOnboardingVersion()).isEqualTo(5L);
        verify(onboardingService).begin(any());
        verify(onboardingService).validate(sessionId, "123456", 4L);
        verifyNoMoreInteractions(onboardingService);
    }

    private OnboardingStatusResponse status(UUID id, OnboardingState state, long version, String context) {
        return OnboardingStatusResponse.builder()
                .sessionId(id)
                .email("owner@example.test")
                .purpose(VerificationType.USER_REGISTRATION)
                .state(state)
                .version(version)
                .expiresAt(LocalDateTime.now().plusHours(1))
                .allowedActions(List.of())
                .onboardingContext(context)
                .build();
    }
}
