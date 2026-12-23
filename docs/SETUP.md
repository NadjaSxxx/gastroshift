# Setup and Local Development

This guide explains how to run GastroShift locally with PostgreSQL and Keycloak.

For a short project overview, see the [main README](../README.md).

## Requirements

Install the following tools before running the project:

* Java 21 with current security updates
* Docker Desktop
* Git

A separate Maven installation is not required because the project includes the Maven Wrapper.

## Quick Start

Clone the repository and enter the project directory:

```bash
git clone https://github.com/NadjaSxxx/gastroshift.git
cd gastroshift
```

Create the local environment file.

### Windows

```powershell
Copy-Item .env.example .env
```

### macOS and Linux

```bash
cp .env.example .env
```

Open `.env` and replace every `change-me` value with a local password. Use different passwords for the Keycloak administrator, manager demo user, and employee demo user.

Start PostgreSQL and Keycloak:

```bash
docker compose up -d
```

Check the container status:

```bash
docker compose ps
```

During its first startup, Keycloak automatically imports the `gastroshift` realm, its roles, the Swagger UI client, and the demo users.

Start the application.

### Windows

```powershell
.\mvnw.cmd spring-boot:run
```

### macOS and Linux

```bash
./mvnw spring-boot:run
```

Open Swagger UI:

```text
http://localhost:8081/swagger-ui/index.html
```

Select **Authorize**, enable the `openid` scope, and sign in as:

```text
manager-demo
```

Use the password configured through `KEYCLOAK_MANAGER_DEMO_PASSWORD` in `.env`.

The manager demo user can create employees, shifts, and other application data through Swagger UI. No client secret is required for the browser-based login.

## Configuration

Create a `.env` file in the project root by copying `.env.example`.

The file contains the following configuration:

```properties
POSTGRES_DB=gastroshift
POSTGRES_USER=gastroshift
POSTGRES_PASSWORD=change-me
KEYCLOAK_ADMIN_USERNAME=admin
KEYCLOAK_ADMIN_PASSWORD=change-me
KEYCLOAK_MANAGER_DEMO_PASSWORD=change-me
KEYCLOAK_EMPLOYEE_DEMO_PASSWORD=change-me
```

Replace all `change-me` values before starting the development environment.

Use separate passwords for:

* PostgreSQL
* the Keycloak bootstrap administrator
* the manager demo user
* the employee demo user

Do not commit `.env` to Git. The committed `.env.example` file contains placeholders only.

The application imports `.env` through:

```properties
spring.config.import=optional:file:.env[.properties]
```

The local services use the following addresses:

| Service         | Address                                       |
|-----------------|-----------------------------------------------|
| GastroShift API | `http://localhost:8081`                       |
| Swagger UI      | `http://localhost:8081/swagger-ui/index.html` |
| Keycloak        | `http://localhost:8080`                       |
| PostgreSQL      | `localhost:5432`                              |

The Keycloak administration console uses the bootstrap administrator credentials configured in `.env`.

## Running the Development Infrastructure

Start PostgreSQL and Keycloak:

```bash
docker compose up -d
```

On the first startup of a fresh Keycloak data volume, Keycloak imports `keycloak/gastroshift-realm.json`. The import creates the realm, application roles, Swagger UI client, and local demo users.

If the realm already exists, Keycloak skips the import and preserves the existing configuration.

Check the service status:

```bash
docker compose ps
```

PostgreSQL should report `healthy`. Keycloak may require a little more time during its first startup.

View the service logs:

```bash
docker compose logs postgres
docker compose logs keycloak
```

Stop both services without deleting their data:

```bash
docker compose stop
```

Avoid the following command unless you intentionally want to delete both the local PostgreSQL data and the local Keycloak configuration:

```bash
docker compose down -v
```

## Running the Application

Flyway applies pending database migrations automatically during startup. Hibernate then validates that the entity model matches the database schema.

### Windows

```powershell
.\mvnw.cmd spring-boot:run
```

