package nextpos.app.nextpos.model.entity;

import jakarta.persistence.*;
import lombok.*;
import nextpos.app.nextpos.model.enums.BillingCycle;
import nextpos.app.nextpos.model.enums.EntitlementIntentStatus;
import nextpos.app.nextpos.model.enums.OnboardingState;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "onboarding_entitlement_intents", uniqueConstraints = {
        @UniqueConstraint(name = "uk_onboarding_entitlement_public_id", columnNames = "public_id"),
        @UniqueConstraint(name = "uk_onboarding_entitlement_idempotency",
                columnNames = {"onboarding_session_id", "idempotency_key"})
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingEntitlementIntent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, updatable = false)
    private UUID publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "onboarding_session_id", nullable = false)
    private OnboardingSession onboardingSession;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private SubscriptionPlan plan;

    @Column(name = "plan_version", nullable = false) private Long planVersion;
    @Column(name = "plan_name", nullable = false, length = 100) private String planName;
    @Enumerated(EnumType.STRING)
    @Column(name = "billing_cycle", nullable = false, length = 20) private BillingCycle billingCycle;
    @Column(nullable = false, length = 3) private String currency;
    @Column(name = "list_price", nullable = false, precision = 19, scale = 4) private BigDecimal listPrice;
    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 4) private BigDecimal discountAmount;
    @Column(name = "tax_amount", nullable = false, precision = 19, scale = 4) private BigDecimal taxAmount;
    @Column(name = "amount_due_now", nullable = false, precision = 19, scale = 4) private BigDecimal amountDueNow;
    @Column(name = "recurring_amount", nullable = false, precision = 19, scale = 4) private BigDecimal recurringAmount;
    @Column(name = "trial_granted", nullable = false) private boolean trialGranted;
    @Column(name = "trial_days", nullable = false) private int trialDays;
    @Column(name = "trial_start_at") private LocalDateTime trialStartAt;
    @Column(name = "trial_end_at") private LocalDateTime trialEndAt;
    @Column(name = "payment_required", nullable = false) private boolean paymentRequired;
    @Column(name = "decided_at", nullable = false) private LocalDateTime decidedAt;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30) private EntitlementIntentStatus status;
    @Enumerated(EnumType.STRING)
    @Column(name = "resulting_state", nullable = false, length = 40) private OnboardingState resultingState;
    @Column(name = "idempotency_key", nullable = false, length = 100) private String idempotencyKey;
    @Column(name = "request_hash", nullable = false, length = 64) private String requestHash;
    @Column(name = "rejection_reason_code", length = 80) private String rejectionReasonCode;
    @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
    @Version @Column(nullable = false) private Long version;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (publicId == null) publicId = UUID.randomUUID();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
