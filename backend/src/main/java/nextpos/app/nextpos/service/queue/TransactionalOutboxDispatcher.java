package nextpos.app.nextpos.service.queue;
import lombok.RequiredArgsConstructor; import lombok.extern.slf4j.Slf4j; import nextpos.app.nextpos.repository.TransactionalOutboxRepository; import org.springframework.beans.factory.annotation.Value; import org.springframework.kafka.core.KafkaTemplate; import org.springframework.scheduling.annotation.Scheduled; import org.springframework.stereotype.Component; import org.springframework.transaction.annotation.Transactional; import java.time.LocalDateTime; import java.util.concurrent.TimeUnit;
@Component @RequiredArgsConstructor @Slf4j
public class TransactionalOutboxDispatcher {
 private final TransactionalOutboxRepository repository; private final KafkaTemplate<String,Object> kafka;
 @Value("${kafka.topics.domain-events:domain-events}") private String topic = "domain-events";
 @Scheduled(fixedDelayString="${outbox.dispatch-delay-ms:1000}") @Transactional
 public void dispatch(){for(var event:repository.lockBatch(LocalDateTime.now(),25)){event.setStatus("PROCESSING");event.setLockedAt(LocalDateTime.now());event.setLockedBy(worker());event.setAttemptCount(event.getAttemptCount()+1);try{kafka.send(topic,event.getEventId().toString(),event.getPayload()).get(10,TimeUnit.SECONDS);event.setStatus("PUBLISHED");event.setPublishedAt(LocalDateTime.now());event.setLastError(null);}catch(Exception ex){event.setStatus("PENDING");event.setAvailableAt(LocalDateTime.now().plusSeconds(Math.min(300,event.getAttemptCount()*5L)));event.setLastError(safe(ex));log.warn("Outbox publication deferred eventId={} attempt={}",event.getEventId(),event.getAttemptCount());}repository.save(event);}}
 private static String worker(){return java.lang.management.ManagementFactory.getRuntimeMXBean().getName();}
 private static String safe(Exception e){String value=e.getClass().getSimpleName();return value.length()>500?value.substring(0,500):value;}
}
