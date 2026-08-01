package nextpos.app.nextpos.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "razorpay")
public class RazorpayConfig {
    @Autowired private Environment environment;

    /**
     * Razorpay public API key.
     */
    private String key;

    /**
     * Razorpay secret key.
     */
    private String secret;

    /**
     * Razorpay webhook secret for signature validation.
     */
    private String webhookSecret;

    /**
     * Whether to enable processing of incoming Razorpay webhooks.
     */
    private boolean enableWebhook = true;
    private boolean enabled = false;
    private boolean allowSandboxInProduction = false;

    @PostConstruct
    void validate() {
        if (!enabled) return;
        if (missing(key) || missing(secret) || (enableWebhook && missing(webhookSecret))) {
            throw new IllegalStateException("Razorpay is enabled but required secrets are not configured");
        }
        boolean production = java.util.Arrays.stream(environment.getActiveProfiles())
                .anyMatch(profile -> profile.equals("prod") || profile.equals("production"));
        if (production && key.startsWith("rzp_test_") && !allowSandboxInProduction) {
            throw new IllegalStateException("Razorpay sandbox credentials are forbidden in production");
        }
    }

    private static boolean missing(String value) {
        return value == null || value.isBlank() || value.startsWith("YOUR_");
    }
}
