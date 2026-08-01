package nextpos.app.nextpos.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class ValidateOnboardingVerificationRequest {
    @NotBlank
    @Pattern(regexp = "\\d{6}", message = "token must contain six digits")
    private String token;

    @NotNull
    private Long expectedVersion;
}
