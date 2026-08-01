package nextpos.app.nextpos.model.dto.request;
import jakarta.validation.constraints.Min; import jakarta.validation.constraints.NotNull; import lombok.*;
@Getter @NoArgsConstructor @AllArgsConstructor public class InitiateOnboardingPaymentRequest { @NotNull @Min(0) private Long expectedVersion; }
