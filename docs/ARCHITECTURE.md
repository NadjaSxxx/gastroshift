# Architecture

GastroShift is a modular Spring Boot REST backend organized by business domain. It separates HTTP handling, business rules, persistence, authentication, and API representation.

## System Overview

```mermaid
flowchart TD
    Client["Swagger UI or API client"]
    Keycloak["Keycloak"]
    Security["Spring Security"]
    Application["Controllers and services"]
    Persistence["JPA repositories"]
    Database["PostgreSQL"]

    Keycloak -->|"Issues JWT"| Client
    Client -->|"HTTP request with JWT"| Security
    Security -->|"Authorized request"| Application
    Application --> Persistence
    Persistence --> Database
```

Keycloak authenticates users and issues JWT access tokens. Spring Security validates those tokens and maps Keycloak realm roles to Spring authorities.

Authorized requests are passed to REST controllers, which delegate business logic to services. Services use Spring Data JPA repositories to access PostgreSQL.

## Request Flow

A typical request follows this path:

1. A client sends an HTTP request with a JWT access token.
2. Spring Security validates the token and checks the required role.
3. A controller maps the HTTP request to a request DTO.
4. Jakarta Bean Validation checks the request data.
5. A service applies business rules and coordinates persistence.
6. A repository loads or stores JPA entities.
7. The controller converts the resulting entity into a response DTO.
8. Spring Web MVC serializes the response DTO as JSON.

```mermaid
flowchart LR
    Request["HTTP request"] --> Controller
    Controller --> Service
    Service --> Repository
    Repository --> Database["PostgreSQL"]
    Service --> Response["Response DTO"]
```

## Architectural Responsibilities

### Controllers

Controllers define the REST endpoints and handle HTTP-specific concerns:

* path and query parameters
* request bodies
* validation
* HTTP status codes
* conversion of entities into response DTOs

Controllers delegate business decisions to services.

### Services

Services contain the application and domain rules, including:

* employee email uniqueness
* employee activation status
* employee identity linking
* shift time validation
* shift assignment rules
* prevention of overlapping shifts
* prevention of assignments during employee unavailability
* shift publication rules
* employee self-service identity resolution

Services coordinate repositories but do not expose persistence entities directly as API responses.

### Repositories

Repositories extend Spring Data JPA interfaces and provide database access.

They contain:

* standard CRUD operations
* derived query methods
* JPQL queries for overlapping time ranges
* ordered queries for employee self-service data

### Entities

JPA entities represent persisted business data and contain state-changing domain methods where appropriate.

The primary entities are:

* `Employee`
* `Shift`
* `EmployeeUnavailability`

Important relationships include:

* an employee can be assigned to multiple shifts
* a shift can have at most one assigned employee
* an employee can have multiple unavailability periods
* an employee can be linked to one unique Keycloak identity subject

### Request and Response DTOs

Request DTOs model incoming API data and define validation constraints.

Response DTOs provide a stable API representation without exposing JPA entities directly. Static `from(...)` factory methods convert entities into response objects.

This separation prevents persistence details from unintentionally becoming part of the public API.

## Business Domains

The source code is organized by business domain instead of by technical layer:

```text
com.github.nadjasxxx.gastroshift
├── documentation
├── employee
├── security
├── selfservice
├── shift
└── unavailability
```

Each business package contains the controllers, services, repositories, DTOs, entities, and exceptions relevant to that domain.

This keeps related behavior close together and makes individual features easier to locate.

### `documentation`

Contains the OpenAPI and Swagger UI configuration.

### `employee`

Contains employee management, identity linking, activation status, persistence, DTOs, and employee-related exceptions.

### `security`

Contains Spring Security configuration, JWT authentication conversion, and Keycloak realm-role mapping.

### `selfservice`

Contains services and endpoints that identify the current employee through the JWT `sub` claim.

Employees do not submit their database employee ID to self-service endpoints. The application resolves the employee from the authenticated identity.

