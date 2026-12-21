# New Era Logistics

A single-server **shipment management and customer tracking** web application built with **Spring Boot**, **PostgreSQL**, **Flyway**, **Spring Security (session-based with CSRF protection)**, **Swagger/OpenAPI**, and a responsive static frontend (**HTML5, CSS3, Bootstrap 5, Lucide Icons, and Vanilla JavaScript Fetch API**) served directly by Spring Boot.

---

## 1. Project Introduction

New Era Logistics enables logistics administrators to book, manage, update, and cancel shipments while giving customers instant, login-free access to real-time shipment tracking using a unique tracking ID.

Both the backend REST API and the frontend pages are packaged and served from a single Spring Boot server on the same origin.

## 2. Problem Statement

Manual shipment coordination across spreadsheets, phone calls, and messaging apps leads to:

- No single source of truth for shipment status and location.
- Accidental or invalid status updates (such as jumping straight from `BOOKED` to `DELIVERED` or modifying already-delivered shipments).
- Repeated customer inquiries because there is no self-service tracking portal.
- Poor auditability when tracking updates or cancellations overwrite previous records.

## 3. Project Objectives

- Provide a centralized, authenticated admin workspace for managing shipments and tracking history.
- Enforce strict, predictable shipment lifecycle transitions (including preserving prior progress when delayed).
- Maintain an immutable, chronological tracking history for every shipment.
- Provide a public, privacy-safe tracking endpoint that exposes shipment progress without leaking internal IDs or customer phone numbers.
- Keep database schema evolution versioned and verified via Flyway migrations and Hibernate validation.

## 4. Key Features

### Administrator (Authenticated — `ROLE_ADMIN`)
- **One-time initial admin provisioning** from environment variables on first startup (BCrypt-hashed; no public registration endpoint).
- **Session-based login & logout** using an HTTP-only `NEL_SESSION` cookie, session ID rotation, and CSRF protection.
- **Operational dashboard** displaying live aggregated counts across all 10 shipment statuses plus the 8 most recent bookings.
- **Create shipments** with automatic, collision-checked unique tracking IDs (`NEL-YYYYMMDD-XXXXXX`) and initial `BOOKED` tracking history entry in a single transaction.
- **Paginated shipment listing** with tracking ID search, customer name search, status filtering, and whitelisted column sorting.
- **Edit shipment metadata** (customer name, phone, source, destination, material, weight) without altering the tracking ID, current location, status, or history.
- **Atomic tracking updates** that validate status transitions, preserve previous non-delayed status when marked `DELAYED`, and append immutable history rows inside `@Transactional` boundaries.
- **Cancel non-terminal shipments** (blocks cancelling `DELIVERED`, `CANCELLED`, or `RETURNED` shipments) and record the cancellation reason in history.
- **Chronological tracking history** view for each shipment.

### Customer (Public — No Account Required)
- No signup, login, or password required.
- Track any shipment by its tracking ID on the home page or dedicated tracking page.
- View tracking ID, customer name, source, destination, material, weight, current location, current status, booking date, last updated timestamp, visual 5-step progress indicator, and full tracking timeline.
- Internal database `id` and customer `phoneNumber` are **never** returned by the public API.

## 5. Frontend Architecture

> **Note:** This repository does **not** contain a separate React/Node.js frontend project. The frontend is implemented with **static HTML5, CSS3, Bootstrap 5.3.3, Lucide Icons, and Vanilla JavaScript (`fetch`)** served directly by Spring Boot from `src/main/resources/static/`.

- **Public pages:** `index.html` (`home.js`), `tracking.html` (`tracking.js`)
- **Admin pages:** `login.html` (`auth.js`), `dashboard.html` (`dashboard.js`), `shipments.html` (`shipments.js`), `create-shipment.html` (`create-shipment.js`), `edit-shipment.html` (`edit-shipment.js`), `shipment-details.html` (`shipment-details.js`), `update-tracking.html` (`update-tracking.js`)
- **Shared client module (`js/api.js`):** Centralizes `fetch()` calls with `credentials: 'same-origin'`, CSRF token retrieval/injection (`X-XSRF-TOKEN`) and one-time retry on `403`, automatic `401` redirect to `/login.html?next=...`, toast notifications, loading spinners, inline Bean Validation error mapping, and `escapeHtml()` output encoding.
- **Auth guard (`js/auth.js`):** Verifies the active session via `GET /api/auth/me`, enforces safe relative `?next=` redirects, and binds logout actions.

