package nextpos.app.nextpos.model.dto.response;
import lombok.*; import nextpos.app.nextpos.model.entity.OnboardingPaymentIntent; import nextpos.app.nextpos.model.enums.*; import java.math.BigDecimal; import java.time.LocalDateTime; import java.util.UUID;
@Value @Builder public class OnboardingPaymentIntentResponse {
 UUID paymentIntentId; OnboardingPaymentState state; PaymentGatewayProvider provider; String providerOrderId; String checkoutKey;
 BigDecimal amount; String currency; LocalDateTime expiresAt; int attemptNumber; String failureCode; String nextRequiredAction;
 public static OnboardingPaymentIntentResponse from(OnboardingPaymentIntent p,String publicKey){return builder().paymentIntentId(p.getPublicId()).state(p.getState()).provider(p.getProvider()).providerOrderId(p.getProviderOrderId()).checkoutKey(publicKey).amount(p.getAmount()).currency(p.getCurrency()).expiresAt(p.getExpiresAt()).attemptNumber(p.getAttemptNumber()).failureCode(p.getFailureCode()).nextRequiredAction(p.getState()==OnboardingPaymentState.PAYMENT_COMPLETED?"TENANT_BOOTSTRAP":"PAYMENT").build();}
}
