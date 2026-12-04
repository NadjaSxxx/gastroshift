# API Guide

GastroShift provides a secured REST API for managing employees, shifts, assignments, publication states, and employee unavailability.

For local startup instructions, see the [setup guide](SETUP.md). For authentication details, see the [Keycloak guide](KEYCLOAK.md).

## Exploring the API with Swagger UI

After starting the development infrastructure and the application, open:

```text
http://localhost:8081/swagger-ui/index.html
```

The generated OpenAPI document is available at:

```text
http://localhost:8081/v3/api-docs
```

Swagger UI displays the available endpoints, request schemas, response schemas, validation requirements, and important business rules.

### Testing Manager Endpoints

Select **Authorize**, enable the `openid` scope, and sign in with:

```text
Username: manager-demo
Password: value of KEYCLOAK_MANAGER_DEMO_PASSWORD from .env
```

The manager user can access management endpoints such as:

```text
/api/employees
/api/shifts
/api/employees/{employeeId}/unavailability
```

Swagger UI automatically includes the access token in protected requests.

### Testing Employee Self-Service

Before testing employee self-service, link `employee-demo` to an employee record as described in [Linking the employee demo identity](KEYCLOAK.md#linking-the-employee-demo-identity).

Sign out of the manager authorization and sign in with:

```text
Username: employee-demo
Password: value of KEYCLOAK_EMPLOYEE_DEMO_PASSWORD from .env
```

The employee user can access:

```text
/api/me/shifts
/api/me/unavailability
```

The employee user cannot access management endpoints. A request to `/api/employees` is expected to return:

```text
403 Forbidden
```

If Keycloak automatically reuses the previous user's browser session, use a private browser window or a separate browser for the second user.

### Authentication Behavior

Swagger UI uses Authorization Code Flow with PKCE. The public browser client does not use a client secret.

Requests without a valid access token receive:

```text
401 Unauthorized
```

Authenticated requests without the required realm role receive:

```text
403 Forbidden
```

Swagger UI is an interactive developer interface for exploring the REST API. It is not an end-user frontend for restaurant managers or employees.

## API Endpoints

### Employees

| Method  | Endpoint                                                         | Description                                           |
|---------|------------------------------------------------------------------|-------------------------------------------------------|
| `GET`   | `/api/employees`                                                 | List all employees                                    |
| `POST`  | `/api/employees`                                                 | Create an employee                                    |
| `GET`   | `/api/employees/{employeeId}`                                    | Get one employee                                      |
| `PUT`   | `/api/employees/{employeeId}`                                    | Update an existing employee                           |
| `PATCH` | `/api/employees/{employeeId}/status`                             | Activate or deactivate an employee                    |
| `PUT`   | `/api/employees/{employeeId}/identity`                           | Link an employee to an identity subject               |
| `GET`   | `/api/employees/{employeeId}/unavailability?from={from}&to={to}` | List employee unavailability overlapping a time range |

### Shifts

| Method   | Endpoint                                      | Description                              |
|----------|-----------------------------------------------|------------------------------------------|
| `GET`    | `/api/shifts`                                 | List all draft and published shifts      |
| `GET`    | `/api/shifts?from={from}&to={to}`             | List shifts overlapping a time range     |
| `POST`   | `/api/shifts`                                 | Create a shift in draft status           |
| `GET`    | `/api/shifts/{shiftId}`                       | Get one shift                            |
| `PUT`    | `/api/shifts/{shiftId}`                       | Update an existing shift                 |
| `DELETE` | `/api/shifts/{shiftId}`                       | Delete an existing shift                 |
| `PATCH`  | `/api/shifts/{shiftId}/status`                | Change the publication status of a shift |
| `PUT`    | `/api/shifts/{shiftId}/employee/{employeeId}` | Assign an employee to a shift            |
| `DELETE` | `/api/shifts/{shiftId}/employee`              | Remove the employee assignment           |

### Employee Self-Service

| Method   | Endpoint                                    | Description                                  |
|----------|---------------------------------------------|----------------------------------------------|
| `GET`    | `/api/me/shifts`                            | List the employee's own published shifts     |
| `GET`    | `/api/me/unavailability`                    | List personal unavailability periods         |
| `POST`   | `/api/me/unavailability`                    | Create a personal unavailability period      |
| `DELETE` | `/api/me/unavailability/{unavailabilityId}` | Delete a personal unavailability period      |

## Request Examples

All examples require the following HTTP header. It is omitted from the individual examples for readability:

```http
Authorization: Bearer <access-token>
```

### Create an Employee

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

A newly created employee is active by default.

### Change Employee Status

```http
PATCH /api/employees/{employeeId}/status
Content-Type: application/json
```

```json
{
  "active": false
}
```

### Update an Employee

```http
PUT /api/employees/{employeeId}
Content-Type: application/json
```

```json
{
  "firstName": "Mira",
  "lastName": "Muster",
  "email": "mira.muster@example.com"
}
```

Updating employee details preserves the employee ID and active status. Email addresses must remain unique regardless of letter case.

### Get an Employee

```http
GET /api/employees/{employeeId}
```

### Create a Shift

```http
POST /api/shifts
Content-Type: application/json
```

```json
{
  "startTime": "2026-09-10T10:00:00",
  "endTime": "2026-09-10T16:00:00",
  "position": "Service",
  "notes": "Terrace"
}
```

`notes` is optional. The end time must be after the start time. A new shift starts in `DRAFT` status.

### Get a Shift

```http
GET /api/shifts/{shiftId}
```

The shift response includes its publication status and employee assignment when one exists.

### Filter Shifts

```http
GET /api/shifts?from=2026-09-07T00:00:00&to=2026-09-14T00:00:00
```

A shift is included when it overlaps the requested range:

```text
shift.startTime < to
and
shift.endTime > from
```

Shifts that only touch the range boundary are excluded.

### Assign an Employee

```http
PUT /api/shifts/{shiftId}/employee/{employeeId}
```

The assignment is rejected when:

* the employee or shift does not exist
* the employee is inactive
* the employee already has an overlapping shift
* the employee is unavailable during the shift

### Change Shift Publication Status

```http
PATCH /api/shifts/{shiftId}/status
Content-Type: application/json
```

```json
{
  "status": "PUBLISHED"
}
```

Supported values are `DRAFT` and `PUBLISHED`.

A shift can only be published after an employee has been assigned. Attempting to publish an unassigned shift returns `409 Conflict`.

Returning a published shift to draft uses the same endpoint:

```json
{
  "status": "DRAFT"
}
```

### Remove an Assignment

```http
DELETE /api/shifts/{shiftId}/employee
```

A successful request returns `204 No Content`.

Removing an employee assignment automatically returns the shift to `DRAFT` status. Repeating the request for an already unassigned shift also succeeds.

### Link an Employee Identity

```http
PUT /api/employees/{employeeId}/identity
Content-Type: application/json
```

```json
{
  "identitySubject": "keycloak-subject-value"
}
```

The identity subject must be unique. Repeating the same link for the same employee is allowed.

For the imported employee demo identity, see the [Keycloak guide](KEYCLOAK.md#linking-the-employee-demo-identity).

### Get Own Shifts

```http
GET /api/me/shifts
```

The employee is identified through the JWT `sub` claim. No employee ID is accepted from the request.

Only published shifts assigned to the authenticated employee are returned. Draft shifts and shifts assigned to other employees are not visible through this endpoint.

### Update a Shift

```http
PUT /api/shifts/{shiftId}
Content-Type: application/json
```

```json
{
  "startTime": "2026-09-15T12:00:00",
  "endTime": "2026-09-15T18:00:00",
  "position": "Kitchen",
  "notes": "Updated shift"
}
```

### Delete a Shift

```http
DELETE /api/shifts/{shiftId}
```

A successful deletion returns `204 No Content`. Deleting an assigned shift removes only the shift; the employee remains stored.

### Create Own Unavailability

```http
POST /api/me/unavailability
Content-Type: application/json
```

```json
{
  "startTime": "2026-11-10T08:00:00",
  "endTime": "2026-11-10T16:00:00",
  "notes": "Medical appointment"
}
```

The end time must be after the start time. The period must not overlap another unavailability period or an already assigned shift.

### Get Own Unavailability

```http
GET /api/me/unavailability
```

Results are ordered by start time.

### Delete Own Unavailability

```http
DELETE /api/me/unavailability/{unavailabilityId}
```

A successful deletion returns `204 No Content`. Employees cannot delete another employee's unavailability.

### Get Employee Unavailability as Manager

```http
GET /api/employees/{employeeId}/unavailability?from=2026-11-10T00:00:00&to=2026-11-11T00:00:00
```

Both `from` and `to` are required, and `to` must be after `from`.

Only unavailability periods overlapping the requested range are returned. Results are ordered by start time.

This endpoint requires the `MANAGER` role.

## HTTP Status Codes

| Status             | Meaning                                                            |
|--------------------|--------------------------------------------------------------------|
| `200 OK`           | Request completed successfully                                     |
| `201 Created`      | Resource created successfully                                      |
| `204 No Content`   | Request completed successfully without a response body             |
| `400 Bad Request`  | Input, request data, or a time range is invalid                     |
| `401 Unauthorized` | Access token is missing, invalid, expired, or not accepted          |
| `403 Forbidden`    | Authentication succeeded, but the required role is missing         |
| `404 Not Found`    | The requested employee, shift, or unavailability does not exist    |
| `409 Conflict`     | The request conflicts with existing data or a business rule        |

Domain and validation error responses use a consistent structure:

```json
{
  "status": 409,
  "error": "Conflict",
  "message": "Employee already has an overlapping shift",
  "timestamp": "2026-09-10T12:00:00Z"
}
```

## Further Documentation

* [Setup and local development](SETUP.md)
* [Keycloak and authentication](KEYCLOAK.md)
* [Architecture](ARCHITECTURE.md)