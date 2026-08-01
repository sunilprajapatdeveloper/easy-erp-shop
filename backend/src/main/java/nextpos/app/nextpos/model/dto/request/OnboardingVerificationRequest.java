package nextpos.app.nextpos.model.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OnboardingVerificationRequest {
    @NotNull
    private Long expectedVersion;
}
