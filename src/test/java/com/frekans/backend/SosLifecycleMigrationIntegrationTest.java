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
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BE2-015 / BE2-016: temiz veritabani migration'i ve mevcut veritabaninin
 * V5 -> V6 yukseltmesi. Mevcut satirlar korunmali ve deterministik olarak ACTIVE olmalidir.
 */
@Testcontainers
class SosLifecycleMigrationIntegrationTest {

    private static final String MIGRATION_LOCATION = "classpath:db/migration";

    /** BE2-016 icin: mevcut (V5) bir veritabanini temsil eden container. */
    @Container
    static PostgreSQLContainer existingDatabase =
            new PostgreSQLContainer("postgres:17-alpine");

    /** BE2-015 icin: hicbir sema barindirmayan temiz container. */
    @Container
    static PostgreSQLContainer cleanDatabase =
            new PostgreSQLContainer("postgres:17-alpine");

    // ---------------------------------------------------------------------
    // BE2-015 : temiz veritabani
    // ---------------------------------------------------------------------

    @Test
    void be2015_shouldMigrateCleanDatabaseToLatestVersion() throws Exception {
        var result = flywayFor(cleanDatabase, null).migrate();

        assertThat(result.success).isTrue();
        assertThat(result.targetSchemaVersion).isEqualTo("6");

        try (Connection connection = openConnection(cleanDatabase)) {
            assertThat(currentSchemaVersion(connection)).isEqualTo("6");

            // lifecycle kolonlari beklenen tip/nullability ile olusmalidir
            assertThat(isNullable(connection, "status")).isEqualTo("NO");
            assertThat(isNullable(connection, "resolved_at")).isEqualTo("YES");
            assertThat(isNullable(connection, "updated_at")).isEqualTo("NO");
            assertThat(dataType(connection, "status")).isEqualTo("character varying");
            assertThat(dataType(connection, "resolved_at")).isEqualTo("timestamp with time zone");
            assertThat(dataType(connection, "updated_at")).isEqualTo("timestamp with time zone");

            // locationless SOS destegi korunur
            assertThat(isNullable(connection, "latitude")).isEqualTo("YES");
            assertThat(isNullable(connection, "longitude")).isEqualTo("YES");

            assertThat(hasConstraint(connection, "chk_sos_messages_status")).isTrue();
            assertThat(hasConstraint(connection, "chk_sos_messages_resolved_at")).isTrue();
            assertThat(hasConstraint(connection, "uk_sos_messages_message_id")).isTrue();

            //(status) tek basina indexlenmez; bilesik index prefix olarak yeterlidir
            assertThat(hasIndex(connection, "idx_sos_messages_status")).isFalse();
            assertThat(hasIndex(connection, "idx_sos_messages_status_received_at")).isTrue();
            assertThat(hasIndex(connection, "idx_sos_messages_status_province_code")).isTrue();

            // yeni satirlar varsayilan olarak ACTIVE olur
            insertSos(connection, UUID.randomUUID(), "CLEAN-DB-DEVICE", "TRAPPED",
                    41.2867, 36.3300, Instant.parse("2026-08-22T11:00:00Z"), (short) 55);

            assertThat(readSosRows(connection)).singleElement()
                    .satisfies(row -> {
                        assertThat(row.status()).isEqualTo("ACTIVE");
                        assertThat(row.resolvedAt()).isNull();
                        assertThat(row.updatedAt()).isNotNull();
                    });

            // RESOLVED olmayan bir satira resolved_at yazilamaz
            assertThat(canSetResolvedAtWhileActive(connection)).isFalse();
        }
    }

    // ---------------------------------------------------------------------
    // BE2-016 : mevcut veritabani yukseltmesi
    // ---------------------------------------------------------------------

