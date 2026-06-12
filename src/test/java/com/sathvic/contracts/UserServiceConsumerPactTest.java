package com.sathvic.contracts;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.LambdaDsl;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import com.sathvic.contracts.client.UserServiceClient;
import com.sathvic.contracts.model.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * CONSUMER-SIDE contract tests.
 *
 * Each @Pact method declares an expected interaction. The test then exercises
 * the real UserServiceClient against a Pact mock server that plays the
 * provider's role. If the client behaves as declared, Pact writes the
 * contract to target/pacts/UserManagementConsumer-UserManagementProvider.json.
 *
 * That pact file is the input for the provider verification test.
 */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = UserServiceConsumerPactTest.PROVIDER, pactVersion = PactSpecVersion.V3)
class UserServiceConsumerPactTest {

    static final String PROVIDER = "UserManagementProvider";
    static final String CONSUMER = "UserManagementConsumer";

    private static final Map<String, String> JSON_HEADERS = Map.of("Content-Type", "application/json");

    /* ---------------- Interaction 1: GET /users ---------------- */

    @Pact(consumer = CONSUMER, provider = PROVIDER)
    RequestResponsePact getAllUsersPact(PactDslWithProvider builder) {
        return builder
                .given("users exist")
                .uponReceiving("a request for all users")
                    .path("/users")
                    .method("GET")
                .willRespondWith()
                    .status(200)
                    .headers(JSON_HEADERS)
                    .body(LambdaDsl.newJsonArrayMinLike(1, array ->
                            array.object(user -> {
                                user.numberType("id", 1);
                                user.stringType("name", "Alice Johnson");
                                user.stringType("email", "alice.johnson@example.com");
                            })
                    ).build())
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "getAllUsersPact")
    void getAllUsers_returnsUserList(MockServer mockServer) throws Exception {
        UserServiceClient client = new UserServiceClient(mockServer.getUrl());

        List<User> users = client.getUsers();

        assertFalse(users.isEmpty(), "Expected at least one user");
        assertEquals(1, users.get(0).getId());
        assertEquals("Alice Johnson", users.get(0).getName());
        assertEquals("alice.johnson@example.com", users.get(0).getEmail());
    }

    /* ---------------- Interaction 2: GET /users/{id} (found) ---------------- */

    @Pact(consumer = CONSUMER, provider = PROVIDER)
    RequestResponsePact getUserByIdPact(PactDslWithProvider builder) {
        return builder
                .given("a user with ID 1 exists")
                .uponReceiving("a request for user 1")
                    .path("/users/1")
                    .method("GET")
                .willRespondWith()
                    .status(200)
                    .headers(JSON_HEADERS)
                    .body(LambdaDsl.newJsonBody(user -> {
                        user.numberType("id", 1);
                        user.stringType("name", "Alice Johnson");
                        user.stringType("email", "alice.johnson@example.com");
                    }).build())
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "getUserByIdPact")
    void getUserById_returnsUser(MockServer mockServer) throws Exception {
        UserServiceClient client = new UserServiceClient(mockServer.getUrl());

        User user = client.getUserById(1);

        assertEquals(1, user.getId());
        assertEquals("Alice Johnson", user.getName());
        assertEquals("alice.johnson@example.com", user.getEmail());
    }

    /* ---------------- Interaction 3: GET /users/{id} (not found) ---------------- */

    @Pact(consumer = CONSUMER, provider = PROVIDER)
    RequestResponsePact getMissingUserPact(PactDslWithProvider builder) {
        return builder
                .given("a user with ID 999 does not exist")
                .uponReceiving("a request for the non-existent user 999")
                    .path("/users/999")
                    .method("GET")
                .willRespondWith()
                    .status(404)
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "getMissingUserPact")
    void getMissingUser_throwsNotFound(MockServer mockServer) {
        UserServiceClient client = new UserServiceClient(mockServer.getUrl());

        assertThrows(UserServiceClient.UserNotFoundException.class,
                () -> client.getUserById(999));
    }
}