## 6. Backend Architecture

Classic layered (N-tier) Spring Boot architecture under `com.NewEraLogistics.NewEraLogistics`:

- **`config/`**: Security filter chain (`SecurityConfig`), SPA CSRF token handling (`SpaCsrfTokenRequestHandler`, `CsrfCookieFilter`), startup admin provisioning (`AdminDataInitializer`), and Swagger/OpenAPI setup (`OpenApiConfig`).
- **`controller/`**: Thin REST boundary validating inputs (`@Valid`) and returning DTOs (`AuthController`, `PublicTrackingController`, `AdminDashboardController`, `AdminShipmentController`).
- **`service/`**: Core business rules, `@Transactional` orchestration (`ShipmentService`), `SecureRandom` tracking ID generation (`TrackingIdGenerator`), and Spring Security user loading (`CustomUserDetailsService`).
- **`enums/`**: `ShipmentStatus` encapsulates display labels, terminal checks, cancellation checks, and allowed transition logic (including `DELAYED` recovery).
- **`dto/`**: 14 immutable Java `record` types isolating API contracts from JPA entities (no ModelMapper/MapStruct).
- **`entity/`**: 3 Hibernate entities (`AdminUser`, `Shipment`, `ShipmentTrackingHistory`).
- **`repository/`**: Spring Data JPA interfaces (`AdminUserRepository`, `ShipmentRepository` with `JpaSpecificationExecutor` and grouped status projection, `ShipmentTrackingHistoryRepository`).
- **`exception/`**: Custom exception hierarchy (`ApiException`, `ResourceNotFoundException`, `InvalidStatusTransitionException`, `DuplicateResourceException`) and centralized `@RestControllerAdvice` (`GlobalExceptionHandler`).

## 7. Technology Stack

- **Language & Runtime:** Java 25
- **Backend Framework:** Spring Boot 4.1.2 (Spring Web MVC, Spring Data JPA / Hibernate, Spring Security 7, Jakarta Bean Validation, Jackson 3)
- **Utilities:** Lombok (annotation processing, excluded from final JAR)
- **Database & Migrations:** PostgreSQL, Flyway (`flyway-database-postgresql`)
- **API Documentation:** Springdoc OpenAPI / Swagger UI `3.3.0`
- **Frontend:** Static HTML5, CSS3, Vanilla JavaScript (Fetch API), Bootstrap `5.3.3` (CDN), Lucide Icons `0.468.0` (CDN)
- **Testing:** JUnit 5, Mockito, AssertJ, Spring MockMvc, H2 in-memory DB (`MODE=PostgreSQL`)
- **Build Tool:** Maven (via included Maven Wrapper `mvnw` / `mvnw.cmd`)

## 8. Database Overview

