package com.sathvic.contracts.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sathvic.contracts.model.User;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The PROVIDER side: a deliberately lightweight implementation of the
 * User Management API, built on the JDK's built-in {@link HttpServer}
 * (no web framework needed).
 *
 * Endpoints:
 *   GET /users        -> 200, JSON array of users
 *   GET /users/{id}   -> 200 with the user, or 404 if it does not exist
 *
 * The Pact provider verification test boots this server and replays the
 * recorded consumer interactions against it.
 */
public class UserManagementServer {

    private final HttpServer server;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<Long, User> users = new ConcurrentHashMap<>();

    public UserManagementServer(int port) throws IOException {
        // Port 0 lets the OS pick a free port; query it via getPort().
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext("/users", this::handleUsers);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    /* ---------------- State management (used by Pact @State callbacks) ---------------- */

    public void clearUsers() {
        users.clear();
    }

    public void addUser(User user) {
        users.put(user.getId(), user);
    }

    public void seedDefaultUsers() {
        clearUsers();
        addUser(new User(1, "Alice Johnson", "alice.johnson@example.com"));
        addUser(new User(2, "Bob Smith", "bob.smith@example.com"));
    }

    /* ---------------- Request handling ---------------- */

    private void handleUsers(HttpExchange exchange) throws IOException {
        try {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                respond(exchange, 405, "{\"error\":\"Method Not Allowed\"}");
                return;
            }

            String path = exchange.getRequestURI().getPath();

            if (path.equals("/users") || path.equals("/users/")) {
                List<User> all = new ArrayList<>(users.values());
                all.sort((a, b) -> Long.compare(a.getId(), b.getId()));
                respond(exchange, 200, objectMapper.writeValueAsString(all));
                return;
            }

            // Match /users/{id}
            String[] parts = path.split("/");
            if (parts.length == 3) {
                Optional<Long> id = parseId(parts[2]);
                if (id.isPresent()) {
                    User user = users.get(id.get());
                    if (user != null) {
                        respond(exchange, 200, objectMapper.writeValueAsString(user));
                    } else {
                        respond(exchange, 404, "{\"error\":\"User not found\"}");
                    }
                    return;
                }
            }

            respond(exchange, 404, "{\"error\":\"Not found\"}");
        } finally {
            exchange.close();
        }
    }

    private Optional<Long> parseId(String raw) {
        try {
            return Optional.of(Long.parseLong(raw));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private void respond(HttpExchange exchange, int status, String jsonBody) throws IOException {
        byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
