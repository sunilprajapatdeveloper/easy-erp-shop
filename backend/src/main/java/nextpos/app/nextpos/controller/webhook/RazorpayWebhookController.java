package nextpos.app.nextpos.controller.webhook;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nextpos.app.nextpos.config.RazorpayConfig;
import nextpos.app.nextpos.model.dto.request.CreateRazorpayWebhookRequest;
import nextpos.app.nextpos.service.payment.OnboardingPaymentEventProcessor;
import nextpos.app.nextpos.util.RazorpaySignatureValidator;
import nextpos.app.nextpos.security.rate.WebhookRateLimiter;
import org.apache.commons.io.IOUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/webhooks/razorpay")
@RequiredArgsConstructor
@Slf4j
public class RazorpayWebhookController {

    private final OnboardingPaymentEventProcessor paymentEventProcessor;
    private final RazorpaySignatureValidator signatureValidator;
    private final RazorpayConfig razorpayConfig;
    private final WebhookRateLimiter rateLimiter;

    @PostMapping
    public ResponseEntity<String> handleWebhook(HttpServletRequest request,
            @RequestHeader("X-Razorpay-Signature") String razorpaySignature,
            @RequestHeader("X-Razorpay-Event-Id") String eventId) {
        if (!razorpayConfig.isEnableWebhook()) {
            log.warn("Razorpay webhook handling is disabled via config");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("Webhook disabled");
        }
        if (!rateLimiter.allow(request.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body("Rate limit exceeded");
        }

        try {
            String payload = IOUtils.toString(request.getInputStream(), StandardCharsets.UTF_8);

            if (!signatureValidator.isValidSignature(payload, razorpaySignature)) {
                log.warn("Invalid Razorpay signature");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid signature");
            }

            paymentEventProcessor.processRazorpay(eventId, payload);

            return ResponseEntity.ok("Webhook processed");
        } catch (Exception e) {
            log.warn("Razorpay webhook processing failed type={}", e.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Webhook processing failed");
        }
    }
}