Schema migrations are managed by Flyway (`src/main/resources/db/migration/V1__init_schema.sql`), and Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate` and `spring.jpa.open-in-view=false`.

| Table | Purpose | Key Constraints & Indexes |
| --- | --- | --- |
| `admin_users` | Stores administrator accounts (`username`, BCrypt `password_hash`, timestamps) | `UNIQUE (username)` |
| `shipments` | Stores active/historical shipments (`tracking_id`, customer, route, material, weight, current location, status, timestamps) | `UNIQUE (tracking_id)`, `CHECK (weight > 0)`, `CHECK (status IN (...))`; indexes on `customer_name`, `status`, `created_at DESC` |
| `shipment_tracking_history` | Append-only immutable movement timeline referencing `shipments(id)` | `FK (shipment_id) ON DELETE CASCADE`, `CHECK (status IN (...))`; composite index on `(shipment_id, updated_at ASC, id ASC)` |

### Shipment Status Workflow

- `BOOKED` → `PICKED_UP`, `DELAYED`, `CANCELLED` (or stay `BOOKED`)
- `PICKED_UP` → `IN_TRANSIT`, `ARRIVED_AT_HUB`, `DELAYED`, `CANCELLED` (or stay `PICKED_UP`)
- `IN_TRANSIT` ↔ `ARRIVED_AT_HUB` → `OUT_FOR_DELIVERY`, `DELAYED`, `CANCELLED` (or stay current)
- `OUT_FOR_DELIVERY` → `DELIVERED`, `FAILED_DELIVERY`, `DELAYED`, `CANCELLED` (or stay current)
- `FAILED_DELIVERY` → `OUT_FOR_DELIVERY`, `ARRIVED_AT_HUB`, `RETURNED`, `DELAYED`, `CANCELLED` (or stay current)
- `DELAYED` → preserves the last non-delayed status from history and allows resuming from it or advancing to its valid next states (or cancelling)
- `DELIVERED`, `CANCELLED`, `RETURNED` → **terminal** (no further tracking updates or cancellations)

## 9. Project Folder Structure

```text
NewEraLogistics/
├── pom.xml
├── mvnw / mvnw.cmd
├── .env.example
├── .gitignore
├── README.md
└── src/
    ├── main/
    │   ├── java/com/NewEraLogistics/NewEraLogistics/
    │   │   ├── NewEraLogisticsApplication.java
    │   │   ├── config/
    │   │   │   ├── AdminDataInitializer.java
    │   │   │   ├── CsrfCookieFilter.java
    │   │   │   ├── OpenApiConfig.java
    │   │   │   ├── SecurityConfig.java
    │   │   │   └── SpaCsrfTokenRequestHandler.java
    │   │   ├── controller/
    │   │   │   ├── AdminDashboardController.java
    │   │   │   ├── AdminShipmentController.java
    │   │   │   ├── AuthController.java
    │   │   │   └── PublicTrackingController.java
    │   │   ├── dto/ (14 Java record DTOs)
    │   │   ├── entity/
    │   │   │   ├── AdminUser.java
    │   │   │   ├── Shipment.java
    │   │   │   └── ShipmentTrackingHistory.java
    │   │   ├── enums/
    │   │   │   └── ShipmentStatus.java
    │   │   ├── exception/
    │   │   │   ├── ApiException.java
    │   │   │   ├── DuplicateResourceException.java
    │   │   │   ├── GlobalExceptionHandler.java
    │   │   │   ├── InvalidStatusTransitionException.java
    │   │   │   └── ResourceNotFoundException.java
    │   │   ├── repository/
    │   │   │   ├── AdminUserRepository.java
    │   │   │   ├── ShipmentRepository.java
    │   │   │   └── ShipmentTrackingHistoryRepository.java
    │   │   └── service/
    │   │       ├── CustomUserDetailsService.java
    │   │       ├── ShipmentService.java
    │   │       └── TrackingIdGenerator.java
    │   └── resources/
    │       ├── application.properties
    │       ├── db/migration/
    │       │   └── V1__init_schema.sql
    │       └── static/
    │           ├── *.html (9 pages)
    │           ├── css/ (style.css, admin.css, responsive.css)
    │           ├── js/ (10 modules)
    │           └── images/ (logo.svg, hero-logistics.svg)
    └── test/
        ├── java/com/NewEraLogistics/NewEraLogistics/
        │   ├── NewEraLogisticsApplicationTests.java
        │   ├── controller/ApiSecurityIntegrationTest.java
        │   ├── enums/ShipmentStatusTest.java
        │   └── service/
        │       ├── ShipmentServiceTest.java
        │       └── TrackingIdGeneratorTest.java
        └── resources/application-test.properties
```

## 10. API Documentation / Endpoint Overview

Interactive documentation is available locally via Swagger UI (`http://localhost:8080/swagger-ui.html`) and OpenAPI JSON (`http://localhost:8080/v3/api-docs`).

All mutating requests (`POST`, `PUT`, `PATCH`) require the `XSRF-TOKEN` cookie and matching `X-XSRF-TOKEN` header.

