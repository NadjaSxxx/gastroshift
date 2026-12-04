# Keycloak and Authentication

GastroShift uses Keycloak as its OpenID Connect identity provider. Spring Security validates issued JWT access tokens and authorizes requests through the `MANAGER` and `EMPLOYEE` realm roles.

For instructions on starting the local infrastructure, see the [setup guide](SETUP.md).

## Local Keycloak Configuration

Keycloak automatically imports the local development configuration from:

```text
keycloak/gastroshift-realm.json
```

The import runs when Keycloak starts with a fresh data volume. If the `gastroshift` realm already exists, Keycloak skips the import and preserves the existing realm.

The OpenID Connect configuration is published at:

```text
http://localhost:8080/realms/gastroshift/.well-known/openid-configuration
```

The Keycloak administration console is available at:

```text
http://localhost:8080
```

Sign in to the administration console with the bootstrap administrator credentials configured in `.env`.

## Imported Development Configuration

The realm import creates:

* the `gastroshift` realm
* the `MANAGER` realm role
* the `EMPLOYEE` realm role
* the public `gastroshift-swagger` client
* the `manager-demo` user
* the `employee-demo` user

The Swagger client uses Authorization Code Flow with PKCE and does not require a client secret.

The demo identities are configured as follows:

| Username        | Realm role | Password source                    | Keycloak subject                        |
|-----------------|------------|------------------------------------|-----------------------------------------|
| `manager-demo`  | `MANAGER`  | `KEYCLOAK_MANAGER_DEMO_PASSWORD`   | `10000000-0000-0000-0000-000000000001` |
| `employee-demo` | `EMPLOYEE` | `KEYCLOAK_EMPLOYEE_DEMO_PASSWORD`  | `10000000-0000-0000-0000-000000000002` |

The actual passwords are read from the local `.env` file during the initial realm import. Passwords and client secrets are not stored in the committed realm file.

## Authorization Model

GastroShift separates management operations from employee self-service:

| Endpoint group | Required role | Purpose |
|----------------|---------------|---------|
| `/api/me/**`   | `EMPLOYEE`    | Access resources belonging to the authenticated employee |
| Other `/api/**` endpoints | `MANAGER` | Manage employees, shifts, assignments, and availability information |

Requests without a valid access token receive `401 Unauthorized`.

Requests with a valid token but without the required role receive `403 Forbidden`.

## Linking the Employee Demo Identity

The imported `employee-demo` user is initially not linked to an employee in the GastroShift database.

First, sign in to Swagger UI as `manager-demo` and create an employee through:

```http
POST /api/employees
```

Copy the returned employee ID. Then call:

```http
PUT /api/employees/{employeeId}/identity
Content-Type: application/json
```

Use the database employee ID as the `employeeId` path parameter and submit:

```json
{
  "identitySubject": "10000000-0000-0000-0000-000000000002"
}
```

After the identity is linked, sign in as `employee-demo` to use the endpoints below:

```text
/api/me/**
```

The database employee ID and the Keycloak subject are different identifiers:

* the employee ID identifies the business record in PostgreSQL
* the Keycloak subject identifies the authenticated user

## Existing Keycloak Data Volumes

The startup import does not overwrite an existing `gastroshift` realm. This protects manually created users, clients, and other local configuration.

Changing `keycloak/gastroshift-realm.json` therefore does not modify a realm that has already been imported. Testing a fresh import requires a new Keycloak data volume.

Do not use the following command merely to repeat the import:

```bash
docker compose down -v
```

It deletes both the local Keycloak configuration and the local PostgreSQL data.

## Optional Technical Test Clients

The imported Swagger client is sufficient for interactive browser testing. The following technical clients are optional and are only required for testing the API through the Client Credentials flow.

Create a confidential OpenID Connect client with:

* Client ID: `gastroshift-api-test-client`
* Client authentication: enabled
* Authorization: disabled
* Standard flow: disabled
* Direct access grants: disabled
* Service accounts roles: enabled

Assign the `MANAGER` realm role to its service account.

The client secret is available on the client's **Credentials** tab. Treat it as a password and do not commit it to Git.

To test employee endpoints through a service account, create a second technical client named:

```text
gastroshift-employee-test-client
```

Use the same technical-client settings and assign only the `EMPLOYEE` realm role to its service account.

Technical clients represent applications or automated processes. The imported demo users represent people signing in interactively through Swagger UI.

## Calling the Authenticated API from PowerShell

This command-line example is optional. It requires the manually configured `gastroshift-api-test-client` described above.

The automatically imported `gastroshift-swagger` client should be used for interactive browser testing.

Request a manager access token. Replace the placeholder with the client secret from Keycloak:

```powershell
$tokenResponse = Invoke-RestMethod `
    -Method Post `
    -Uri "http://localhost:8080/realms/gastroshift/protocol/openid-connect/token" `
    -ContentType "application/x-www-form-urlencoded" `
    -Body @{
        grant_type    = "client_credentials"
        client_id     = "gastroshift-api-test-client"
        client_secret = "HIER_CLIENT_SECRET_EINSETZEN"
    }

$accessToken = $tokenResponse.access_token
```

Send the access token in the HTTP `Authorization` header:

```powershell
Invoke-RestMethod `
    -Method Get `
    -Uri "http://localhost:8081/api/employees" `
    -Headers @{
        Authorization = "Bearer $accessToken"
    }
```

## Further Documentation

* [Setup and local development](SETUP.md)
* [API guide](API.md)
* [Architecture](ARCHITECTURE.md)