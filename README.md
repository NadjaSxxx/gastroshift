# GastroShift

[![CI](https://github.com/NadjaSxxx/gastroshift/actions/workflows/ci.yml/badge.svg)](https://github.com/NadjaSxxx/gastroshift/actions/workflows/ci.yml)

GastroShift is a secured REST backend for managing employees, work shifts, assignments, publication workflows, and employee unavailability in a hospitality business.

The project demonstrates the development of a business-oriented Spring Boot application with PostgreSQL persistence, Keycloak authentication, automated tests, database migrations, API documentation, and continuous integration.

## What GastroShift Does

Restaurant managers can:

* manage employees and their active status
* create, update, publish, and delete shifts
* assign employees to shifts
* prevent overlapping assignments
* respect employee unavailability when planning shifts
* review employee unavailability for a selected time range

Employees can:

* view their own published shifts
* create and review personal unavailability periods
* delete their own unavailability periods

## Core Business Rules

GastroShift enforces important scheduling rules in the service layer:

* new shifts start in `DRAFT` status
* only assigned shifts can be published
* removing an assignment returns a shift to `DRAFT`
* inactive employees cannot receive new assignments
* an employee cannot be assigned to overlapping shifts
* assignments cannot overlap employee unavailability
* unavailability cannot overlap an already assigned shift
* employee self-service only exposes the authenticated employee's data

## Roles and Access

| Role       | Access                                                                                |
|------------|---------------------------------------------------------------------------------------|
| `MANAGER`  | Employee management, shift planning, assignments, publication, and availability views |
| `EMPLOYEE` | Personal published shifts and personal unavailability                                 |

Authentication is provided by Keycloak. GastroShift validates JWT access tokens as an OAuth 2.0 resource server.

## Architecture at a Glance

```mermaid
flowchart LR
    Client["Swagger UI or API client"]
    Keycloak["Keycloak"]
    Security["Spring Security"]
    Application["Controllers and services"]
    Database["JPA and PostgreSQL"]

    Keycloak --> Client
    Client --> Security
    Security --> Application
    Application --> Database
```

The application is organized by business domain:

* `employee`
* `shift`
* `unavailability`
* `selfservice`
* `security`
* `documentation`

Controllers handle HTTP concerns, services enforce business rules, repositories provide database access, and dedicated DTOs define the public API.

For more detail, see the [architecture guide](docs/ARCHITECTURE.md).

## Technology Stack

| Area              | Technology                                           |
|-------------------|------------------------------------------------------|
| Language          | Java 21                                              |
| Framework         | Spring Boot 4.1.0                                    |
| REST API          | Spring Web MVC                                       |
| Persistence       | Spring Data JPA and Hibernate                        |
| Database          | PostgreSQL 18.4                                      |
| Migrations        | Flyway                                               |
| Security          | Spring Security, OAuth 2.0, JWT, Keycloak 26.7.3     |
| API documentation | springdoc-openapi and Swagger UI                     |
| Observability     | Spring Boot Actuator, Micrometer, SLF4J, and Logback |
| Testing           | JUnit, MockMvc, and Testcontainers                   |
| Infrastructure    | Docker Compose                                       |
| Build and CI      | Maven Wrapper and GitHub Actions                     |


## Quick Start for Reviewers

### 1. Clone the Repository

```bash
git clone https://github.com/NadjaSxxx/gastroshift.git
cd gastroshift
```

### 2. Create the Local Environment File

Windows:

```powershell
Copy-Item .env.example .env
```

macOS and Linux:

```bash
cp .env.example .env
```

Replace every `change-me` value in `.env` with a local password.

### 3. Start PostgreSQL and Keycloak

```bash
docker compose up -d
docker compose ps
```

On the first startup, Keycloak automatically imports the local realm, roles, Swagger client, and demo users.

### 4. Start GastroShift

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

macOS and Linux:

```bash
./mvnw spring-boot:run
```

### 5. Explore the API

Open:

```text
http://localhost:8081/swagger-ui/index.html
```

Select **Authorize**, enable the `openid` scope, and sign in with:

```text
Username: manager-demo
Password: value of KEYCLOAK_MANAGER_DEMO_PASSWORD from .env
```

The manager demo user can create employees, shifts, assignments, and other application data directly through Swagger UI.

Detailed setup instructions are available in the [setup guide](docs/SETUP.md).

## API Examples

Create an employee:

```http
POST /api/employees
Content-Type: application/json
```

```json
{
  "firstName": "Mira",
  "lastName": "Beispiel",
  "email": "mira.beispiel@example.com"
}
```

Create a shift:

```http
POST /api/shifts
Content-Type: application/json
```

```json
{
  "startTime": "2027-01-15T10:00:00",
  "endTime": "2027-01-15T16:00:00",
  "position": "Service",
  "notes": "Terrace"
}
```

New shifts are created in `DRAFT` status. After assigning an employee, a manager can publish the shift.

See the [API guide](docs/API.md) for all endpoints, request examples, and response behavior.

## Engineering Highlights

* domain-oriented package structure
* service-layer business rules
* dedicated request and response DTOs
* structured JSON error responses
* Jakarta Bean Validation
* versioned PostgreSQL schema with Flyway
* reproducible Keycloak development realm
* role-based endpoint authorization
* authenticated OpenAPI and Swagger UI
* integration tests against PostgreSQL with Testcontainers
* mocked JWT authentication in controller tests
* automated verification with GitHub Actions
* operational health, liveness, and readiness checks with Spring Boot Actuator
* consistent SLF4J application logging for important business state changes and database failures
* privacy-conscious logging that avoids access tokens, credentials, request bodies, and unnecessary personal data
* protected application metrics for JVM, HTTP, process, and database connection-pool monitoring
* protected Prometheus-compatible metrics exposition through Micrometer

## Running the Tests

Docker must be running because the integration tests use Testcontainers.

Windows:

```powershell
.\mvnw.cmd clean test
```

macOS and Linux:

```bash
./mvnw clean test
```

The tests use a temporary PostgreSQL database and do not require a running Keycloak instance.

## Documentation

| Guide                                           | Content                                                              |
|-------------------------------------------------|----------------------------------------------------------------------|
| [Setup and Local Development](docs/SETUP.md)    | Requirements, configuration, Docker, and application startup         |
| [Keycloak and Authentication](docs/KEYCLOAK.md) | Realm import, roles, demo users, identity linking, and tokens        |
| [API Guide](docs/API.md)                        | Swagger UI, endpoints, requests, responses, and status codes         |
| [Architecture](docs/ARCHITECTURE.md)            | Request flow, application layers, domains, persistence, and security |
| [Development Guide](docs/DEVELOPMENT.md)        | Tests, CI, Testcontainers, Flyway, and development practices         |

## Current Status

GastroShift currently provides a tested backend API with:

* employee and shift management
* shift assignment and publication workflows
* overlap and unavailability validation
* manager and employee authorization
* employee self-service
* interactive Swagger UI
* reproducible local infrastructure
* automated integration tests and CI

The project does not yet include an end-user frontend or a public deployment.

## Roadmap

Planned improvements include:

* recurring weekly availability
* weekly schedule views
* optional demo business data
* a web frontend for managers and employees
* deployment and production configuration

## License

No license has been selected yet.