### Authentication (`/api/auth`)
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/auth/csrf` | Public | Issues `XSRF-TOKEN` cookie and returns token metadata |
| `POST` | `/api/auth/login` | Public (+ CSRF) | Authenticates admin credentials and creates `NEL_SESSION` cookie |
| `POST` | `/api/auth/logout` | Public (+ CSRF) | Invalidates current session and expires cookie |
| `GET` | `/api/auth/me` | Authenticated | Returns current authenticated admin (`401` if unauthenticated) |

### Public Tracking (`/api/public/shipments`)
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/public/shipments/track/{trackingId}` | Public | Returns customer-safe shipment details and tracking timeline (omits `id` and `phoneNumber`) |

### Admin Dashboard (`/api/admin/dashboard`)
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/admin/dashboard` | `ROLE_ADMIN` | Aggregated shipment counts per status and 8 most recent shipments |

### Admin Shipments (`/api/admin/shipments`)
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/admin/shipments` | `ROLE_ADMIN` (+ CSRF) | Create shipment, generate tracking ID, log initial `BOOKED` history (`201 Created`) |
| `GET` | `/api/admin/shipments` | `ROLE_ADMIN` | Paginated list (`search`, `status`, `page`, `size`, `sortBy`, `sortDir`) |
| `GET` | `/api/admin/shipments/{id}` | `ROLE_ADMIN` | Full shipment detail, `lastNonDelayedStatus`, `allowedNextStatuses`, and history |
| `PUT` | `/api/admin/shipments/{id}` | `ROLE_ADMIN` (+ CSRF) | Update editable shipment metadata (preserves tracking ID, status, location, and history) |
| `PATCH` | `/api/admin/shipments/{id}/tracking` | `ROLE_ADMIN` (+ CSRF) | Validate transition, update location/status, append history atomically |
| `GET` | `/api/admin/shipments/{id}/history` | `ROLE_ADMIN` | Chronological tracking history list |
| `PATCH` | `/api/admin/shipments/{id}/cancel` | `ROLE_ADMIN` (+ CSRF) | Cancel non-terminal shipment and append cancellation record to history |

## 11. Authentication & Authorization Details

- **Authentication mechanism:** Stateful HTTP session via cookie `NEL_SESSION` (`HttpOnly=true`, `SameSite=Lax`, timeout `60m`, `Secure` controlled by `COOKIE_SECURE`). **No JWT or OAuth2 is implemented.**
- **Password hashing:** `BCryptPasswordEncoder`.
- **Session fixation protection:** `HttpServletRequest.changeSessionId()` is invoked on login.
- **CSRF protection:** `CookieCsrfTokenRepository.withHttpOnlyFalse()` with `SpaCsrfTokenRequestHandler` and `CsrfCookieFilter`.
- **Authorization rules:**
  - Public: static assets, Swagger UI/OpenAPI, `/api/auth/csrf`, `/api/auth/login`, `/api/auth/logout`, `/api/public/**`
  - Authenticated: `/api/auth/me`
  - `ROLE_ADMIN`: `/api/admin/**`
