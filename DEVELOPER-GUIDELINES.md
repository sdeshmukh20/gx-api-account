# gx-api-account Developer Guidelines

## Repository Role

REST API-only Spring Boot backend. It may expose JSON APIs and health/metrics endpoints, but must not render HTML or server-side views.

## Java and Package Layout

- Java 21.0.8 is the approved runtime; Java 17 is POC-only.
- Spring Boot 3.5.x and Spring Cloud 2025.0.1.
- Base package: `com.gx.accountservice`.

```text
src/main/java/com/gx/accountservice/
├── GxApiAccountApplication.java
├── config/
├── controller/
├── service/
├── repository/
├── model/
├── exception/
└── security/

src/test/java/com/gx/accountservice/
```

## Package Responsibilities

- `config`: properties, CORS policy, OpenTelemetry, tracing, and infrastructure clients.
- `controller`: generated-interface implementations only; no business logic.
- `service`: business use cases and domain rules; no HTTP concerns.
- `repository`: persistence access for the service-owned database only.
- `model`: internal/domain entities only; generated DTOs belong in `target/generated-sources/openapi`.
- `exception`: global exception mapping and stable API error codes.
- `security`: OIDC bearer validation and authorization future configuration.

## Coding Style

- Constructor injection; avoid field injection.
- PascalCase classes, camelCase methods/fields/constants as `UPPER_SNAKE_CASE`.
- Keep controllers thin.
- Use DTO mapping between persistence entities and API models.
- Prefer explicit methods and immutable configuration properties.
- Format Maven/Java code consistently; run Maven tests before committing.

## API Contract

- Depend on `com.gx:gx-lib-api-account:1.0.0`.
- Extract `openapi/gx-api-account.yaml` during Maven generation.
- Generate API interfaces under `com.gx.accountservice.api`.
- Generate DTOs under `com.gx.accountservice.model`.
- Controllers implement generated interfaces.
- Never manually edit generated files.

## HTTP Logging and Correlation

- Read `X-Request-ID`; generate a UUID when absent.
- Put `request-id`, `user-id`, `trace-id`, and `span-id` in SLF4J MDC.
- Return `X-Request-ID` on success and failure responses.
- Forward `X-Request-ID` to downstream HTTP calls.
- Use `user-id=anonymous` for public requests.

Example request completion log:

```text
level=INFO service=gx-api-account request-id=<uuid> user-id=anonymous method=GET path=/api/public/dashboard-message status=200 duration-ms=12 event=dashboard_message_loaded
```

- `TRACE`: framework/protocol detail only.
- `DEBUG`: sanitized parameters, route/configuration decisions, generation diagnostics.
- `INFO`: startup, health transitions, route calls, successful API operations.
- `WARN`: retries, degraded dependencies, slow requests, repeated 4xx responses.
- `ERROR`: HTTP 5xx, exceptions, contract mismatch, infrastructure failures.

Never log bearer tokens, passwords, secrets, authorization headers, cookies, full request/response bodies, or personal data.

## Testing

- JUnit 5 unit tests.
- Spring Test controller tests.
- Health, public route, CORS, 404, and 503 tests.
- Run `mvn test` before commits.
