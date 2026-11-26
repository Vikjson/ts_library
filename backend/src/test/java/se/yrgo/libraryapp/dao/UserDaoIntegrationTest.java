package se.yrgo.libraryapp.dao;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import se.yrgo.libraryapp.entities.LoginInfo;
import se.yrgo.libraryapp.entities.User;
import se.yrgo.libraryapp.entities.UserId;
import java.sql.Connection;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Tag("integration")
@Testcontainers
public class UserDaoIntegrationTest {

    @Container
    private static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0.29");

    private static DataSource ds;

    @BeforeAll
    static void setup() {
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl(mysql.getJdbcUrl());
        hikariConfig.setUsername(mysql.getUsername());
        hikariConfig.setPassword(mysql.getPassword());
        hikariConfig.setDriverClassName(mysql.getDriverClassName());
        UserDaoIntegrationTest.ds = new HikariDataSource(hikariConfig);

        Flyway flyway = Flyway.configure().dataSource(ds).load();
        flyway.migrate();
    }

    @Test
    void getUserById() {
        // this data comes from the test migration files
        final String username = "test";
        final UserId userId = UserId.of(1);
        UserDao userDao = new UserDao(ds);
        Optional<User> maybeUser = userDao.get(Integer.toString(userId.getId()));
        assertThat(maybeUser).isPresent();
        assertThat(maybeUser.get().getName()).isEqualTo(username);
        assertThat(maybeUser.get().getId()).isEqualTo(userId);
    }

    @Test
    void getNonExistingUser() {
        UserDao userDao = new UserDao(ds);

        Optional<User> searchResult = userDao.get("99999");

        assertThat(searchResult).isEmpty();
    }

    @Test
    void isNameAvailableshouldReturnTrueIfUsernameIsAvailable() {
        UserDao userDao = new UserDao(ds);

        boolean isAvailable = userDao.isNameAvailable("availableUserName123");

        assertThat(isAvailable).isTrue();
    }

    @Test
    void shouldRegisterUser() throws SQLException {
        UserDao userDao = new UserDao(ds);

        String username = "newTestUser";
        String passwordHash = "hashedPassword555";

        boolean registered = userDao.register(username, "Bosse Snedsladd", passwordHash);
        assertThat(registered).isTrue();

        LoginInfo loginInfo = userDao.getLoginInfo(username).orElseThrow();
        assertThat(loginInfo.getPasswordHash()).isEqualTo(passwordHash);

        User user = userDao.get(
                loginInfo.getUserId().toString()).orElseThrow();
        assertThat(user.getName()).isEqualTo(username);
        assertThat(user.getRealname()).isEqualTo("Bosse Snedsladd");

        try (Connection conn = ds.getConnection();
                PreparedStatement ps = conn.prepareStatement(
                        "SELECT role_id FROM user_role WHERE user_id = ?")) {

            ps.setInt(1, loginInfo.getUserId().getId());

            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getInt("role_id")).isEqualTo(2);
            }
        }
    }
}