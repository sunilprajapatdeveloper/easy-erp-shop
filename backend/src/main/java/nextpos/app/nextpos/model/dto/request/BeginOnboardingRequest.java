package nextpos.app.nextpos.model.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import nextpos.app.nextpos.model.enums.VerificationType;

@Data
public class BeginOnboardingRequest {
    @NotBlank
    @Email
    private String email;

    @NotNull
    private VerificationType purpose;
}
