package nextpos.app.nextpos.model.entity;
import jakarta.persistence.*; import lombok.*; import java.time.LocalDateTime; import java.util.UUID;
@Entity @Table(name="transactional_outbox") @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TransactionalOutbox {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="event_id",nullable=false,unique=true) private UUID eventId;
 @Column(name="aggregate_type",nullable=false,length=80) private String aggregateType;
 @Column(name="aggregate_id",nullable=false,length=120) private String aggregateId;
 @Column(name="event_type",nullable=false,length=100) private String eventType;
 @Column(nullable=false,columnDefinition="TEXT") private String payload;
 @Column(nullable=false,length=20) private String status;
 @Column(name="attempt_count",nullable=false) private int attemptCount;
 @Column(name="available_at",nullable=false) private LocalDateTime availableAt;
 @Column(name="locked_at") private LocalDateTime lockedAt;
 @Column(name="locked_by",length=100) private String lockedBy;
 @Column(name="published_at") private LocalDateTime publishedAt;
 @Column(name="last_error",length=500) private String lastError;
 @Column(name="created_at",nullable=false) private LocalDateTime createdAt;
}
