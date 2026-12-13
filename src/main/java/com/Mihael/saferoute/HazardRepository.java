package com.Mihael.saferoute;
import org.springframework.stereotype.Repository;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
@Repository
public class HazardRepository {
    public record Hazard(long id, String type, String description, double lat, double lon, Instant createdAt,Instant expiresAt)
    {

    }
    private static final String COLUMNS= "id, type, description, ST_Y(location) AS lat, ST_X(location) AS lon, created_at, expires_at";

    private final JdbcTemplate jdbc;
    public HazardRepository(JdbcTemplate jdbc)
    {
        this.jdbc=jdbc;
    }
    public Hazard create(String type, String description, double lat, double lon, int daysValid, long userId) {
        return jdbc.queryForObject(
                "INSERT INTO hazards (type, description, location, expires_at, user_id) "
                        + "VALUES (?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326), now() + (? * interval '1 day'), ?) "
                        + "RETURNING " + COLUMNS,
                this::map, type, description, lon, lat, daysValid, userId);
    }
    public List<Hazard> findActive()
    {
        return jdbc.query(
            "SELECT " + COLUMNS + " FROM hazards WHERE expires_at > now() ORDER BY created_at DESC",
            this::map);
    }

    private Hazard map(ResultSet rs,int rowNum) throws SQLException{
        return new Hazard(
                rs.getLong("id"),
                rs.getString("type"),
                rs.getString("description"),
                rs.getDouble("lat"),
                rs.getDouble("lon"),
                rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("expires_at").toInstant());

    }
    public long countByUserSince(long userId, int hours) {
        Long count = jdbc.queryForObject(
                "SELECT count(*) FROM hazards WHERE user_id = ? AND created_at > now() - (? * interval '1 hour')",
                Long.class, userId, hours);
        return count == null ? 0 : count;
    }

    public boolean existsActiveNearby(String type, double lat, double lon, double meters) {
        Boolean exists = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM hazards WHERE type = ? AND expires_at > now() "
                        + "AND ST_DWithin(location::geography, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?))",
                Boolean.class, type, lon, lat, meters);
        return Boolean.TRUE.equals(exists);
    }
}