- **HTTP security headers:** `X-Frame-Options: SAMEORIGIN`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`.
- **Initial admin seeding:** `AdminDataInitializer` creates one administrator account from `ADMIN_USERNAME` and `ADMIN_PASSWORD` only when `admin_users` is empty. Existing accounts are never overwritten.

## 12. Local Installation Instructions

### Prerequisites
- **JDK 25 or newer**
- **PostgreSQL 14+**
- **Maven 3.9+** (optional — Maven Wrapper `mvnw` / `mvnw.cmd` is included)

Clone the repository and move into the project root:

```powershell
git clone <repository-url>
cd NewEraLogistics
```

## 13. Backend Setup and Execution

Set the required environment variables (see Section 16), then run with the Maven Wrapper:

**Windows (PowerShell):**
```powershell
.\mvnw.cmd spring-boot:run
```

**macOS / Linux:**
```bash
./mvnw spring-boot:run
```

Or build and run the executable JAR:
```powershell
.\mvnw.cmd clean package
java -jar target\NewEraLogistics-1.0.0.jar
```

## 14. Frontend Setup and Execution

No separate `npm install` or frontend dev server is required. Spring Boot serves all static HTML, CSS, JavaScript, and SVG files from `src/main/resources/static/` automatically when the backend starts.

| Page | URL |
| --- | --- |
| Public Home Page | http://localhost:8080/ |
| Public Tracking Page | http://localhost:8080/tracking.html |
| Admin Login | http://localhost:8080/login.html |
| Admin Dashboard | http://localhost:8080/dashboard.html |
| Shipments Management | http://localhost:8080/shipments.html |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI Spec JSON | http://localhost:8080/v3/api-docs |

## 15. PostgreSQL Configuration

Create an empty PostgreSQL database before starting the application:

```sql
CREATE DATABASE new_era_logistics;
```

Flyway runs `V1__init_schema.sql` automatically on startup to create `admin_users`, `shipments`, and `shipment_tracking_history`.

## 16. Environment Variables Configuration

Do not commit real secrets. Configure these variables in your shell or runtime environment (refer to `.env.example` for placeholder templates):

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `DB_URL` | No | `jdbc:postgresql://localhost:5432/new_era_logistics` | PostgreSQL JDBC URL |
| `DB_USERNAME` | No | `postgres` | PostgreSQL username |
| `DB_PASSWORD` | **Yes** | *(empty)* | PostgreSQL password |
| `ADMIN_USERNAME` | First run | *(empty)* | Initial admin username (used only when `admin_users` is empty) |
| `ADMIN_PASSWORD` | First run | *(empty)* | Initial admin password (BCrypt-hashed on first startup) |
| `COOKIE_SECURE` | No | `false` | Set `true` when serving over HTTPS |
| `SERVER_PORT` | No | `8080` | HTTP server port |
| `JPA_SHOW_SQL` | No | `false` | Optional SQL debug logging |

### PowerShell Example
```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/new_era_logistics"
$env:DB_USERNAME="postgres"
$env:DB_PASSWORD="your_postgres_password"
$env:ADMIN_USERNAME="your_admin_username"
$env:ADMIN_PASSWORD="your_strong_admin_password"
$env:COOKIE_SECURE="false"
```

## 17. Testing Instructions

Automated tests run against an isolated in-memory **H2** database configured in PostgreSQL compatibility mode with Flyway enabled (`src/test/resources/application-test.properties`), so no local PostgreSQL instance is needed to execute tests.

```powershell
.\mvnw.cmd test
```

Included test suites:
- `NewEraLogisticsApplicationTests` — Spring context bootstrap test
- `ShipmentStatusTest` — status transition rules, `DELAYED` recovery, and terminal state checks
- `TrackingIdGeneratorTest` — format and uniqueness checks across 500 generated IDs
- `ShipmentServiceTest` — Mockito unit tests for booking, editing, tracking updates, cancellation, public lookup, and dashboard aggregation
- `ApiSecurityIntegrationTest` — full MockMvc end-to-end security, CSRF, session, shipment lifecycle, search/filter, and logout test

## 18. Future Improvements

Potential enhancements based on the current codebase:

- Explicitly update `Shipment.updatedAt` when logging a tracking note with the same status and location (to prevent Hibernate dirty checking from skipping `@PreUpdate`).
- Prevent editing terminal (`DELIVERED`, `CANCELLED`, `RETURNED`) shipments.
- Add retry handling on unique constraint collisions during concurrent tracking ID generation.
- Add optimistic locking (`@Version`) on `Shipment` to prevent concurrent lost updates.
- Replace the 100-item dropdown on `update-tracking.html` with server-side search/autocomplete.
- Match `Secure` and `SameSite` attributes when clearing `NEL_SESSION` on logout using `ResponseCookie`.
- Add rate limiting / brute-force protection on `/api/auth/login` and `/api/public/shipments/track/{trackingId}`.
- Add Spring Boot Actuator health checks, CSP/HSTS headers, and restrict Swagger UI in production profiles.
- Add functional/trigram PostgreSQL indexes for case-insensitive tracking ID lookups and substring searches at large scale.
- Externalize sessions (e.g., Spring Session + Redis/JDBC) if scaling horizontally across multiple instances.
