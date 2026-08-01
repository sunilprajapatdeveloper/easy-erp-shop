package nextpos.app.nextpos.repository;
import nextpos.app.nextpos.model.entity.ProviderEventLedger; import nextpos.app.nextpos.model.enums.PaymentGatewayProvider; import org.springframework.data.jpa.repository.JpaRepository;
public interface ProviderEventLedgerRepository extends JpaRepository<ProviderEventLedger,Long> { boolean existsByProviderAndProviderEventId(PaymentGatewayProvider provider,String eventId); }
