package nextpos.app.nextpos.service.payment;
import com.razorpay.*; import lombok.RequiredArgsConstructor; import nextpos.app.nextpos.config.RazorpayConfig; import org.json.JSONObject; import org.springframework.stereotype.Component; import java.math.*;
@Component @RequiredArgsConstructor
public class RazorpayOnboardingPaymentProvider implements OnboardingPaymentProvider {
 private final RazorpayClient client; private final RazorpayConfig config;
 public OrderResult createOrder(String receipt,BigDecimal amount,String currency) throws RazorpayException {
  if(!config.isEnabled()||config.getKey()==null||config.getSecret()==null||config.getKey().startsWith("YOUR_")||config.getSecret().startsWith("YOUR_")) throw new IllegalStateException("Razorpay provider is not configured");
  BigDecimal minor=amount.movePointRight(2); if(minor.stripTrailingZeros().scale()>0) throw new IllegalArgumentException("Amount has unsupported currency precision");
  JSONObject o=new JSONObject().put("amount",minor.longValueExact()).put("currency",currency).put("receipt",receipt).put("payment_capture",1);
  Order order=client.orders.create(o); return new OrderResult(order.get("id"),config.getKey());
 }
}