    @Test
    void be2016_shouldPreserveExistingRowsWhenMigratingFromV5ToV6() throws Exception {
        flywayFor(existingDatabase, "5").migrate();

        List<LegacySosSnapshot> rowsBeforeMigration;
        long rowCountBeforeMigration;

        try (Connection connection = openConnection(existingDatabase)) {
            assertThat(currentSchemaVersion(connection)).isEqualTo("5");
            assertThat(hasColumn(connection, "status")).isFalse();
            assertThat(hasColumn(connection, "resolved_at")).isFalse();
            assertThat(hasColumn(connection, "updated_at")).isFalse();

            insertSos(connection, UUID.fromString("910e8400-e29b-41d4-a716-446655440001"),
                    "LEGACY-DEVICE-001", "TRAPPED",
                    41.2867, 36.3300, Instant.parse("2026-08-02T08:00:00Z"), (short) 55);
            insertSos(connection, UUID.fromString("920e8400-e29b-41d4-a716-446655440001"),
                    "LEGACY-DEVICE-002", "MEDICAL",
                    39.9334, 32.8597, Instant.parse("2026-08-02T08:05:00Z"), (short) 6);
            // V5 ile birlikte gelen konumsuz SOS de korunmalidir
            insertSos(connection, UUID.fromString("930e8400-e29b-41d4-a716-446655440001"),
                    "LEGACY-LOCATIONLESS-001", "FIRE",
                    null, null, Instant.parse("2026-08-02T08:10:00Z"), null);

            rowsBeforeMigration = readLegacySosRows(connection);
            rowCountBeforeMigration = countSosRows(connection);
        }

        assertThat(rowCountBeforeMigration).isEqualTo(3);
        assertThat(rowsBeforeMigration).hasSize(3);

        var result = flywayFor(existingDatabase, "6").migrate();
        assertThat(result.success).isTrue();

        try (Connection connection = openConnection(existingDatabase)) {
            assertThat(currentSchemaVersion(connection)).isEqualTo("6");

            // hicbir satir kaybolmamali
            assertThat(countSosRows(connection)).isEqualTo(rowCountBeforeMigration);

            var rowsAfterMigration = readSosRows(connection);
            assertThat(rowsAfterMigration).hasSize(3);

            // migration oncesi tasinan alanlar birebir korunmali
            assertThat(rowsAfterMigration.stream().map(SosSnapshot::legacyPart).toList())
                    .containsExactlyElementsOf(rowsBeforeMigration);

            // her mevcut satir deterministik olarak ACTIVE olmali
            for (SosSnapshot row : rowsAfterMigration) {
                assertThat(row.status()).isEqualTo("ACTIVE");
                assertThat(row.resolvedAt()).isNull();
                assertThat(row.updatedAt()).isEqualTo(row.receivedAt());
            }

            // konumsuz eski kayit da korunur
            assertThat(rowsAfterMigration)
                    .anySatisfy(row -> {
                        assertThat(row.legacyPart().latitude()).isNull();
                        assertThat(row.legacyPart().longitude()).isNull();
                        assertThat(row.legacyPart().provinceCode()).isNull();
                        assertThat(row.status()).isEqualTo("ACTIVE");
                    });

            assertThat(hasConstraint(connection, "chk_sos_messages_status")).isTrue();
            assertThat(hasConstraint(connection, "chk_sos_messages_resolved_at")).isTrue();
        }
    }

    // ---------------------------------------------------------------------
    // Yardimcilar
    // ---------------------------------------------------------------------

    private Flyway flywayFor(PostgreSQLContainer container, String targetVersion) {
        var configuration = Flyway.configure()
                .dataSource(
                        container.getJdbcUrl(),
                        container.getUsername(),
                        container.getPassword()
                )
                .locations(MIGRATION_LOCATION);

        if (targetVersion != null) {
            configuration = configuration.target(MigrationVersion.fromVersion(targetVersion));
        }

        return configuration.load();
    }

