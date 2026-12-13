package com.Mihael.saferoute;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
@Repository
public class UserRepository {
    public record User(long id,String email,String displayName,String passwordHash){}
    private static final String COLUMNS ="id, email, display_name,password_hash";
    private final JdbcTemplate jdbc;
    public UserRepository(JdbcTemplate jdbc)
    {
        this.jdbc=jdbc;
    }
    public Optional<User> findByEmail(String email)
    {
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE lower(email) = lower(?)",
                this::map,email).stream().findFirst();
    }

    public User create(String email,String displayName,String passwordHash)
    {
        return jdbc.queryForObject(
                "INSERT INTO users (email, display_name, password_hash) VALUES (?, ?, ?) RETURNING " + COLUMNS,
                this::map,email,displayName,passwordHash);

    }
    private User map(ResultSet rs,int rowNum) throws SQLException{
        return new User(
                rs.getLong("id"),
                rs.getString("email"),
                rs.getString("display_name"),
                rs.getString("password_hash")
        );
    }

}