### `shift`

Contains shift management, employee assignments, publication status, overlap validation, persistence, DTOs, and shift-related exceptions.

New shifts start in `DRAFT` status. Only assigned shifts can be changed to `PUBLISHED`. Removing an assignment automatically returns a shift to `DRAFT`.

### `unavailability`

Contains employee unavailability periods and the rules that prevent conflicts with other unavailability periods or assigned shifts.

## Security Architecture

GastroShift acts as an OAuth 2.0 resource server.

Keycloak is responsible for:

* authenticating users
* managing the `MANAGER` and `EMPLOYEE` realm roles
* issuing signed JWT access tokens
* providing the Authorization Code Flow with PKCE for Swagger UI

Spring Security is responsible for:

* validating JWT signatures and claims
* extracting Keycloak realm roles
* converting roles into Spring authorities
* protecting endpoints based on those authorities

Authorization is divided into two main areas:

| Endpoint group | Required role |
|----------------|---------------|
| `/api/me/**`   | `EMPLOYEE`    |
| Other `/api/**` endpoints | `MANAGER` |

## Persistence Architecture

PostgreSQL stores the application data. Spring Data JPA and Hibernate map Java entities to database tables.

Flyway owns schema evolution. Versioned SQL migrations are applied before Hibernate validates the entity mappings.

```mermaid
flowchart LR
    Migration["Flyway migrations"] --> Schema["PostgreSQL schema"]
    Entity["JPA entities"] --> Validation["Hibernate validation"]
    Schema --> Validation
```

Hibernate uses:

```properties
spring.jpa.hibernate.ddl-auto=validate
```

This means Hibernate checks the schema but does not create or modify it. Structural database changes must be introduced through Flyway migrations.

## Error Handling

Domain and validation exceptions are converted into consistent JSON error responses by a global exception handler.

A typical response contains:

```json
{
  "status": 409,
  "error": "Conflict",
  "message": "Employee already has an overlapping shift",
  "timestamp": "2026-09-10T12:00:00Z"
}
```

This keeps error handling consistent across the API and prevents controllers from duplicating error-response logic.

## Technology Stack

| Area | Technology |
|------|------------|
| Language | Java 21 |
| Application framework | Spring Boot 4.1.0 |
| HTTP API | Spring Web MVC |
| Validation | Jakarta Bean Validation |
| Persistence | Spring Data JPA and Hibernate |
| Database | PostgreSQL 18.4 |
| Database migrations | Flyway |
| Authentication and authorization | Spring Security and Keycloak 26.7.3 |
| API documentation | springdoc-openapi and Swagger UI |
| Local infrastructure | Docker Compose |
| Build | Maven Wrapper |
| Testing | JUnit, MockMvc, and Testcontainers |
| Continuous integration | GitHub Actions |

## Project Structure

```text
.github/
  workflows/
    ci.yml

docs/
  API.md
  ARCHITECTURE.md
  DEVELOPMENT.md
  KEYCLOAK.md
  SETUP.md

keycloak/
  gastroshift-realm.json

src/
  main/
    java/
      com.github.nadjasxxx.gastroshift/
        documentation/
        employee/
        security/
        selfservice/
        shift/
        unavailability/
    resources/
      db/
        migration/
      application.properties

  test/
    java/
      com.github.nadjasxxx.gastroshift/
        employee/
        security/
        selfservice/
        shift/
        unavailability/
```

Additional root-level files include:

* `compose.yaml` for the local PostgreSQL and Keycloak services
* `.env.example` for local configuration placeholders
* `pom.xml` for Maven dependencies and build configuration
* `mvnw` and `mvnw.cmd` for reproducible Maven execution
* `README.md` for the repository overview

## Further Documentation

* [Setup and local development](SETUP.md)
* [Keycloak and authentication](KEYCLOAK.md)
* [API guide](API.md)
* [Development guide](DEVELOPMENT.md)