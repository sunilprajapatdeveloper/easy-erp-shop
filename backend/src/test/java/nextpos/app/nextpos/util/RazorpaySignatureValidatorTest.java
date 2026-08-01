package nextpos.app.nextpos.util;
import nextpos.app.nextpos.config.RazorpayConfig; import org.junit.jupiter.api.Test; import javax.crypto.Mac; import javax.crypto.spec.SecretKeySpec; import java.nio.charset.StandardCharsets; import java.util.HexFormat; import static org.assertj.core.api.Assertions.assertThat;
class RazorpaySignatureValidatorTest {
 @Test void verifiesWebhookWithDedicatedSecretAndRejectsTampering() throws Exception {RazorpayConfig c=new RazorpayConfig();c.setSecret("api-secret");c.setWebhookSecret("webhook-secret");var v=new RazorpaySignatureValidator(c);String body="{\"event\":\"payment.captured\"}";String signature=hmac(body,"webhook-secret");assertThat(v.isValidSignature(body,signature)).isTrue();assertThat(v.isValidSignature(body+"x",signature)).isFalse();}
 private String hmac(String value,String secret)throws Exception{Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));}
}
