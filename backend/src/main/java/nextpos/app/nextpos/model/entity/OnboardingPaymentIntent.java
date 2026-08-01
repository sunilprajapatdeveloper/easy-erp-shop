package nextpos.app.nextpos.model.entity;

import jakarta.persistence.*;
import lombok.*;
import nextpos.app.nextpos.model.enums.OnboardingPaymentState;
import nextpos.app.nextpos.model.enums.PaymentGatewayProvider;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity @Table(name="onboarding_payment_intents")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class OnboardingPaymentIntent {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="public_id",nullable=false,updatable=false) private UUID publicId;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="onboarding_session_id") private OnboardingSession onboardingSession;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="entitlement_intent_id") private OnboardingEntitlementIntent entitlementIntent;
 @Column(name="company_id",nullable=false,updatable=false) private Long companyId;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=30) private PaymentGatewayProvider provider;
 @Column(name="provider_order_id",length=120) private String providerOrderId;
 @Column(name="provider_payment_id",length=120) private String providerPaymentId;
 @Column(name="provider_refund_id",length=120) private String providerRefundId;
 @Column(nullable=false,precision=19,scale=4) private BigDecimal amount;
 @Column(nullable=false,length=3) private String currency;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=30) private OnboardingPaymentState state;
 @Column(name="idempotency_key",nullable=false,length=100) private String idempotencyKey;
 @Column(name="request_hash",nullable=false,length=64) private String requestHash;
 @Column(name="attempt_number",nullable=false) private Integer attemptNumber;
 @Column(name="expires_at",nullable=false) private LocalDateTime expiresAt;
 @Column(name="failure_code",length=80) private String failureCode;
 @Column(name="created_at",nullable=false,updatable=false) private LocalDateTime createdAt;
 @Column(name="updated_at",nullable=false) private LocalDateTime updatedAt;
 @Column(name="completed_at") private LocalDateTime completedAt;
 @Column(name="failed_at") private LocalDateTime failedAt;
 @Column(name="cancelled_at") private LocalDateTime cancelledAt;
 @Column(name="expired_at") private LocalDateTime expiredAt;
 @Version @Column(nullable=false) private Long version;
 @PrePersist void create(){var now=LocalDateTime.now();if(publicId==null)publicId=UUID.randomUUID();if(createdAt==null)createdAt=now;if(updatedAt==null)updatedAt=now;}
 @PreUpdate void update(){updatedAt=LocalDateTime.now();}
}
