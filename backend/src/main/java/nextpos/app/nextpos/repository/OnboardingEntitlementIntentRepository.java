package nextpos.app.nextpos.repository;

import nextpos.app.nextpos.model.entity.OnboardingEntitlementIntent;
import nextpos.app.nextpos.model.enums.EntitlementIntentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface OnboardingEntitlementIntentRepository extends JpaRepository<OnboardingEntitlementIntent, Long> {
    Optional<OnboardingEntitlementIntent> findByOnboardingSessionPublicIdAndIdempotencyKey(
            UUID sessionId, String idempotencyKey);

    Optional<OnboardingEntitlementIntent> findByOnboardingSessionPublicIdAndStatus(
            UUID sessionId, EntitlementIntentStatus status);

    @Query("select (count(i) > 0) from OnboardingEntitlementIntent i " +
            "where i.trialGranted = true and i.onboardingSession.normalizedEmail = :email " +
            "and i.onboardingSession.publicId <> :sessionId")
    boolean existsPriorTrialForEmail(@Param("email") String email, @Param("sessionId") UUID sessionId);
}
