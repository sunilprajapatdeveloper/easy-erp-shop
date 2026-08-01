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
            assertThat(columnExists(connection, "onboarding_entitlement_intents", "request_hash")).isTrue();
            assertThat(columnExists(connection, "subscription_plans", "publicly_available_for_onboarding")).isTrue();
            assertThat(columnExists(connection, "onboarding_payment_intents", "provider_order_id")).isTrue();
            assertThat(columnExists(connection, "provider_event_ledger", "provider_event_id")).isTrue();
            assertThat(columnExists(connection, "transactional_outbox", "event_id")).isTrue();
        }
    }

    @Test
    void upgradesV5WithoutChargingOrActivatingExistingData() throws Exception {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration").target(MigrationVersion.fromVersion("5"))
                .mixed(true).cleanDisabled(false)
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false")).load().migrate();
        try (Connection connection = connection(); var statement = connection.createStatement()) {
            statement.executeUpdate("insert into companies (company_name,phone,email,created_at,is_active,is_deleted,onboarding_lifecycle) values ('V5 Tenant','+1002','v5@example.test',now(),true,false,'LEGACY_COMPLETE')");
        }
        flyway().migrate();
        try (Connection connection = connection(); var statement = connection.createStatement()) {
            for (String table : java.util.List.of("onboarding_payment_intents", "provider_event_ledger", "transactional_outbox", "company_subscriptions")) {
                try (ResultSet rows = statement.executeQuery("select count(*) from " + table)) { rows.next(); assertThat(rows.getLong(1)).isZero(); }
            }
            try (ResultSet tenant = statement.executeQuery("select is_active from companies where email='v5@example.test'")) { tenant.next(); assertThat(tenant.getBoolean(1)).isTrue(); }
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

    @Test
    void upgradesV4WithoutCreatingSubscriptionsOrAffectingExistingTenants() throws Exception {
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .target(MigrationVersion.fromVersion("4"))
                .mixed(true).cleanDisabled(false)
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"))
                .load().migrate();
        try (Connection connection = connection(); var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    insert into companies
                    (company_name, phone, email, created_at, is_active, is_deleted, onboarding_lifecycle)
                    values ('V4 Tenant', '+10000000001', 'v4@example.test', now(), true, false, 'LEGACY_COMPLETE')
                    """);
        }

        flyway().migrate();
        try (Connection connection = connection(); var statement = connection.createStatement()) {
            try (ResultSet company = statement.executeQuery(
                    "select is_active, onboarding_lifecycle from companies where email='v4@example.test'")) {
                assertThat(company.next()).isTrue();
                assertThat(company.getBoolean(1)).isTrue();
                assertThat(company.getString(2)).isEqualTo("LEGACY_COMPLETE");
            }
            try (ResultSet subscriptions = statement.executeQuery("select count(*) from company_subscriptions")) {
                subscriptions.next();
                assertThat(subscriptions.getLong(1)).isZero();
            }
        }
    }

    @Test
    void databaseAllowsOnlyOneActiveCommercialIntentUnderConcurrency() throws Exception {
        flyway().migrate();
        long sessionDatabaseId;
        long planId;
        try (Connection connection = connection(); var statement = connection.createStatement()) {
            try (ResultSet plan = statement.executeQuery("""
                    insert into subscription_plans
                    (billing_cycle, created_at, created_by, currency, is_deleted, name, price, status,
                     trial_available, trial_days, updated_at, version, publicly_available_for_onboarding)
                    values ('MONTHLY', now(), 1, 'USD', false, 'Concurrent Plan', 10.00, 'ACTIVE',
                            true, 14, now(), 0, true) returning id
                    """)) {
                plan.next();
                planId = plan.getLong(1);
            }
            try (ResultSet session = statement.executeQuery("""
                    insert into onboarding_sessions
                    (public_id, normalized_email, verification_purpose, state, expires_at, token_nonce,
                     created_at, updated_at, version)
                    values (gen_random_uuid(), 'commercial@example.test', 'USER_REGISTRATION', 'EMAIL_VERIFIED',
                            now() + interval '1 day', gen_random_uuid(), now(), now(), 0) returning id
                    """)) {
                session.next();
                sessionDatabaseId = session.getLong(1);
            }
        }

        String insert = """
                insert into onboarding_entitlement_intents
                (public_id, onboarding_session_id, plan_id, plan_version, plan_name, billing_cycle, currency,
                 list_price, discount_amount, tax_amount, amount_due_now, recurring_amount, trial_granted,
                 trial_days, payment_required, decided_at, status, resulting_state, idempotency_key,
                 request_hash, created_at, updated_at, version)
                values (?, ?, ?, 0, 'Concurrent Plan', 'MONTHLY', 'USD', 10, 0, 0, 10, 10, false, 0,
                        true, now(), 'ACTIVE', 'PAYMENT_PENDING', ?, ?, now(), now(), 0)
                """;
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 2; i++) {
                int requestNumber = i;
                executor.submit(() -> {
                    try (Connection connection = connection(); var statement = connection.prepareStatement(insert)) {
                        start.await(5, TimeUnit.SECONDS);
                        statement.setObject(1, UUID.randomUUID());
                        statement.setLong(2, sessionDatabaseId);
                        statement.setLong(3, planId);
                        statement.setString(4, "commercial-key-000" + requestNumber);
                        statement.setString(5, "a".repeat(63) + requestNumber);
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
    void databaseRejectsConcurrentDuplicateProviderEvents() throws Exception {
        flyway().migrate();
        String insert = "insert into provider_event_ledger (provider,provider_event_id,event_type,payload_hash,outcome,received_at) values ('RAZORPAY','evt_same','payment.captured',?, 'RECEIVED',now())";
        CountDownLatch start = new CountDownLatch(1); AtomicInteger successes = new AtomicInteger(); AtomicInteger conflicts = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int i=0;i<2;i++) { int n=i; executor.submit(() -> { try (Connection c=connection(); var s=c.prepareStatement(insert)) { start.await(5,TimeUnit.SECONDS); s.setString(1,(n==0?"a":"b").repeat(64)); s.executeUpdate(); successes.incrementAndGet(); } catch(Exception expected){ conflicts.incrementAndGet(); }}); }
            start.countDown(); executor.shutdown(); assertThat(executor.awaitTermination(20,TimeUnit.SECONDS)).isTrue();
        }
        assertThat(successes.get()).isEqualTo(1); assertThat(conflicts.get()).isEqualTo(1);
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
