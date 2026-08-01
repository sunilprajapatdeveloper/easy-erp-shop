package nextpos.app.nextpos.model.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import nextpos.app.nextpos.model.enums.BillingCycle;

@Data
public class SelectOnboardingPlanRequest {
    @NotNull private Long planId;
    @NotNull private BillingCycle billingCycle;
    @NotNull private Boolean trialRequested;
    @NotNull private Long expectedVersion;
}
