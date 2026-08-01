package nextpos.app.nextpos.model.entity;

import jakarta.persistence.*;
import lombok.*;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationType;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "onboarding_sessions", indexes = {
        @Index(name = "idx_onboarding_session_email_purpose", columnList = "normalized_email,verification_purpose"),
        @Index(name = "idx_onboarding_session_state_expiry", columnList = "state,expires_at")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class OnboardingSession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId;

    @Column(name = "normalized_email", nullable = false, length = 255, updatable = false)
    private String normalizedEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_purpose", nullable = false, length = 50, updatable = false)
    private VerificationType verificationPurpose;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private OnboardingState state;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
    @Column(name = "verified_at") private LocalDateTime verifiedAt;
    @Column(name = "consumed_at") private LocalDateTime consumedAt;
    @Column(name = "expired_at") private LocalDateTime expiredAt;
    @Column(name = "revoked_at") private LocalDateTime revokedAt;
    @Column(name = "locked_at") private LocalDateTime lockedAt;
    @Column(name = "terminal_at") private LocalDateTime terminalAt;
    @Column(name = "last_attempt_at") private LocalDateTime lastAttemptAt;

    @Column(name = "request_count", nullable = false)
    @Builder.Default
    private Integer requestCount = 0;
    @Column(name = "validation_attempt_count", nullable = false)
    @Builder.Default
    private Integer validationAttemptCount = 0;
    @Column(name = "last_failure_code", length = 80)
    private String lastFailureCode;

    @Column(name = "token_nonce", nullable = false, unique = true)
    private UUID tokenNonce;
    @Column(name = "token_version", nullable = false)
    @Builder.Default
    private Integer tokenVersion = 1;

    @Column(name = "company_id") private Long companyId;
    @Column(name = "admin_user_id") private Long adminUserId;
    @Column(name = "subscription_id") private Long subscriptionId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
    @Column(name = "created_by") private Long createdBy;
    @Column(name = "updated_by") private Long updatedBy;

    @Version
    @Column(nullable = false)
    private Long version;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (publicId == null) publicId = UUID.randomUUID();
        if (tokenNonce == null) tokenNonce = UUID.randomUUID();
        if (state == null) state = OnboardingState.PENDING_VERIFICATION;
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
