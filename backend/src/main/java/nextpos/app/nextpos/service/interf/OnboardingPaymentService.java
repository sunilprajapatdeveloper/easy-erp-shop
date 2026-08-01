package nextpos.app.nextpos.service.interf;
import nextpos.app.nextpos.model.dto.response.OnboardingPaymentIntentResponse; import java.util.UUID;
public interface OnboardingPaymentService { OnboardingPaymentIntentResponse initiate(UUID sessionId,String key,long expectedVersion); }
