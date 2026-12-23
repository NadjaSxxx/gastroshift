# Development Guide

This guide describes the local test workflow, continuous integration, database migrations, operational logging, and important development practices used in GastroShift.

For application startup instructions, see the [setup guide](SETUP.md).

## Engineering Practices

GastroShift currently uses:

* PostgreSQL persistence
* database versioning with Flyway
* JPA and Hibernate entity mapping
* dedicated request and response DTOs
* Jakarta Bean Validation
* structured JSON error responses
* integration tests with Spring MockMvc
* PostgreSQL integration tests with Testcontainers
* Docker Compose for the local development infrastructure
* OAuth 2.0 resource server authentication
* JWT validation with Keycloak
* role-based endpoint authorization
* OpenAPI 3 documentation generated with springdoc-openapi
* Swagger UI authentication through Authorization Code Flow with PKCE
* Spring Boot Actuator health checks
* SLF4J application logging
* automated builds and tests with GitHub Actions
* dependency vulnerability monitoring and pull-request review

## Maven Wrapper

The project includes the Maven Wrapper, so a separate Maven installation is not required.

Use the wrapper commands from the project root.

### Windows

```powershell
.\mvnw.cmd
```

### macOS and Linux

```bash
./mvnw
```

## Running the Tests

Docker must be running because the integration tests start a temporary PostgreSQL container through Testcontainers.

The automated tests mock JWT processing and therefore do not require a running Keycloak instance.

### Windows

```powershell
.\mvnw.cmd test
```

### macOS and Linux

```bash
./mvnw test
```

The test database is separate from the local development database.

## Clean Test Runs

For a complete verification before committing or opening a pull request, run Maven with `clean`.

### Windows

```powershell
.\mvnw.cmd clean test
```

### macOS and Linux

```bash
./mvnw clean test
```

The `clean` phase removes previously compiled classes, generated files, and earlier test reports before Maven rebuilds and tests the project.

This helps ensure that the result does not depend on stale build output.

## Integration Test Isolation

Controller integration tests share a Spring application context and use a temporary PostgreSQL database managed by Testcontainers.

Each test class must establish a predictable database state. When test data contains foreign-key relationships, dependent records must be deleted before the records they reference.

For example:

1. delete employee unavailability records
2. delete shifts that reference employees
3. delete employees

Tests must not depend on the order in which Maven or GitHub Actions executes test classes.

This is especially important because a test suite may pass in one execution order and fail in another if data from an earlier test class remains in the shared database.

## Continuous Integration

The main GitHub Actions workflow is stored in:

```text
.github/workflows/ci.yml
```

It runs for:

* pull requests targeting `main`
* pushes to `main`

The workflow:

1. checks out the repository
2. configures Java 21
3. enables Maven dependency caching
4. makes the Maven Wrapper executable
5. runs Maven verification

The CI build uses:

```bash
./mvnw --batch-mode --no-transfer-progress verify
```

Dependency changes in pull requests are checked by:

```text
.github/workflows/dependency-review.yml
```

The dependency review fails when a pull request introduces a known vulnerability with `high` or `critical` severity.

The repository also uses:

* the GitHub Dependency Graph
* Dependabot alerts
* required pull-request status checks

A pull request should only be merged after both required checks succeed:

* **Build and test**
* **Dependency review**

A later workflow run on `main` is a separate execution. Temporary external download failures can occasionally affect a new runner even when the pull-request run was successful.

The workflow log should therefore be checked to distinguish application test failures from infrastructure or dependency-download failures.

## Database Migrations

Flyway migrations are stored in:

```text
src/main/resources/db/migration
```

Current migrations:

| Version | Purpose                                         |
|---------|-------------------------------------------------|
| `V1`    | Create the employees table                      |
| `V2`    | Enforce case-insensitive unique employee emails |
| `V3`    | Create the shifts table                         |
| `V4`    | Add employee assignments to shifts              |
| `V5`    | Add unique identity subjects to employees       |
| `V6`    | Create the employee unavailability table        |
| `V7`    | Add publication status to shifts                |

Existing migrations must not be modified after they have been applied.

Schema changes must be introduced through new, consecutively numbered migration files.

During application startup:

1. Flyway applies pending migrations.
2. Hibernate validates that the entity model matches the resulting database schema.

## Adding a Database Change

When introducing a schema change:

1. create a new migration in `src/main/resources/db/migration`
2. use the next available migration version
3. update the corresponding JPA entity
4. start the application against PostgreSQL
5. verify that Flyway applies the migration successfully
6. run the complete automated test suite
7. document the migration in this guide

## Operational Logging

