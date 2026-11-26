package se.yrgo.libraryapp.integrations;

import io.jooby.JoobyTest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import se.yrgo.libraryapp.App;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("integration")
@Testcontainers
@JoobyTest(value = App.class, factoryMethod = "createApp")
public class RegisterUserIntegrationTest {

    @Container
    private static MySQLContainer<?> mySQLContainer = new MySQLContainer<>("mysql:8.0.29");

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

    private HttpResponse<String> register(
            HttpClient client, int serverPort,
            String name, String realName, String password)
            throws IOException, InterruptedException {

        String json = String.format(
                "{\"name\":\"%s\",\"realName\":\"%s\",\"password\":\"%s\"}",
                name, realName, password);

        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + serverPort + "/register"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString(json))
                .build();

        return client.send(request, BodyHandlers.ofString());
    }

    private HttpResponse<String> checkAvailability(
            HttpClient client, int serverPort, String name)
            throws IOException, InterruptedException {

        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + serverPort
                        + "/register/available?name=" + name))
                .GET()
                .build();

        return client.send(request, BodyHandlers.ofString());
    }

    @Test
    public void shouldRegisterNewUser(int serverPort)
            throws IOException, InterruptedException {

        HttpClient client = HttpClient.newHttpClient();

        HttpResponse<String> response = register(client, serverPort,
                "newuser", "Bosse Andersson", "TestPassword123");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("true");

        HttpResponse<String> availabilityResponse = checkAvailability(client, serverPort, "newuser");

        assertThat(availabilityResponse.statusCode()).isEqualTo(200);
        assertThat(availabilityResponse.body()).isEqualTo("false");
    }

    @Test
    public void shouldNotRegisterExistingUser(int serverPort)
            throws IOException, InterruptedException {

        HttpClient client = HttpClient.newHttpClient();

        HttpResponse<String> response = register(client, serverPort,
                "test", "Bosse Andersson", "TestPassword123");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("false");
    }

    @Test
    public void shouldReturnTrueForAvailableUsername(int serverPort)
            throws IOException, InterruptedException {

        HttpClient client = HttpClient.newHttpClient();

        HttpResponse<String> response = checkAvailability(client, serverPort, "availableuser");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("true");
    }

    @Test
    public void shouldReturnFalseForTakenUsername(int serverPort)
            throws IOException, InterruptedException {

        HttpClient client = HttpClient.newHttpClient();

        HttpResponse<String> response = checkAvailability(client, serverPort, "test");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("false");
    }
}