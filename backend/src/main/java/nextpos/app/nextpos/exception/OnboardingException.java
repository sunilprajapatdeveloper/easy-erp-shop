package nextpos.app.nextpos.exception;

import lombok.Getter;
import nextpos.app.nextpos.model.enums.OnboardingState;
import org.springframework.http.HttpStatus;

@Getter
public class OnboardingException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final boolean retryable;
    private final Long retryAfterSeconds;
    private final OnboardingState currentState;
    private final Long currentVersion;

    public OnboardingException(HttpStatus status, String code, String message,
            boolean retryable, Long retryAfterSeconds,
            OnboardingState currentState, Long currentVersion) {
        super(message);
        this.status = status;
        this.code = code;
        this.retryable = retryable;
        this.retryAfterSeconds = retryAfterSeconds;
        this.currentState = currentState;
        this.currentVersion = currentVersion;
    }

    public static OnboardingException conflict(String code, String message,
            OnboardingState state, Long version) {
        return new OnboardingException(HttpStatus.CONFLICT, code, message, false, null, state, version);
    }
}
