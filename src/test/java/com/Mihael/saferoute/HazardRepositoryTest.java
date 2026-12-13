package com.Mihael.saferoute;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
@SpringBootTest(properties = "saferoute.data.path=data/sample.osm")
class HazardRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:16-3.4").asCompatibleSubstituteFor("postgres"));

    @Autowired
    HazardRepository hazards;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void cleanTables() {
        jdbc.update("DELETE FROM hazards");
        jdbc.update("DELETE FROM users");
    }

    private long newUser(String email) {
        return jdbc.queryForObject(
                "INSERT INTO users (email, display_name, password_hash) VALUES (?, ?, ?) RETURNING id",
                Long.class, email, "Test User", "not-a-real-hash");
    }

    @Test
    void postgisIsInstalled() {
        assertThat(jdbc.queryForObject("SELECT PostGIS_Version()", String.class)).isNotBlank();
    }

    @Test
    void createdHazardIsReturnedAsActive() {
        long user = newUser("a@example.com");
        hazards.create("pothole", "deep one", 46.7700, 23.5900, 30, user);
        assertThat(hazards.findActive()).hasSize(1);
    }

    @Test
    void expiredHazardIsNotReturned() {
        jdbc.update("""
                INSERT INTO hazards (type, description, location, created_at, expires_at)
                VALUES ('pothole', 'old', ST_SetSRID(ST_MakePoint(23.59, 46.77), 4326),
                        now() - interval '2 days', now() - interval '1 day')
                """);
        assertThat(hazards.findActive()).isEmpty();
    }

    @Test
    void duplicateIsDetectedOnlyForSameTypeWithinRadius() {
        long user = newUser("b@example.com");
        hazards.create("pothole", "x", 46.7700, 23.5900, 30, user);
        assertThat(hazards.existsActiveNearby("pothole", 46.77004, 23.5900, 25)).isTrue();
        assertThat(hazards.existsActiveNearby("pothole", 46.7705, 23.5900, 25)).isFalse();
        assertThat(hazards.existsActiveNearby("broken_glass", 46.77004, 23.5900, 25)).isFalse();
    }

    @Test
    void reportsAreCountedPerUser() {
        long first = newUser("c@example.com");
        long second = newUser("d@example.com");
        for (int i = 0; i < 3; i++) {
            hazards.create("pothole", "x", 46.77 + i * 0.01, 23.59, 30, first);
        }
        assertThat(hazards.countByUserSince(first, 24)).isEqualTo(3);
        assertThat(hazards.countByUserSince(second, 24)).isZero();
    }

    @Test
    void databaseRejectsUnknownHazardType() {
        long user = newUser("e@example.com");
        assertThatThrownBy(() -> hazards.create("banana", "x", 46.77, 23.59, 30, user))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}