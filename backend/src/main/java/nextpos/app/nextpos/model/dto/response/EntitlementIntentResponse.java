package nextpos.app.nextpos.model.dto.response;

import lombok.Builder;
import lombok.Value;
import nextpos.app.nextpos.model.entity.OnboardingEntitlementIntent;
import nextpos.app.nextpos.model.enums.BillingCycle;
import nextpos.app.nextpos.model.enums.EntitlementIntentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Value
@Builder
public class EntitlementIntentResponse {
    UUID intentId;
    Long planId;
    Long planVersion;
    String planName;
    BillingCycle billingCycle;
    String currency;
    BigDecimal listPrice;
    BigDecimal discountAmount;
    BigDecimal taxAmount;
    BigDecimal amountDueNow;
    BigDecimal recurringAmount;
    boolean trialGranted;
    int trialDays;
    LocalDateTime trialStartAt;
    LocalDateTime trialEndAt;
    boolean paymentRequired;
    LocalDateTime decidedAt;
    EntitlementIntentStatus status;

    public static EntitlementIntentResponse from(OnboardingEntitlementIntent intent) {
        return EntitlementIntentResponse.builder()
                .intentId(intent.getPublicId())
                .planId(intent.getPlan().getId())
                .planVersion(intent.getPlanVersion())
                .planName(intent.getPlanName())
                .billingCycle(intent.getBillingCycle())
                .currency(intent.getCurrency())
                .listPrice(intent.getListPrice())
                .discountAmount(intent.getDiscountAmount())
                .taxAmount(intent.getTaxAmount())
                .amountDueNow(intent.getAmountDueNow())
                .recurringAmount(intent.getRecurringAmount())
                .trialGranted(intent.isTrialGranted())
                .trialDays(intent.getTrialDays())
                .trialStartAt(intent.getTrialStartAt())
                .trialEndAt(intent.getTrialEndAt())
                .paymentRequired(intent.isPaymentRequired())
                .decidedAt(intent.getDecidedAt())
                .status(intent.getStatus())
                .build();
    }
}
