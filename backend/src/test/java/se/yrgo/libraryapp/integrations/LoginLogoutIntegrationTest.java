package se.yrgo.libraryapp.integrations;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import io.jooby.JoobyTest;
import org.junit.jupiter.api.AfterAll;
import se.yrgo.libraryapp.App;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.http.HttpRequest.BodyPublishers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("integration")
@Testcontainers
@JoobyTest(value = App.class, factoryMethod = "createApp")
public class LoginLogoutIntegrationTest {
    @Container
    private static MySQLContainer<?> mySQLContainer = new MySQLContainer<>("mysql:8.0.29");

    private HttpClient createClient() {
        CookieManager cookieManager = new CookieManager();
        cookieManager.setCookiePolicy(CookiePolicy.ACCEPT_ALL);

        return HttpClient.newBuilder()
                .cookieHandler(cookieManager)
                .build();
    }

    private HttpResponse<String> sendGet(
            HttpClient client, int serverPort, String path)
            throws IOException, InterruptedException {

        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + serverPort + path))
                .GET()
                .build();

        return client.send(request, BodyHandlers.ofString());
    }

    private HttpResponse<String> login(
            HttpClient client, int serverPort,
            String username, String password)
            throws IOException, InterruptedException {

        String json = String.format(
                "{\"username\":\"%s\",\"password\":\"%s\"}",
                username, password);

        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + serverPort + "/login"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(json))
                .build();

        return client.send(request, BodyHandlers.ofString());
    }

    @Test
    public void alwaysOkToLogout(int serverPort)
            throws IOException, InterruptedException {

        HttpClient client = createClient();

        HttpResponse<String> response = sendGet(client, serverPort, "/logout");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEmpty();
    }

    public static App createApp() {
        System.setProperty("db.url", mySQLContainer.getJdbcUrl());
        System.setProperty("db.user", mySQLContainer.getUsername());
        System.setProperty("db.password", mySQLContainer.getPassword());

        return new App();
    }

    @AfterAll
    static void reset() {
        System.clearProperty("db.url");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
    }

    @Test
    public void shouldLoginAndLogout(int serverPort)
            throws IOException, InterruptedException {

        HttpClient client = createClient();

        // Login
        HttpResponse<String> loginResponse = login(client, serverPort, "test", "yrgoP4ssword");

        assertThat(loginResponse.statusCode()).isEqualTo(200);
        assertThat(loginResponse.body()).isNotEmpty().isNotEqualTo("[]");

        // Check that the user is logged in
        HttpResponse<String> checkResponse = sendGet(client, serverPort, "/login/check");

        assertThat(checkResponse.statusCode()).isEqualTo(200);
        assertThat(checkResponse.body()).isEqualTo(loginResponse.body());

        // Logout
        HttpResponse<String> logoutResponse = sendGet(client, serverPort, "/logout");

        assertThat(logoutResponse.statusCode()).isEqualTo(200);
        assertThat(logoutResponse.body()).isEmpty();

        // Check that the user is logged out
        HttpResponse<String> finalResponse = sendGet(client, serverPort, "/login/check");

        assertThat(finalResponse.statusCode()).isEqualTo(200);
        assertThat(finalResponse.body()).isEqualTo("[]");
    }

    @Test
    public void shouldNotLoginWithInvalidCredentials(int serverPort)
            throws IOException, InterruptedException {

        HttpClient client = createClient();

        // user has written incorrect password
        HttpResponse<String> loginResponse = login(client, serverPort, "test", "wrongPassword");

        assertThat(loginResponse.statusCode()).isEqualTo(401);
        assertThat(loginResponse.body()).isEqualTo("[]");

        // Check that the uesr is not logged in
        HttpResponse<String> checkResponse = sendGet(client, serverPort, "/login/check");

        assertThat(checkResponse.statusCode()).isEqualTo(200);
        assertThat(checkResponse.body()).isEqualTo("[]");
    }
}