    private Connection openConnection(PostgreSQLContainer container) throws SQLException {
        return DriverManager.getConnection(
                container.getJdbcUrl(),
                container.getUsername(),
                container.getPassword()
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
        return columnMetadata(connection, columnName, "is_nullable");
    }

    private String dataType(Connection connection, String columnName) throws SQLException {
        return columnMetadata(connection, columnName, "data_type");
    }

    private String columnMetadata(Connection connection, String columnName, String metadataColumn)
            throws SQLException {
        String sql = """
                SELECT is_nullable, data_type
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'sos_messages'
                  AND column_name = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, columnName);

            try (ResultSet resultSet = statement.executeQuery()) {
                assertThat(resultSet.next()).isTrue();
                return resultSet.getString(metadataColumn);
            }
        }
    }

    private boolean hasColumn(Connection connection, String columnName) throws SQLException {
        String sql = """
                SELECT 1
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'sos_messages'
                  AND column_name = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, columnName);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private boolean hasConstraint(Connection connection, String constraintName) throws SQLException {
        String sql = """
                SELECT 1
                FROM pg_constraint
                WHERE conname = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, constraintName);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private boolean hasIndex(Connection connection, String indexName) throws SQLException {
        String sql = """
                SELECT 1
                FROM pg_indexes
                WHERE schemaname = 'public'
                  AND tablename = 'sos_messages'
                  AND indexname = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setString(1, indexName);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    /**
     * ACTIVE bir satira resolved_at yazma denemesi check constraint tarafindan reddedilmelidir.
     */
    private boolean canSetResolvedAtWhileActive(Connection connection) throws SQLException {
        connection.setAutoCommit(false);

        try (var statement = connection.createStatement()) {
            statement.executeUpdate(
                    "UPDATE sos_messages SET resolved_at = CURRENT_TIMESTAMP WHERE status = 'ACTIVE'");
            connection.rollback();
            return true;
        } catch (SQLException expected) {
            connection.rollback();
            return false;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private void insertSos(
            Connection connection,
            UUID messageId,
            String originDeviceId,
            String sosType,
            Double latitude,
            Double longitude,
            Instant createdAt,
            Short provinceCode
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

            if (latitude == null) {
                statement.setNull(4, Types.DOUBLE);
            } else {
                statement.setDouble(4, latitude);
            }

            if (longitude == null) {
                statement.setNull(5, Types.DOUBLE);
            } else {
                statement.setDouble(5, longitude);
            }

            statement.setInt(6, 2);
            statement.setInt(7, 70);
            statement.setString(8, "legacy note for " + originDeviceId);
            statement.setObject(9, OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC));

            if (provinceCode == null) {
                statement.setNull(10, Types.SMALLINT);
            } else {
                statement.setShort(10, provinceCode);
            }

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

    private List<LegacySosSnapshot> readLegacySosRows(Connection connection) throws SQLException {
        String sql = """
                SELECT id, message_id, origin_device_id, sos_type, latitude, longitude,
                       people_count, battery_level, note, created_at, received_at, province_code
                FROM sos_messages
                ORDER BY message_id
                """;

        List<LegacySosSnapshot> rows = new ArrayList<>();

        try (var statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                rows.add(readLegacyPart(resultSet));
            }
        }

        return rows;
    }

    private List<SosSnapshot> readSosRows(Connection connection) throws SQLException {
        String sql = """
                SELECT id, message_id, origin_device_id, sos_type, latitude, longitude,
                       people_count, battery_level, note, created_at, received_at, province_code,
                       status, resolved_at, updated_at
                FROM sos_messages
                ORDER BY message_id
                """;

        List<SosSnapshot> rows = new ArrayList<>();

        try (var statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            while (resultSet.next()) {
                rows.add(new SosSnapshot(
                        readLegacyPart(resultSet),
                        resultSet.getString("status"),
                        toInstant(resultSet, "resolved_at"),
                        toInstant(resultSet, "updated_at")
                ));
            }
        }

        return rows;
    }

    private LegacySosSnapshot readLegacyPart(ResultSet resultSet) throws SQLException {
        return new LegacySosSnapshot(
                resultSet.getLong("id"),
                resultSet.getObject("message_id", UUID.class),
                resultSet.getString("origin_device_id"),
                resultSet.getString("sos_type"),
                toDouble(resultSet, "latitude"),
                toDouble(resultSet, "longitude"),
                resultSet.getInt("people_count"),
                resultSet.getInt("battery_level"),
                resultSet.getString("note"),
                toInstant(resultSet, "created_at"),
                toInstant(resultSet, "received_at"),
                toShort(resultSet, "province_code")
        );
    }

    private Double toDouble(ResultSet resultSet, String columnName) throws SQLException {
        double value = resultSet.getDouble(columnName);
        return resultSet.wasNull() ? null : value;
    }

    /** PostgreSQL surucusu SMALLINT degerini Integer olarak dondurur. */
    private Short toShort(ResultSet resultSet, String columnName) throws SQLException {
        short value = resultSet.getShort(columnName);
        return resultSet.wasNull() ? null : value;
    }

    private Instant toInstant(ResultSet resultSet, String columnName) throws SQLException {
        OffsetDateTime value = resultSet.getObject(columnName, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    /** V6 oncesinde de var olan ve migration tarafindan degistirilmemesi gereken alanlar. */
    private record LegacySosSnapshot(
            long id,
            UUID messageId,
            String originDeviceId,
            String sosType,
            Double latitude,
            Double longitude,
            int peopleCount,
            int batteryLevel,
            String note,
            Instant createdAt,
            Instant receivedAt,
            Short provinceCode
    ) {
    }

    private record SosSnapshot(
            LegacySosSnapshot legacyPart,
            String status,
            Instant resolvedAt,
            Instant updatedAt
    ) {
        Instant receivedAt() {
            return legacyPart.receivedAt();
        }
    }
}
