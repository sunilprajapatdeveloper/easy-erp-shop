package nextpos.app.nextpos.repository;
import nextpos.app.nextpos.model.entity.TransactionalOutbox; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param; import java.time.LocalDateTime; import java.util.*;
public interface TransactionalOutboxRepository extends JpaRepository<TransactionalOutbox,Long> {
 @Query(value="select * from transactional_outbox where status='PENDING' and available_at<=:now order by created_at for update skip locked limit :limit",nativeQuery=true)
 List<TransactionalOutbox> lockBatch(@Param("now") LocalDateTime now,@Param("limit") int limit);
}
