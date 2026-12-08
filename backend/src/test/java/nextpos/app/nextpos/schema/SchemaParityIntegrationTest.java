package nextpos.app.nextpos.schema;

import nextpos.app.nextpos.config.FlywayPostgresConfig;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Flyway is the schema authority: a database built only from migrations must satisfy every JPA mapping.
 * The Spring context starts with {@code ddl-auto=validate} after Flyway runs on an empty PostgreSQL 15,
 * so any entity/table/column drift fails context startup (P01-007.1, F-DB-01).
 */
@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Import(FlywayPostgresConfig.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SchemaParityIntegrationTest {
    private static final List<String> V7_TABLES = List.of(
            "discounts", "discount_products",
            "promotions", "promotion_categories", "promotion_customer_groups", "promotion_products", "promotion_usages",
            "import_export_jobs", "import_errors",
            "ai_prompts", "ai_tool_executions", "ai_usage_logs", "tenant_ai_settings",
            "user_profiles");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("schema_parity")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired Flyway flyway;

    @Test
    void migratedSchemaValidatesAgainstEveryEntity() {
        // Reaching this point means Hibernate validate accepted the Flyway-built schema.
        assertThat(flyway.info().current().getVersion()).isEqualTo(MigrationVersion.fromVersion("8"));
    }

    @Test
    void onboardingSessionAcceptsEveryStateTheEntityWrites() throws Exception {
        try (Connection connection = connection(); var statement = connection.createStatement()) {
            for (String state : List.of("PAYMENT_COMPLETED", "COMPLETED")) {
                assertThat(statement.executeUpdate("""
                        insert into onboarding_sessions (public_id, normalized_email, verification_purpose, state, expires_at,
                         token_nonce, created_at, updated_at, version)
                        values (gen_random_uuid(), '%s@example.test', 'USER_REGISTRATION', '%s', now() + interval '1 day',
                         gen_random_uuid(), now(), now(), 0)""".formatted(state.toLowerCase(), state))).isOne();
            }
        }
    }

    @Test
    void upgradesV6DatabaseWithDataWithoutLoss() throws Exception {
        FluentConfiguration scratch = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .mixed(true)
                .cleanDisabled(false)
                .configuration(Map.of("flyway.postgresql.transactional.lock", "false"));
        scratch.load().clean();
        scratch.target(MigrationVersion.fromVersion("6")).load().migrate();
        try (Connection connection = connection(); var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    insert into companies (company_name, phone, email, created_at, is_active, is_deleted, onboarding_lifecycle)
                    values ('V6 Tenant', '+1006', 'v6@example.test', now(), true, false, 'LEGACY_COMPLETE')""");
            statement.executeUpdate("""
                    insert into roles (company_id, created_at, name)
                    select id, now(), 'ADMIN' from companies where email = 'v6@example.test'""");
            statement.executeUpdate("""
                    insert into users (company_id, created_at, email, firstname, lastname, password, status, username, role_id)
                    select c.id, now(), 'owner@v6.example.test', 'Asha', 'Rao', 'x', true, 'asha', r.id
                    from companies c join roles r on r.company_id = c.id where c.email = 'v6@example.test'""");
            statement.executeUpdate("""
                    insert into tax_settings (active, calculation_type, inclusive_type, name, rate, tax_type, company_id)
                    select true, 'AFTER_DISCOUNT', 'INCLUSIVE', 'GST 18', 18, 'GST', id from companies where email = 'v6@example.test'""");
        }

        scratch.target(MigrationVersion.LATEST).load().migrate();

        try (Connection connection = connection(); var statement = connection.createStatement()) {
            try (ResultSet tenant = statement.executeQuery("select company_name, is_active from companies where email = 'v6@example.test'")) {
                assertThat(tenant.next()).isTrue();
                assertThat(tenant.getString(1)).isEqualTo("V6 Tenant");
                assertThat(tenant.getBoolean(2)).isTrue();
            }
            try (ResultSet tenant = statement.executeQuery("select exchange_rate_mode from companies where email = 'v6@example.test'")) {
                tenant.next();
                assertThat(tenant.getString(1)).isEqualTo("SYSTEM");
            }
            // V8 moves profile fields to user_profiles and renames tax columns, keeping the values.
            try (ResultSet profile = statement.executeQuery("""
                    select p.firstname, p.lastname from user_profiles p join users u on u.id = p.user_id
                    where u.email = 'owner@v6.example.test'""")) {
                assertThat(profile.next()).isTrue();
                assertThat(profile.getString(1)).isEqualTo("Asha");
                assertThat(profile.getString(2)).isEqualTo("Rao");
            }
            try (ResultSet tax = statement.executeQuery("select tax_category, inclusion_type, application_order from tax_settings")) {
                assertThat(tax.next()).isTrue();
                assertThat(tax.getString(1)).isEqualTo("GST");
                assertThat(tax.getString(2)).isEqualTo("INCLUSIVE");
                assertThat(tax.getString(3)).isEqualTo("AFTER_DISCOUNT");
            }
            for (String table : V7_TABLES.subList(0, V7_TABLES.size() - 1)) { // user_profiles is backfilled, checked above
                try (ResultSet rows = statement.executeQuery("select count(*) from " + table)) {
                    rows.next();
                    assertThat(rows.getLong(1)).as(table).isZero();
                }
            }
        }
    }

    private static Connection connection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