GastroShift uses the SLF4J logging API with the default Spring Boot logging implementation.

Application logs are written to the console. This is suitable for local development and allows a container platform to collect the standard output in a future deployment.

The logging strategy focuses on important state changes and unexpected failures without logging every request or read operation.

### Log Levels

| Level   | Usage                                                            |
|---------|------------------------------------------------------------------|
| `DEBUG` | Detailed development diagnostics and idempotent no-op operations |
| `INFO`  | Successful and important business state changes                  |
| `WARN`  | Unusual but controlled business rejections and data conflicts    |
| `ERROR` | Unexpected technical failures requiring investigation            |

Examples of logged business events include:

* employee creation and updates
* employee active status changes
* employee identity linking
* shift creation, updates, deletion, and publication status changes
* employee assignment and unassignment
* creation and deletion of employee unavailability
* rejected overlapping assignments or unavailability periods
* unexpected database access failures

Read-only operations are not logged individually because this would create large amounts of low-value output.

Log messages use parameter placeholders instead of string concatenation:

```java
log.info(
        "Shift created: shiftId={}, status={}",
        shift.getId(),
        shift.getStatus()
);
```

Successful state changes are logged only after the corresponding persistence operation has completed successfully.

### Sensitive Data

The following data must not be written to application logs:

* passwords
* access tokens
* `Authorization` headers
* client secrets
* private keys
* complete request bodies
* employee names and email addresses
* unavailability notes
* external identity subjects unless specifically required and reviewed

Internal resource IDs may be logged when they are needed to correlate business operations.

Expected validation failures are generally returned to the API client without producing additional application logs.

Unexpected technical failures are logged with their exception so that a stack trace is available for diagnosis.

Production access to logs must be restricted because technical exceptions may still contain internal implementation details.

### Current Limitations

The current implementation provides a basic operational logging baseline. It does not yet include:

* centralized log aggregation
* structured JSON logging
* request correlation IDs
* tamper-resistant audit logging
* log-based alerting
* distributed tracing

These capabilities should be introduced separately as part of the production operations architecture.

## Application Metrics

GastroShift uses Spring Boot Actuator and Micrometer to expose application and runtime metrics.

Two complementary endpoints are available:

| Endpoint               | Format                               | Purpose                          |
|------------------------|--------------------------------------|----------------------------------|
| `/actuator/metrics`    | Actuator JSON                        | Interactive metric inspection    |
| `/actuator/prometheus` | Prometheus text exposition format    | Preparation for metric scraping  |

Unlike the limited health endpoints, both metrics endpoints require authentication with the `MANAGER` role.

The access rules are:

| Endpoint                  | Access requirement |
|---------------------------|--------------------|
| `/actuator/health/**`     | Public             |
| `/actuator/metrics`       | `MANAGER` role     |
| `/actuator/metrics/**`    | `MANAGER` role     |
| `/actuator/prometheus`    | `MANAGER` role     |

Metrics are protected because they can reveal internal information about application behavior, resource usage, API endpoints, security processing, and database connection pools.

Available metric categories include:

* application startup and readiness
* disk capacity
* executor threads and queues
* HTTP request activity
* HikariCP and JDBC connections
* JVM memory and garbage collection
* JVM thread states
* application and system CPU usage
* Logback events
* Spring Security processing

The list of available metric names is dynamic. Some metrics are registered only after the corresponding operation has occurred.

For example, completed HTTP request metrics may appear only after the application has processed HTTP requests.

An individual Actuator metric is available below the metrics endpoint:

```text
/actuator/metrics/jvm.memory.used
```

The Prometheus registry converts Micrometer metric names and units into the Prometheus exposition format. For example:

```text
jvm.memory.used
```

is exposed as a metric similar to:

```text
jvm_memory_used_bytes
```

A Prometheus response contains metadata and labeled measurements:

```text
# HELP jvm_memory_used_bytes The amount of used memory
# TYPE jvm_memory_used_bytes gauge
jvm_memory_used_bytes{area="heap",id="G1 Old Gen"} 1.23456789E8
```

The Prometheus endpoint does not store time series. It only exposes the current measurements in a format that a Prometheus server can scrape.

The current implementation does not yet include:

* a Prometheus monitoring server
* automatic metric scraping
* dedicated monitoring credentials
* long-term time-series storage
* Grafana dashboards
* alerting rules
* custom business metrics

These capabilities should be introduced in separate observability steps.

## Further Documentation

* [Setup and local development](SETUP.md)
* [Keycloak and authentication](KEYCLOAK.md)
* [API guide](API.md)
* [Architecture](ARCHITECTURE.md)