# Campus Equipment Lending (Spring Boot — Lab 02)

REST API for managing campus lending desks (`LendingDeskProfile`) and the physical equipment units (`EquipmentItem`) each desk owns.

Built with **Spring Boot 4.1.2**, **Java 21**, **Spring Web MVC**, **Spring Data JPA**, **Hibernate Validator**, and a persistent **H2** relational database (with an optional **PostgreSQL** profile).

## Scope (Lab 02)

- Two persisted modules: `LendingDeskProfile` and `EquipmentItem`
- Strict layered separation: Controller → Service → Repository → JPA Entity (entities never leave the service/persistence layer)
- Separate `CreateRequest`, `ReplaceRequest`, `PatchRequest`, and `Response` DTO records for both resources
- Custom bound-parameter JPQL tag search (`LOWER(t) = LOWER(:tag)` with `DISTINCT`)
- Consistent HTTP status codes (`201`, `200`, `400`, `404`, `409`) via Bean Validation and `ResponseStatusException`
- Out of scope per the Lab 02 brief: authentication, pagination, loan workflows, and a global `@RestControllerAdvice` error handler

## Project Structure

```text
src/main/java/edu/sst/campusequipmentlending/
├── CampusEquipmentLendingApplication.java
├── controller/
│   ├── LendingDeskProfileController.java   # /api/profiles
│   └── EquipmentItemController.java        # /api/listings
├── dto/
│   ├── LendingDeskProfileCreateRequest.java
│   ├── LendingDeskProfileReplaceRequest.java
│   ├── LendingDeskProfilePatchRequest.java
│   ├── LendingDeskProfileResponse.java
│   ├── EquipmentItemCreateRequest.java
│   ├── EquipmentItemReplaceRequest.java
│   ├── EquipmentItemPatchRequest.java
│   └── EquipmentItemResponse.java
├── entity/
│   ├── LendingDeskProfile.java
│   └── EquipmentItem.java
├── repository/
│   ├── LendingDeskProfileRepository.java
│   └── EquipmentItemRepository.java
└── service/
    ├── LendingDeskProfileService.java
    └── EquipmentItemService.java
```

## Setup & Database Configuration

### Prerequisites

- **Java 21+**
- **Apache Maven 3.9+**

### Default Database (Persistent File-Backed H2)

By default, the application persists data to a local file-backed H2 database at `./data/campus-equipment-lending` so records survive restarts with zero external setup:

```properties
spring.datasource.url=jdbc:h2:file:./data/campus-equipment-lending;DB_CLOSE_DELAY=-1
spring.datasource.driver-class-name=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=
spring.jpa.hibernate.ddl-auto=update
spring.jpa.open-in-view=false
```

The `data/` directory is listed in `.gitignore`.

### Optional PostgreSQL Profile

To run against PostgreSQL instead of H2, start the app with the `postgres` profile and set connection details via environment variables:

```bash
DB_URL=jdbc:postgresql://localhost:5432/campus_equipment_lending \
DB_USERNAME=postgres \
DB_PASSWORD=postgres \
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

### Run the Application

```bash
mvn spring-boot:run
```

Or build and run the executable JAR:

```bash
mvn package -DskipTests
java -jar target/campus-equipment-lending-0.0.1-SNAPSHOT.jar
```

The server listens on `http://localhost:8080`.

### Run Tests

```bash
mvn test
```

## API Endpoints

### Lending Desk Profiles (`/api/profiles`)

| Method | Path | Service / Controller Method | Status Codes |
|---|---|---|---|
| `POST` | `/api/profiles` | `create` | `201`, `400`, `409` |
| `GET` | `/api/profiles` | `findAll` | `200` |
| `GET` | `/api/profiles/{id}` | `findById` | `200`, `404` |
| `PUT` | `/api/profiles/{id}` | `replace` | `200`, `400`, `404`, `409` |
| `PATCH` | `/api/profiles/{id}` | `patch` | `200`, `400`, `404`, `409` |
| `GET` | `/api/profiles/search?tag={tag}` | `searchByTag` | `200`, `400` |

### Equipment Items (`/api/listings`)

| Method | Path | Service / Controller Method | Status Codes |
|---|---|---|---|
| `POST` | `/api/listings` | `create` | `201`, `400`, `404` |
| `GET` | `/api/listings` | `findAll` | `200` |
| `GET` | `/api/listings/{id}` | `findById` | `200`, `404` |
| `PUT` | `/api/listings/{id}` | `replace` | `200`, `400`, `404` |
| `PATCH` | `/api/listings/{id}` | `patch` | `200`, `400`, `404` |
| `GET` | `/api/listings/search?tag={tag}` | `searchByTag` | `200`, `400` |
| `GET` | `/api/listings/by-owner/{ownerId}` | `findByOwnerId` | `200`, `404` |

## DTO & Update Design Decisions

