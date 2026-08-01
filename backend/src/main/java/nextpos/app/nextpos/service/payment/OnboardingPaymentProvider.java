package nextpos.app.nextpos.service.payment;
import java.math.BigDecimal;
public interface OnboardingPaymentProvider {
 record OrderResult(String orderId,String publicKey){}
 OrderResult createOrder(String receipt,BigDecimal amount,String currency) throws Exception;
}
