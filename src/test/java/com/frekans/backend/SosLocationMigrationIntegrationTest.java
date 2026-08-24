package com.frekans.backend;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class SosLocationMigrationIntegrationTest {

    private static final String MIGRATION_LOCATION = "classpath:db/migration";

    @Container
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17-alpine");

    @Test
    void shouldPreserveExistingSosRowsWhenMigratingFromV4ToV5() throws Exception {
        flywayTo("4").migrate();

        long rowCountBeforeMigration;
        List<SosSnapshot> rowsBeforeMigration;

        try (Connection connection = openConnection()) {
            assertThat(currentSchemaVersion(connection)).isEqualTo("4");
            assertThat(isNullable(connection, "latitude")).isEqualTo("NO");
            assertThat(isNullable(connection, "longitude")).isEqualTo("NO");

            insertLegacySos(
                    connection,
                    UUID.fromString("810e8400-e29b-41d4-a716-446655440001"),
                    "LEGACY-DEVICE-001",
                    "TRAPPED",
                    41.2867,
                    36.3300,
                    2,
                    74,
                    "V4 legacy SOS one",
                    Instant.parse("2026-08-01T08:00:00Z"),
                    (short) 55
            );
            insertLegacySos(
                    connection,
                    UUID.fromString("820e8400-e29b-41d4-a716-446655440001"),
                    "LEGACY-DEVICE-002",
                    "MEDICAL",
                    39.9334,
                    32.8597,
                    1,
                    63,
                    "V4 legacy SOS two",
                    Instant.parse("2026-08-01T08:05:00Z"),
                    (short) 6
            );

            rowCountBeforeMigration = countSosRows(connection);
            rowsBeforeMigration = readSosRows(connection);
        }

        assertThat(rowCountBeforeMigration).isEqualTo(2);
        assertThat(rowsBeforeMigration).hasSize(2);

        flywayTo("5").migrate();

        try (Connection connection = openConnection()) {
            assertThat(currentSchemaVersion(connection)).isEqualTo("5");
            assertThat(countSosRows(connection)).isEqualTo(rowCountBeforeMigration);
            assertThat(readSosRows(connection)).containsExactlyElementsOf(rowsBeforeMigration);
            assertThat(isNullable(connection, "latitude")).isEqualTo("YES");
            assertThat(isNullable(connection, "longitude")).isEqualTo("YES");
        }
    }

    private Flyway flywayTo(String targetVersion) {
        return Flyway.configure()
                .dataSource(
                        postgres.getJdbcUrl(),
                        postgres.getUsername(),
                        postgres.getPassword()
                )
                .locations(MIGRATION_LOCATION)
                .target(MigrationVersion.fromVersion(targetVersion))
                .load();
    }

    private Connection openConnection() throws SQLException {
        return DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
        );
    }

    private String currentSchemaVersion(Connection connection) throws SQLException {
        String sql = """
                SELECT version
                FROM flyway_schema_history
                WHERE success = TRUE
                  AND version IS NOT NULL
                ORDER BY installed_rank DESC
                LIMIT 1
                """;

        try (var statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getString("version");
        }
    }

    private String isNullable(Connection connection, String columnName) throws SQLException {
        String sql = """
                SELECT is_nullable
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'sos_messages'
                  AND column_name = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, columnName);

            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getString("is_nullable");
            }
        }
    }

    private void insertLegacySos(
            Connection connection,
            UUID messageId,
            String originDeviceId,
            String sosType,
            double latitude,
            double longitude,
            int peopleCount,
            int batteryLevel,
            String note,
            Instant createdAt,
            short provinceCode
    ) throws SQLException {
        String sql = """
                INSERT INTO sos_messages (
                    message_id,
                    origin_device_id,
                    sos_type,
                    latitude,
                    longitude,
                    people_count,
                    battery_level,
                    note,
                    created_at,
                    province_code
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, messageId);
            statement.setString(2, originDeviceId);
            statement.setString(3, sosType);
            statement.setDouble(4, latitude);
            statement.setDouble(5, longitude);
            statement.setInt(6, peopleCount);
            statement.setInt(7, batteryLevel);
            statement.setString(8, note);
            statement.setObject(9, OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC));
            statement.setShort(10, provinceCode);
            assertThat(statement.executeUpdate()).isEqualTo(1);
        }
    }

    private long countSosRows(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT COUNT(*) FROM sos_messages")) {
            assertThat(resultSet.next()).isTrue();
            return resultSet.getLong(1);
        }
    }

    private List<SosSnapshot> readSosRows(Connection connection) throws SQLException {
        String sql = """
                SELECT id,
                       message_id,
                       origin_device_id,
                       sos_type,
                       latitude,
                       longitude,
                       people_count,
                       battery_level,
                       note,
                       created_at,
                       received_at,
                       province_code
                FROM sos_messages
                ORDER BY message_id
                """;

        List<SosSnapshot> rows = new ArrayList<>();

        try (var statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                rows.add(new SosSnapshot(
                        resultSet.getLong("id"),
                        resultSet.getObject("message_id", UUID.class),
                        resultSet.getString("origin_device_id"),
                        resultSet.getString("sos_type"),
                        resultSet.getDouble("latitude"),
                        resultSet.getDouble("longitude"),
                        resultSet.getInt("people_count"),
                        resultSet.getInt("battery_level"),
                        resultSet.getString("note"),
                        resultSet.getObject("created_at", OffsetDateTime.class).toInstant(),
                        resultSet.getObject("received_at", OffsetDateTime.class).toInstant(),
                        resultSet.getShort("province_code")
                ));
            }
        }

        return rows;
    }

    private record SosSnapshot(
            long id,
            UUID messageId,
            String originDeviceId,
            String sosType,
            double latitude,
            double longitude,
            int peopleCount,
            int batteryLevel,
            String note,
            Instant createdAt,
            Instant receivedAt,
            short provinceCode
    ) {
    }
}
