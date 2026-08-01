package nextpos.app.nextpos.security.onboarding;

import nextpos.app.nextpos.config.VerificationProperties;
import nextpos.app.nextpos.config.FlywayPostgresConfig;
import nextpos.app.nextpos.model.entity.EmailVerification;
import nextpos.app.nextpos.model.entity.OnboardingSession;
import nextpos.app.nextpos.model.enums.OnboardingState;
import nextpos.app.nextpos.model.enums.VerificationStatus;
import nextpos.app.nextpos.model.enums.VerificationType;
import nextpos.app.nextpos.repository.EmailVerificationRepository;
import nextpos.app.nextpos.repository.OnboardingSessionRepository;
import nextpos.app.nextpos.service.impl.OnboardingServiceImpl;
import nextpos.app.nextpos.service.interf.OnboardingService;
import nextpos.app.nextpos.service.queue.VerificationQueuePublisher;
import nextpos.app.nextpos.util.TokenGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.flyway.mixed=true"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import({OnboardingServiceImpl.class, VerificationProperties.class, FlywayPostgresConfig.class,
        OnboardingConcurrencyIntegrationTest.CryptoConfig.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OnboardingConcurrencyIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("onboarding_concurrency")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired OnboardingService service;
    @Autowired OnboardingSessionRepository sessionRepository;
    @Autowired EmailVerificationRepository verificationRepository;
    @Autowired BCryptPasswordEncoder encoder;

    @MockitoBean VerificationQueuePublisher queuePublisher;
    @MockitoBean TokenGenerator tokenGenerator;
    @MockitoBean OnboardingTokenService tokenService;

    private UUID sessionId;
    private String email;

    @BeforeEach
    void createChallenge() {
        email = "concurrent-" + UUID.randomUUID() + "@example.test";
        OnboardingSession session = sessionRepository.saveAndFlush(OnboardingSession.builder()
                .normalizedEmail(email)
                .verificationPurpose(VerificationType.USER_REGISTRATION)
                .state(OnboardingState.PENDING_VERIFICATION)
                .expiresAt(LocalDateTime.now().plusHours(1))
                .build());
        sessionId = session.getPublicId();
        verificationRepository.saveAndFlush(EmailVerification.builder()
                .onboardingSession(session)
                .email(session.getNormalizedEmail())
                .verificationType(session.getVerificationPurpose())
                .tokenHash(encoder.encode("123456"))
                .status(VerificationStatus.PENDING)
                .createdAt(LocalDateTime.now().minusMinutes(10))
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .attemptCount(0)
                .maxAttempts(5)
                .build());
    }

    @Test
    void concurrentValidationConsumesChallengeExactlyOnce() throws Exception {
        when(tokenService.issue(any())).thenReturn("signed-context");
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        runConcurrently(() -> {
            try {
                service.validate(sessionId, "123456", 0L);
                successes.incrementAndGet();
            } catch (RuntimeException expected) {
                rejected.incrementAndGet();
            }
        });

        assertThat(successes.get()).isEqualTo(1);
        assertThat(rejected.get()).isEqualTo(1);
        assertThat(sessionRepository.findByPublicId(sessionId).orElseThrow().getState())
                .isEqualTo(OnboardingState.EMAIL_VERIFIED);
        assertThat(verificationRepository.findBySessionPublicId(sessionId).orElseThrow().getStatus())
                .isEqualTo(VerificationStatus.VERIFIED);
    }

    @Test
    void concurrentResendCreatesOneReplacementChallenge() throws Exception {
        when(tokenGenerator.generateNumericOTP(6)).thenReturn("654321");
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        runConcurrently(() -> {
            try {
                service.requestVerification(sessionId, 0L, true);
                successes.incrementAndGet();
            } catch (RuntimeException expected) {
                rejected.incrementAndGet();
            }
        });

        assertThat(successes.get()).isEqualTo(1);
        assertThat(rejected.get()).isEqualTo(1);
        verify(queuePublisher, times(1)).publishVerificationEmail(any(), eq(email),
                eq("654321"), eq(VerificationType.USER_REGISTRATION), any());
    }

    private void runConcurrently(Runnable operation) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 2; i++) {
                executor.submit(() -> {
                    try {
                        start.await(5, TimeUnit.SECONDS);
                        operation.run();
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            start.countDown();
            executor.shutdown();
            assertThat(executor.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
        }
    }

    @TestConfiguration
    static class CryptoConfig {
        @Bean
        BCryptPasswordEncoder verificationTokenEncoder() {
            return new BCryptPasswordEncoder(4);
        }
    }
}
