package nextpos.app.nextpos.repository;

import jakarta.persistence.LockModeType;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface OnboardingSessionRepository extends JpaRepository<OnboardingSession, Long> {
    @Query(value = "select pg_advisory_xact_lock(hashtextextended(:lockKey, 0))", nativeQuery = true)
    void acquireRegistrationLock(@Param("lockKey") String lockKey);

    Optional<OnboardingSession> findByPublicId(UUID publicId);

    Optional<OnboardingSession> findFirstByCompanyIdAndAdminUserIdOrderByCreatedAtDesc(
            Long companyId, Long adminUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from OnboardingSession s where s.publicId = :publicId")
    Optional<OnboardingSession> findByPublicIdForUpdate(@Param("publicId") UUID publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from OnboardingSession s where s.normalizedEmail = :email and " +
            "s.verificationPurpose = :purpose and s.state in :states")
    Optional<OnboardingSession> findActiveForUpdate(
            @Param("email") String email,
            @Param("purpose") VerificationType purpose,
            @Param("states") Collection<OnboardingState> states);
}
