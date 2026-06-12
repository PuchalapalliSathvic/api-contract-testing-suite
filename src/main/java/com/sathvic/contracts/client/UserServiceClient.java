package com.sathvic.contracts.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sathvic.contracts.model.User;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

/**
 * The CONSUMER side: a thin HTTP client that the consumer application would use
 * to talk to the User Management provider.
 *
 * The Pact consumer tests exercise this class against a Pact mock server, which
 * records the expected interactions into a pact (contract) file.
 */
public class UserServiceClient {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;

    public UserServiceClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        this.objectMapper = new ObjectMapper();
    }

    /** GET /users - fetch all users. */
    public List<User> getUsers() throws IOException, InterruptedException {
        HttpResponse<String> response = send("/users");
        if (response.statusCode() != 200) {
            throw new UserServiceException("Unexpected status fetching users: " + response.statusCode());
        }
        return Arrays.asList(objectMapper.readValue(response.body(), User[].class));
    }

    /** GET /users/{id} - fetch a single user by ID. */
    public User getUserById(long id) throws IOException, InterruptedException {
        HttpResponse<String> response = send("/users/" + id);
        if (response.statusCode() == 404) {
            throw new UserNotFoundException("User " + id + " was not found");
        }
        if (response.statusCode() != 200) {
            throw new UserServiceException("Unexpected status fetching user " + id + ": " + response.statusCode());
        }
        return objectMapper.readValue(response.body(), User.class);
    }

    private HttpResponse<String> send(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Accept", "application/json")
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /** Thrown when the provider returns 404 for a user lookup. */
    public static class UserNotFoundException extends RuntimeException {
        public UserNotFoundException(String message) {
            super(message);
        }
    }

    /** Thrown for any other unexpected provider response. */
    public static class UserServiceException extends RuntimeException {
        public UserServiceException(String message) {
            super(message);
        }
    }
}
