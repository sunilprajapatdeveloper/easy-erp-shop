package nextpos.app.nextpos.repository;
import nextpos.app.nextpos.model.entity.OnboardingPaymentIntent; import nextpos.app.nextpos.model.enums.OnboardingPaymentState; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.util.*;
public interface OnboardingPaymentIntentRepository extends JpaRepository<OnboardingPaymentIntent,Long> {
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 @Query("select p from OnboardingPaymentIntent p where p.onboardingSession.publicId=:sessionId and p.idempotencyKey=:key")
 Optional<OnboardingPaymentIntent> findIdempotentForUpdate(@Param("sessionId") UUID sessionId,@Param("key") String key);
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
 Optional<OnboardingPaymentIntent> findByProviderOrderId(String orderId);
 Optional<OnboardingPaymentIntent> findFirstByOnboardingSessionPublicIdOrderByCreatedAtDesc(UUID sessionId);
 long countByEntitlementIntentId(Long entitlementId);
 boolean existsByOnboardingSessionPublicId(UUID sessionId);
 Optional<OnboardingPaymentIntent> findFirstByEntitlementIntentIdAndStateInOrderByCreatedAtDesc(Long id,Collection<OnboardingPaymentState> states);
}
