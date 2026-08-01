package nextpos.app.nextpos.model.entity;
import jakarta.persistence.*; import lombok.*; import nextpos.app.nextpos.model.enums.PaymentGatewayProvider; import java.time.LocalDateTime;
@Entity @Table(name="provider_event_ledger",uniqueConstraints=@UniqueConstraint(name="uk_provider_event",columnNames={"provider","provider_event_id"}))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ProviderEventLedger {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=30) private PaymentGatewayProvider provider;
 @Column(name="provider_event_id",nullable=false,length=120) private String providerEventId;
 @Column(name="event_type",nullable=false,length=80) private String eventType;
 @Column(name="payload_hash",nullable=false,length=64) private String payloadHash;
 @Column(name="provider_order_id",length=120) private String providerOrderId;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="payment_intent_id") private OnboardingPaymentIntent paymentIntent;
 @Column(nullable=false,length=30) private String outcome;
 @Column(name="failure_code",length=80) private String failureCode;
 @Column(name="received_at",nullable=false) private LocalDateTime receivedAt;
 @Column(name="processed_at") private LocalDateTime processedAt;
}