- **Immutable Java `record` DTOs:** Requests and responses are modeled with separate records for create, replace, patch, and response. JPA entities (`LendingDeskProfile`, `EquipmentItem`) never appear in controller signatures or responses.
- **Response enrichment without leaking entities:** `EquipmentItemResponse` includes `ownerId` and `ownerName` read from the owning `LendingDeskProfile` inside the service transaction (`open-in-view=false`).
- **Tag & email normalization:** Emails are trimmed and stored lowercase (`findByEmailIgnoreCase` plus a DB `UNIQUE` constraint). Concurrent duplicate email violations are translated from `DataIntegrityViolationException` to `409 Conflict`. Tags are trimmed, lowercased, deduplicated into a `LinkedHashSet`, and returned in sorted order for deterministic responses across writes and restarts.
- **PUT (`replace`) semantics:** Requires the full editable state and validates every field. Preserves the generated `id`. Allows a profile to keep its own existing email (case-insensitive).
- **PATCH (`patch`) semantics & explicit `null` handling:** Every field on `*PatchRequest` is optional. **Both omitted fields and explicit `null` values leave the stored value unchanged.** Non-null string fields must be non-blank (and emails valid), and a non-null `tags` list must be non-empty with non-blank elements; otherwise `400 Bad Request` is returned. Providing `ownerId` on a listing patch validates that the target desk exists (`404 Not Found` if missing) before transferring ownership.
- **Tag search (`searchByTag`):** Uses custom JPQL with bound parameter `:tag`, `SELECT DISTINCT`, and `LOWER(t) = LOWER(:tag)` so searches match complete tags case-insensitively and never return duplicate rows. Partial tags return `[]`.

## Sample Walkthrough (`curl`)

### 1. Create a lending desk profile (`201 Created`)

```bash
curl -i -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Media Lab Lending Desk",
    "email": "media-desk@example.test",
    "description": "Camera and audio equipment",
    "tags": ["media"]
  }'
```

### 2. Create an equipment listing under that desk (`201 Created`)

```bash
curl -i -X POST http://localhost:8080/api/listings \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Camera CAM-014",
    "description": "Mirrorless camera kit with battery and bag",
    "tags": ["camera"],
    "ownerId": 1
  }'
```

### 3. Search by mixed-case tag (`200 OK`)

```bash
curl -s "http://localhost:8080/api/profiles/search?tag=MeDiA"
curl -s "http://localhost:8080/api/listings/search?tag=CAMERA"
```

### 4. Retrieve listings by owner (`200 OK`, or `404` if owner missing)

```bash
curl -s http://localhost:8080/api/listings/by-owner/1
curl -i http://localhost:8080/api/listings/by-owner/99999
```

### 5. Patch one field while preserving others (`200 OK`)

```bash
curl -i -X PATCH http://localhost:8080/api/listings/1 \
  -H "Content-Type: application/json" \
  -d '{
    "name": null,
    "description": "Mirrorless camera kit with spare battery and bag"
  }'
```

### 6. Duplicate email check (`409 Conflict`)

```bash
curl -i -X POST http://localhost:8080/api/profiles \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Duplicate Desk",
    "email": "MEDIA-DESK@example.test",
    "description": "Should fail",
    "tags": ["media"]
  }'
```

## Postman Collection

Import [`postman/Campus-Equipment-Lending-Lab02.postman_collection.json`](postman/Campus-Equipment-Lending-Lab02.postman_collection.json) and run its requests top to bottom against `http://localhost:8080`. It covers create, list, retrieve, replace, patch (with explicit `null`), mixed-case tag search, empty results, owner lookup (existing, empty, unknown), and `400`/`404`/`409` error checks.

## Verification Results

Automated verification runs with `mvn test`:

- **`CampusEquipmentLendingIntegrationTest`** (`MockMvc` + Spring Boot full context on H2):
  - Full sample walkthrough (`Media Lab Lending Desk` + `Camera CAM-014`)
  - Mixed-case complete-tag search (`MeDiA`, `CAMERA`), duplicate tag deduplication, partial tag returning `[]`, and no-match search returning `[]`
  - Response DTO shape verification (no internal JPA entity fields leaked)
  - `PUT` full replacement preserving IDs and allowing a profile to retain its own email
  - `PATCH` partial updates preserving untouched fields, explicit `null` handling, and owner transfer
  - `GET /api/listings/by-owner/{ownerId}` for populated owner (`200`), owner with zero items (`200 []`), and unknown owner (`404`)
  - `409 Conflict` for duplicate email (case-insensitive) across `POST`, `PUT`, and `PATCH`
  - `404 Not Found` for missing profiles, missing listings, and unknown `ownerId`
  - `400 Bad Request` for blank/invalid inputs, empty tags, blank tag elements, blank `PATCH` values, and missing/blank `tag` query parameter
- **`RestartPersistenceTest`**:
  - Boots the Spring Boot application against a file-backed H2 database, creates `Media Lab Lending Desk` and `Camera CAM-014`, shuts the context down, starts a fresh context against the same database file, and confirms both records and their owner relationship persist intact.
- **Executable JAR startup check**:
  - `mvn package -DskipTests` produces `target/campus-equipment-lending-0.0.1-SNAPSHOT.jar`.
  - Launching the JAR starts Apache Tomcat and initializes the file-backed H2 database cleanly.

## Note on Future Labs

Later labs extend this codebase with student/staff roles, JWT authentication, loan request workflows, atomic inclusive date-range conflict checks, pickup/return handovers, and in-app notifications.
