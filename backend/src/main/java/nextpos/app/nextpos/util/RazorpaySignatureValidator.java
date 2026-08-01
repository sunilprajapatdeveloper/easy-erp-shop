package nextpos.app.nextpos.util;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nextpos.app.nextpos.config.RazorpayConfig;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@Component
@RequiredArgsConstructor
@Slf4j
public class RazorpaySignatureValidator {

    private final RazorpayConfig razorpayConfig;

    private static final String HMAC_SHA256 = "HmacSHA256";

    public boolean isValidSignature(String payload, String actualSignature) {
        try {
            String expectedSignature = calculateHMAC(payload, razorpayConfig.getWebhookSecret());
            return MessageDigest.isEqual(expectedSignature.getBytes(StandardCharsets.US_ASCII),
                    actualSignature.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            log.error("Exception occurred during Razorpay signature validation", e);
            return false;
        }
    }

    private String calculateHMAC(String data, String secret) throws Exception {
        SecretKeySpec secretKeySpec = new SecretKeySpec(secret.getBytes(), HMAC_SHA256);
        Mac mac = Mac.getInstance(HMAC_SHA256);
        mac.init(secretKeySpec);
        byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(rawHmac);
    }

    public boolean isValidPaymentSignature(String orderId, String paymentId, String signature) {
        try {
            String expected = calculateHMAC(orderId + "|" + paymentId, razorpayConfig.getSecret());
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                    signature.getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) {
            log.warn("Payment signature validation failed");
            return false;
        }
    }
}
