# API Contract Testing Suite (Java + Pact + JUnit 5)

Automated **consumer-driven contract testing** for a hypothetical **User Management** service, built with [Pact JVM](https://docs.pact.io/implementation_guides/jvm) and JUnit 5.

In microservice architectures, integration bugs often come from the consumer and provider drifting apart. Contract testing catches this early: the **consumer** records its expectations of the API into a *pact* (contract) file, and the **provider** is then verified against that exact contract — no shared environment or end-to-end test setup required.

## What's in this repo

| Component | File | Role |
|---|---|---|
| Consumer client | `src/main/java/.../client/UserServiceClient.java` | HTTP client a consumer app would use (`java.net.http` + Jackson) |
| Provider implementation | `src/main/java/.../provider/UserManagementServer.java` | Lightweight User Management API on the JDK's built-in `HttpServer` |
| Shared model | `src/main/java/.../model/User.java` | The `User` resource |
| **Consumer contract tests** | `src/test/java/.../UserServiceConsumerPactTest.java` | Exercises the client against a Pact mock server; **generates** the pact file |
| **Provider verification test** | `src/test/java/.../UserServiceProviderPactTest.java` | Boots the provider and **replays** the pact file against it |

### Contracted interactions

The contract covers two distinct endpoints (plus a negative case):

1. `GET /users` → `200` with a JSON array of users
2. `GET /users/1` → `200` with a single user
3. `GET /users/999` → `404` when the user does not exist

Provider states (`users exist`, `a user with ID 1 exists`, `a user with ID 999 does not exist`) link each consumer expectation to the matching provider setup.

## Prerequisites

- **JDK 17+** (`java -version`)
- **Maven 3.8+** (`mvn -version`)

No other services or installs needed — the Pact mock server and the provider both run in-process during the tests.

## Running the tests

```bash
mvn clean test
```

This runs everything in the correct order:

1. `UserServiceConsumerPactTest` runs first (Surefire is configured for alphabetical order), exercising `UserServiceClient` against a Pact mock server. On success, Pact writes the contract to:
   ```
   target/pacts/UserManagementConsumer-UserManagementProvider.json
   ```
2. `UserServiceProviderPactTest` then loads that pact file, starts `UserManagementServer` on a random free port, replays each recorded interaction against it, and verifies every response satisfies the contract.

To run each side individually:

```bash
# Consumer side only (generates the pact file)
mvn test -Dtest=UserServiceConsumerPactTest

# Provider side only (requires the pact file from the step above)
mvn test -Dtest=UserServiceProviderPactTest
```

## Interpreting the results

**Consumer tests** pass when the client sends exactly the requests it declared and correctly handles the declared responses. A failure here means the *consumer's own expectations* are inconsistent (e.g., the client called a different path or mis-parsed the body).

**Provider verification** output lists each interaction and the checks performed, e.g.:

```
Verifying a pact between UserManagementConsumer and UserManagementProvider
  [Using File target/pacts/UserManagementConsumer-UserManagementProvider.json]
  Given users exist
  a request for all users
    returns a response which
      has status code 200 (OK)
      has a matching body (OK)
```

A provider failure means the real provider **broke the contract** — wrong status code, missing field, wrong type, etc. Pact prints a diff of expected vs. actual so you can see exactly which part of the contract was violated. The pact JSON in `target/pacts/` is itself the human-readable contract verification artifact.

Because the body matchers use **type matching** (`numberType`, `stringType`) rather than exact values, the provider is free to return different data — it only has to honor the *shape* of the contract. That's the point of contract testing: structure over snapshots.

## Project layout

```
.
├── pom.xml
├── README.md
└── src
    ├── main/java/com/sathvic/contracts
    │   ├── client/UserServiceClient.java
    │   ├── model/User.java
    │   └── provider/UserManagementServer.java
    └── test/java/com/sathvic/contracts
        ├── UserServiceConsumerPactTest.java
        └── UserServiceProviderPactTest.java
```

## Notes & possible extensions

- In a real organization, the generated pact files would be published to a **Pact Broker** so consumer and provider teams can verify independently in CI. Here, verification reads directly from `target/pacts/` to keep the suite self-contained (`pact.verifier.publishResults` is set to `false`).
- Natural next steps: add `POST /users` to the contract, wire the suite into GitHub Actions, or point the provider test at a real Spring Boot service instead of the lightweight JDK server.
