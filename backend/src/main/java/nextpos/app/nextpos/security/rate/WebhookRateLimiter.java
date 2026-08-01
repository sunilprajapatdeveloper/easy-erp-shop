package nextpos.app.nextpos.security.rate;
import org.springframework.stereotype.Component; import java.time.Instant; import java.util.concurrent.ConcurrentHashMap; import java.util.concurrent.atomic.AtomicInteger;
@Component public class WebhookRateLimiter {
 private record Window(long minute,AtomicInteger count){} private final ConcurrentHashMap<String,Window> windows=new ConcurrentHashMap<>();
 public boolean allow(String source){long minute=Instant.now().getEpochSecond()/60;Window w=windows.compute(source==null?"unknown":source,(k,v)->v==null||v.minute()!=minute?new Window(minute,new AtomicInteger()):v);return w.count().incrementAndGet()<=120;}
}