### macOS and Linux

```bash
./mvnw spring-boot:run
```

The application starts on:

```text
http://localhost:8081
```

Swagger UI is available at:

```text
http://localhost:8081/swagger-ui/index.html
```

## Health Checks

GastroShift exposes limited Spring Boot Actuator health endpoints:

| Endpoint                            | Purpose                                    |
|-------------------------------------|--------------------------------------------|
| `/actuator/health`                  | Report the overall application health      |
| `/actuator/health/liveness`         | Report whether the application is alive    |
| `/actuator/health/readiness`        | Report whether the instance accepts traffic |

The health endpoints are intentionally accessible without an access token so that container platforms and load balancers can use them.

Health component details are not exposed publicly. A successful response has the following form:

```json
{
  "status": "UP"
}
```

The application must be running before the endpoints can be checked.

Check the overall application health in PowerShell:

```powershell
Invoke-RestMethod `
    -Method Get `
    -Uri "http://localhost:8081/actuator/health"
```

Check the liveness state:

```powershell
Invoke-RestMethod `
    -Method Get `
    -Uri "http://localhost:8081/actuator/health/liveness"
```

Check the readiness state:

```powershell
Invoke-RestMethod `
    -Method Get `
    -Uri "http://localhost:8081/actuator/health/readiness"
```

The three endpoints should return a status of `UP` while the application is operating normally.

The endpoints have different purposes:

* **Health** provides the aggregated application health.
* **Liveness** indicates whether the application process is functioning and should not normally depend on external services.
* **Readiness** indicates whether the application instance is ready to receive traffic.

In a production deployment, access to management endpoints should additionally be restricted at the network or platform level. Only the endpoints required by the deployment platform should be exposed.

## Inspecting Application Metrics

Application metrics are available through two endpoints:

| Endpoint               | Format                            |
|------------------------|-----------------------------------|
| `/actuator/metrics`    | Actuator JSON                     |
| `/actuator/prometheus` | Prometheus text exposition format |

Both endpoints require an access token containing the `MANAGER` realm role.

Requests behave as follows:

| Authentication              | Result             |
|-----------------------------|--------------------|
| no access token             | `401 Unauthorized` |
| valid token with `EMPLOYEE` | `403 Forbidden`    |
| valid token with `MANAGER`  | `200 OK`           |

### Actuator Metrics

If a manager access token is already stored in the PowerShell variable `$managerAccessToken`, list the available metrics with:

```powershell
Invoke-RestMethod `
    -Method Get `
    -Uri "http://localhost:8081/actuator/metrics" `
    -Headers @{
        Authorization = "Bearer $managerAccessToken"
    }
```

Inspect an individual JVM memory metric with:

```powershell
Invoke-RestMethod `
    -Method Get `
    -Uri "http://localhost:8081/actuator/metrics/jvm.memory.used" `
    -Headers @{
        Authorization = "Bearer $managerAccessToken"
    }
```

The available metrics depend on application activity and may change during the lifetime of the process.

### Prometheus Exposition

Retrieve the Prometheus-compatible representation with:

```powershell
$response = Invoke-WebRequest `
    -Method Get `
    -Uri "http://localhost:8081/actuator/prometheus" `
    -Headers @{
        Authorization = "Bearer $managerAccessToken"
    }

$response.Content
```

The response contains text-based metric definitions and measurements:

```text
# HELP jvm_memory_used_bytes The amount of used memory
# TYPE jvm_memory_used_bytes gauge
jvm_memory_used_bytes{area="heap",id="G1 Old Gen"} 1.23456789E8
```

The Prometheus endpoint currently supports local inspection only. No Prometheus server is configured to scrape or store the metrics.

A future automated monitoring integration should use dedicated monitoring credentials or a protected internal management network rather than a personal manager access token.

## Further Documentation

* [Keycloak and authentication](KEYCLOAK.md)
* [API guide](API.md)
* [Development guide](DEVELOPMENT.md)