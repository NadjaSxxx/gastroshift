# Development Guide

This guide describes the local test workflow, continuous integration, database migrations, and important development practices used in GastroShift.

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
* automated builds and tests with GitHub Actions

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

For a complete verification before committing or opening a pull request, run Maven with `clean`:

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

The GitHub Actions workflow is stored in:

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

A pull request should only be merged after the required **Build and test** check succeeds.

A later workflow run on `main` is a separate execution. Temporary external download failures can occasionally affect a new runner even when the pull-request run was successful. The workflow log should therefore be checked to distinguish test failures from infrastructure or dependency-download failures.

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

## Further Documentation

* [Setup and local development](SETUP.md)
* [Keycloak and authentication](KEYCLOAK.md)
* [API guide](API.md)
* [Architecture](ARCHITECTURE.md)