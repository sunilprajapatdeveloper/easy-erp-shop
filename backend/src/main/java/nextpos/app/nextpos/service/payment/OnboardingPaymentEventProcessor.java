package nextpos.app.nextpos.service.payment;

import com.fasterxml.jackson.databind.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nextpos.app.nextpos.exception.OnboardingException;
import nextpos.app.nextpos.model.entity.*;
import nextpos.app.nextpos.model.enums.*;
import nextpos.app.nextpos.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class OnboardingPaymentEventProcessor {
    private final ObjectMapper mapper;
    private final ProviderEventLedgerRepository events;
    private final OnboardingPaymentIntentRepository payments;
    private final OnboardingSessionRepository sessions;
    private final TransactionalOutboxRepository outbox;

    @Transactional
    public void processRazorpay(String eventId, String payload) {
        if (eventId == null || eventId.isBlank())
            throw fail("PROVIDER_EVENT_ID_MISSING", "Provider event identifier is required");
        if (events.existsByProviderAndProviderEventId(PaymentGatewayProvider.RAZORPAY, eventId))
            return;
        try {
            JsonNode root = mapper.readTree(payload), payment = root.path("payload").path("payment").path("entity");
            String type = root.path("event").asText();
            String orderId = payment.path("order_id").asText(null);
            var ledger = ProviderEventLedger.builder().provider(PaymentGatewayProvider.RAZORPAY)
                    .providerEventId(eventId).eventType(type).payloadHash(sha(payload)).providerOrderId(orderId)
                    .outcome("RECEIVED").receivedAt(LocalDateTime.now()).build();
            events.saveAndFlush(ledger);
            var intent = payments.findByProviderOrderId(orderId)
                    .orElseThrow(() -> fail("PROVIDER_ORDER_UNKNOWN", "Provider order is not recognized"));
            ledger.setPaymentIntent(intent);
            if (intent.getState() == OnboardingPaymentState.PAYMENT_COMPLETED) {
                ledger.setOutcome("DUPLICATE_COMPLETION");
                ledger.setProcessedAt(LocalDateTime.now());
                return;
            }
            long providerMinor = payment.path("amount").asLong(-1);
            long expected = intent.getAmount().movePointRight(2).longValueExact();
            if (providerMinor != expected)
                throw fail("PAYMENT_AMOUNT_MISMATCH", "Provider amount does not match payment intent");
            if (!intent.getCurrency().equalsIgnoreCase(payment.path("currency").asText()))
                throw fail("PAYMENT_CURRENCY_MISMATCH", "Provider currency does not match payment intent");
            LocalDateTime now = LocalDateTime.now();
            if ("payment.captured".equals(type) && "captured".equalsIgnoreCase(payment.path("status").asText())) {
                intent.setProviderPaymentId(payment.path("id").asText());
                intent.setState(OnboardingPaymentState.PAYMENT_COMPLETED);
                intent.setCompletedAt(now);
                var session = sessions.findByPublicIdForUpdate(intent.getOnboardingSession().getPublicId())
                        .orElseThrow();
                if (session.getState() != OnboardingState.PAYMENT_PENDING)
                    throw fail("INVALID_PAYMENT_STATE_TRANSITION", "Onboarding is not awaiting payment");
                session.setState(OnboardingState.TENANT_BOOTSTRAPPING);
                sessions.save(session);
                addOutbox(intent, "ONBOARDING_PAYMENT_COMPLETED");
                ledger.setOutcome("PROCESSED");
            } else if ("payment.failed".equals(type)) {
                intent.setState(OnboardingPaymentState.PAYMENT_FAILED);
                intent.setFailedAt(now);
                intent.setFailureCode("PROVIDER_PAYMENT_FAILED");
                addOutbox(intent, "ONBOARDING_PAYMENT_FAILED");
                ledger.setOutcome("PROCESSED");
            } else {
                ledger.setOutcome("IGNORED_OUT_OF_ORDER");
            }
            ledger.setProcessedAt(now);
            payments.save(intent);
            events.save(ledger);
        } catch (OnboardingException e) {
            throw e;
        } catch (Exception e) {
            throw fail("PROVIDER_EVENT_INVALID", "Provider event could not be processed");
        }
    }

    private void addOutbox(OnboardingPaymentIntent p, String type) {
        LocalDateTime n = LocalDateTime.now();
        outbox.save(TransactionalOutbox.builder().eventId(UUID.randomUUID()).aggregateType("ONBOARDING_PAYMENT")
                .aggregateId(p.getPublicId().toString()).eventType(type)
                .payload("{\"paymentIntentId\":\"" + p.getPublicId() + "\"}").status("PENDING").attemptCount(0)
                .availableAt(n).createdAt(n).build());
    }

    private static String sha(String p) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(p.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static OnboardingException fail(String c, String m) {
        return new OnboardingException(HttpStatus.BAD_REQUEST, c, m, false, null, null, null);
    }
}
