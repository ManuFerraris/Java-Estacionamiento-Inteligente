# GEMINI.md — Architecture & Development Rules (Smart Parking v2)

## 1. Project Identity & Locked Tech Stack
- **System:** Web platform for smart parking management (Capstone Project / Proyecto Final).
- **Language & Runtime:** Java 17/21, Jakarta EE 10 (Servlets 6.0, JSP, JSTL) packaged as a `.war` (`backend-estacionamiento`) and deployed on Apache Tomcat 10.1.
- **Persistence:** Hibernate / JPA (`jakarta.persistence`) backed by MySQL (local and Clever Cloud).
- **Build Tool:** Maven (`pom.xml`).
- **Integrated Libraries:** Mercado Pago SDK (`sdk-java`), ZXing (server-side QR), QRious (client-side QR), Jakarta Mail, Lombok, SweetAlert2.
- **STRICT PROHIBITION:** Do NOT introduce Spring Boot, Spring Security, or any new external libraries/dependencies in `pom.xml` without explicit user approval.

---

## 2. Strict Layered Architecture
Every new feature or refactor must strictly respect this separation of concerns:

1. **Web / Controller Layer (`estacionamiento.web` / `estacionamiento.servlet`):**
   - Servlets annotated with `@WebServlet`.
   - Single responsibility: read HTTP parameters and `HttpSession`, delegate to the `Service` layer, and resolve the response via `forward` to a JSP or `sendRedirect` (**PRG: Post-Redirect-Get** pattern on every state mutation).
   - **Forbidden:** Business logic, domain validations, monetary calculations, or direct calls to `Repository` classes inside a Servlet.
   - **IDOR Prevention:** Never trust user IDs sent from the client (`request.getParameter`); always retrieve the authenticated `Usuario` from `session.getAttribute("usuarioLogueado")`.

2. **Service Layer (`estacionamiento.service`):**
   - Contains all business logic, state machines, tariff/grace-period/proration calculations, and transactional coordination.
   - **Monetary Calculations:** Always use `java.math.BigDecimal` (never `double` or `float` for currency).
   - **Email Notifications:** Always dispatch asynchronously via `NotificacionService` (`CompletableFuture.runAsync`); never block an HTTP request thread waiting for SMTP.

3. **Persistence Layer (`estacionamiento.repository`):**
   - Contracts defined by `*Repository` interfaces.
   - **Mandatory Dual Sync:** Every new method added to a repository interface MUST be implemented in both `*RepositoryMySQL` (Hibernate) and `*RepositoryMemoria` (in-memory) to keep implementations synchronized.
   - **Prevent `LazyInitializationException`:** If a query closes the `EntityManager` and the view requires joined data, project into a DTO (`estacionamiento.dto`) before closing the persistence context.

4. **View Layer (`src/main/webapp/WEB-INF/views/`):**
   - **Exclusive Location:** All `.jsp` files must be placed exclusively inside `/WEB-INF/views/` (never directly under `webapp/`).
   - **Context-Safe Paths:** Always prefix static asset URLs and form actions with `${pageContext.request.contextPath}`.

---

## 3. Critical Domain & Business Rules
- **`Reserva` State Machine:** `PENDIENTE` → `EN_CURSO` (check-in registered) → `SALIDA_PARCIAL` (multi-hour/day stays with re-entry allowed) → `FINALIZADA` / `CANCELADA`.
- **Exit Grace Period & Surcharge:** 10-minute grace period after `fechaHastaTentativa`; exceeding this buffer generates an overtime surcharge and holds barrier release until the corresponding `Pago` is approved.
- **URL Naming Conventions by Role:**
  - Back-office / operational endpoints: end with `-oficina` (`TRABAJADOR`, `ADMIN`).
  - Citizen / customer portal endpoints: end with `-user` (`CLIENTE`).
  - JSON / REST endpoints: under `/api/*`.
- **Payments & Webhooks (Mercado Pago):**
  - `backUrls` are strictly for UX redirection and **never** credit payments. All payment confirmations occur asynchronously via `WebhookMercadoPagoServlet`, verifying the HMAC-SHA256 signature (`MercadoPagoWebhookValidator`) **before** querying the Mercado Pago API, enforcing concurrency locks and idempotency (`externalReference` prefixed with `RES_` or `SUSC_`).
  - In the Unmanned Nighttime Kiosk (`/api/control-barrera`), manual cash override is forbidden: surcharge release only proceeds after verifying in MySQL that the Webhook marked the `Pago` as `APROBADO`.

---

## 4. Security, Configuration & Logging
- **Access Control (`SeguridadFilter.java`):** Every new endpoint or JSP route must be explicitly registered in `SeguridadFilter` whitelists according to allowed roles (`ADMIN`, `TRABAJADOR`, `ENCARGADO`, `CLIENTE`).
- **Environment Variables & Secrets:** Read credentials via `System.getenv(...)` with fallback to `config.properties`. **Never** hardcode tokens/passwords or modify/commit `config.properties`.
- **Auditing & Logging (`AppLogger`):**
  - In synchronous HTTP flows (`Servlet → Service`), the `Service` throws business exceptions (`IllegalArgumentException` or domain exceptions) and the `Servlet` catches and logs them via `AppLogger.error`.
  - In asynchronous threads (`CompletableFuture`) and background schedulers, the `Service` must catch and log exceptions directly via `AppLogger.error` to prevent silent failures.

---

## 5. Mandatory Agent Workflow
1. **Plan Before Editing:** Before implementing any new feature, inspect the relevant existing files and present a detailed technical plan (covering DB/SQL schema impact, domain entities, MySQL + In-Memory repositories, services, servlets, security filter rules, and JSP views). Wait for user approval before modifying files.
2. **Explicit SQL Scripts:** Whenever a change modifies database tables or columns, provide the explicit `ALTER TABLE` / `CREATE TABLE` MySQL script so the user can apply it to both local MySQL and Clever Cloud.
3. **Build Verification:** Before marking any coding task as complete, run `mvn clean test-compile` (and `mvn test` if unit tests exist) to verify zero compilation errors.
4. **Automated Unit Tests (`src/test/java`):** For every new or refactored service method, write comprehensive JUnit 5 + Mockito unit tests covering happy paths, edge cases, and idempotency. Run `mvn test` and ensure 100% pass before completion.