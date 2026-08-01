package nextpos.app.nextpos.service.impl;
import lombok.RequiredArgsConstructor; import lombok.extern.slf4j.Slf4j; import nextpos.app.nextpos.config.RazorpayConfig; import nextpos.app.nextpos.exception.OnboardingException; import nextpos.app.nextpos.model.dto.response.OnboardingPaymentIntentResponse; import nextpos.app.nextpos.model.entity.*; import nextpos.app.nextpos.model.enums.*; import nextpos.app.nextpos.repository.*; import nextpos.app.nextpos.security.context.UserContext; import nextpos.app.nextpos.service.interf.OnboardingPaymentService; import nextpos.app.nextpos.service.payment.OnboardingPaymentProvider; import org.springframework.http.HttpStatus; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import java.nio.charset.StandardCharsets; import java.security.MessageDigest; import java.time.*; import java.util.*;
@Service @RequiredArgsConstructor @Slf4j
public class OnboardingPaymentServiceImpl implements OnboardingPaymentService {
 private static final Set<OnboardingPaymentState> ACTIVE=Set.of(OnboardingPaymentState.PAYMENT_INITIATING,OnboardingPaymentState.PAYMENT_PENDING,OnboardingPaymentState.PAYMENT_AUTHORISED);
 private final OnboardingSessionRepository sessions; private final OnboardingEntitlementIntentRepository entitlements; private final OnboardingPaymentIntentRepository payments; private final OnboardingPaymentProvider provider; private final RazorpayConfig config;
 @Override @Transactional(noRollbackFor=OnboardingException.class)
 public OnboardingPaymentIntentResponse initiate(UUID sessionId,String key,long expectedVersion){
  requireKey(key); OnboardingSession s=sessions.findByPublicIdForUpdate(sessionId).orElseThrow(()->error(HttpStatus.NOT_FOUND,"ONBOARDING_NOT_FOUND","Onboarding session was not found",null));
  if(!Objects.equals(s.getCompanyId(),UserContext.getCurrentCompanyId())||!Objects.equals(s.getAdminUserId(),UserContext.getCurrentUserId())) throw error(HttpStatus.FORBIDDEN,"PAYMENT_ACCESS_DENIED","Payment session does not belong to the authenticated owner",s);
  String hash=sha(sessionId+"|"+expectedVersion);
  var prior=payments.findIdempotentForUpdate(sessionId,key);
  if(prior.isPresent()){if(!prior.get().getRequestHash().equals(hash))throw error(HttpStatus.CONFLICT,"IDEMPOTENCY_CONFLICT","Idempotency key was used for different input",s);return OnboardingPaymentIntentResponse.from(prior.get(),config.getKey());}
  if(!Objects.equals(s.getVersion(),expectedVersion))throw error(HttpStatus.CONFLICT,"STALE_ONBOARDING_VERSION","Onboarding state has changed",s);
  if(s.getExpiresAt().isBefore(LocalDateTime.now()))throw error(HttpStatus.GONE,"ONBOARDING_EXPIRED","Onboarding session has expired",s);
  if(s.getState()!=OnboardingState.PAYMENT_PENDING)throw error(HttpStatus.CONFLICT,"INVALID_PAYMENT_STATE_TRANSITION","Payment cannot be initiated in the current onboarding state",s);
  var e=entitlements.findByOnboardingSessionPublicIdAndStatus(sessionId,EntitlementIntentStatus.ACTIVE).orElseThrow(()->error(HttpStatus.CONFLICT,"ENTITLEMENT_NOT_ACTIVE","Active entitlement intent was not found",s));
  if(!e.isPaymentRequired()||e.getAmountDueNow().signum()<=0)throw error(HttpStatus.CONFLICT,"PAYMENT_NOT_REQUIRED","The selected entitlement does not require payment",s);
  var active=payments.findFirstByEntitlementIntentIdAndStateInOrderByCreatedAtDesc(e.getId(),ACTIVE);
  if(active.isPresent() && active.get().getExpiresAt().isBefore(LocalDateTime.now())) {
   active.get().setState(OnboardingPaymentState.PAYMENT_EXPIRED); active.get().setExpiredAt(LocalDateTime.now()); active.get().setFailureCode("PAYMENT_EXPIRED"); payments.saveAndFlush(active.get()); active=Optional.empty();
  }
  if(active.isPresent())return OnboardingPaymentIntentResponse.from(active.get(),config.getKey());
  int attempt=Math.toIntExact(payments.countByEntitlementIntentId(e.getId())+1); LocalDateTime now=LocalDateTime.now();
  var p=OnboardingPaymentIntent.builder().onboardingSession(s).entitlementIntent(e).companyId(s.getCompanyId()).provider(PaymentGatewayProvider.RAZORPAY).amount(e.getAmountDueNow()).currency(e.getCurrency()).state(OnboardingPaymentState.PAYMENT_INITIATING).idempotencyKey(key).requestHash(hash).attemptNumber(attempt).expiresAt(now.plusMinutes(30)).createdAt(now).updatedAt(now).build();
  payments.saveAndFlush(p);
  try {var order=provider.createOrder("onb_"+p.getPublicId(),p.getAmount(),p.getCurrency());p.setProviderOrderId(order.orderId());p.setState(OnboardingPaymentState.PAYMENT_PENDING);payments.saveAndFlush(p);log.info("Onboarding payment initiated intentId={} sessionId={}",p.getPublicId(),sessionId);return OnboardingPaymentIntentResponse.from(p,order.publicKey());}
  catch(Exception ex){p.setState(OnboardingPaymentState.PAYMENT_FAILED);p.setFailureCode("PROVIDER_INITIATION_FAILED");p.setFailedAt(LocalDateTime.now());payments.save(p);log.warn("Onboarding provider initiation failed intentId={} type={}",p.getPublicId(),ex.getClass().getSimpleName());throw error(HttpStatus.SERVICE_UNAVAILABLE,"PROVIDER_INITIATION_FAILED","Payment provider is temporarily unavailable",s);}
 }
 private static void requireKey(String k){if(k==null||!k.matches("[A-Za-z0-9._:-]{16,100}"))throw error(HttpStatus.BAD_REQUEST,"INVALID_IDEMPOTENCY_KEY","A valid Idempotency-Key is required",null);}
 private static String sha(String v){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(v.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 private static OnboardingException error(HttpStatus status,String code,String message,OnboardingSession s){return new OnboardingException(status,code,message,status.is5xxServerError(),null,s==null?null:s.getState(),s==null?null:s.getVersion());}
}
