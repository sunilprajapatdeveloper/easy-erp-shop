package nextpos.app.nextpos.security.onboarding;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.flywaydb.core.api.MigrationVersion;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
class OnboardingMigrationIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("onboarding_test")
            .withUsername("test")
            .withPassword("test");

    @BeforeEach
    void cleanDatabase() {
        flyway().clean();
    }

    @Test
    void freshMigrationCreatesDurableSchemaAndClassifiesExistingCompanies() throws Exception {
        Flyway flyway = flyway();
        var result = flyway.migrate();
        assertThat(result.success).isTrue();

        try (Connection connection = connection()) {
            assertThat(columnExists(connection, "onboarding_sessions", "version")).isTrue();
            assertThat(columnExists(connection, "email_verifications", "onboarding_session_id")).isTrue();
            assertThat(columnExists(connection, "companies", "onboarding_lifecycle")).isTrue();
        }
    }

    @Test
    void databaseRejectsConcurrentActiveSessionsForSameNormalizedEmailAndPurpose() throws Exception {
        flyway().migrate();
        String sql = """
                insert into onboarding_sessions
                (public_id, normalized_email, verification_purpose, state, expires_at, token_nonce,
                 created_at, updated_at, version)
                values (?, 'owner@example.test', 'USER_REGISTRATION', 'PENDING_VERIFICATION',
                        now() + interval '1 day', ?, now(), now(), 0)
                """;
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 2; i++) {
                executor.submit(() -> {
                    try (Connection connection = connection(); var statement = connection.prepareStatement(sql)) {
                        start.await(5, TimeUnit.SECONDS);
                        statement.setObject(1, UUID.randomUUID());
                        statement.setObject(2, UUID.randomUUID());
                        statement.executeUpdate();
                        successes.incrementAndGet();
                    } catch (Exception expectedConflict) {
                        conflicts.incrementAndGet();
                    }
                });
            }
            start.countDown();
            executor.shutdown();
            assertThat(executor.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(successes.get()).isEqualTo(1);
        assertThat(conflicts.get()).isEqualTo(1);
    }

    @Test
    void upgradesV3DatabaseAndClassifiesExistingCompanyAsLegacyComplete() throws Exception {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("3"))
                .mixed(true)
                .cleanDisabled(false)
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                .load().migrate();
        try (Connection connection = connection(); var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    insert into companies
                    (company_name, phone, email, created_at, is_active, is_deleted)
                    values ('Existing Tenant', '+10000000000', 'existing@example.test', now(), true, false)
                    """);
        }

        flyway().migrate();
        try (Connection connection = connection(); var statement = connection.createStatement();
                ResultSet result = statement.executeQuery(
                        "select onboarding_lifecycle from companies where email='existing@example.test'")) {
            assertThat(result.next()).isTrue();
            assertThat(result.getString(1)).isEqualTo("LEGACY_COMPLETE");
        }
    }

    private static Flyway flyway() {
        return Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .mixed(true)
                .cleanDisabled(false)
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                .load();
    }

    private static Connection connection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private boolean columnExists(Connection connection, String table, String column) throws Exception {
        try (var statement = connection.prepareStatement("""
                select 1 from information_schema.columns where table_schema = 'public'
                and table_name = ? and column_name = ?
                """)) {
            statement.setString(1, table);
            statement.setString(2, column);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }
}
