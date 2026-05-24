# Auth Server — Embedded Keycloak + Spring Boot Resource Server

A single Spring Boot 3.2 application that runs an embedded Keycloak 24 authentication server and simultaneously acts as an OAuth2 Resource Server. No separate Keycloak container or deployment is required — the entire auth stack starts with one `java -jar`.

---

## What This Demonstrates

| Concern | How it is handled |
|---|---|
| Identity Provider | Keycloak 24 embedded as a JAX-RS servlet (RESTEasy) inside the Spring Boot process |
| Resource Server | Spring Security OAuth2 Resource Server — validates Bearer JWTs from the embedded Keycloak |
| Realm bootstrap | `my-realm.json` is auto-imported at startup; master admin is created automatically |
| Session storage | Custom in-memory SPI providers (no Infinispan, no external cache) |
| Persistence | H2 in-memory (Keycloak metadata + app data) — zero external dependencies for local dev |

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2.4 |
| Identity / Auth | Keycloak 24.0.4 (embedded) |
| Resource Server | Spring Security + OAuth2 Resource Server |
| REST (Keycloak) | RESTEasy 6.2.8 + Jackson provider |
| Database | H2 in-memory (MySQL-compat mode) |
| JPA | Spring Data JPA + Hibernate |
| Monitoring | Spring Boot Actuator + Micrometer |
| Testing | JUnit 5, Mockito, Spring Security Test, Spring Batch Test |
| Build | Maven + spring-boot-maven-plugin |

---

## Architecture

Both the Keycloak server and the protected API live in the same JVM process:

```
┌──────────────────────────────────────────────────────────────┐
│  Spring Boot Process  (port 8082 local / 8080 default)      │
│                                                              │
│  ┌─────────────────────────────────┐                        │
│  │  Embedded Keycloak 24           │  /auth/**              │
│  │  ├─ Realm: my-realm             │                        │
│  │  ├─ Client: my-app-client       │  Issues JWT tokens     │
│  │  ├─ Admin: admin/admin          │                        │
│  │  └─ InMemory session providers  │                        │
│  └─────────────────────────────────┘                        │
│                   │ JWKS                                     │
│                   ▼                                          │
│  ┌─────────────────────────────────┐                        │
│  │  Spring Security (Resource      │  /api/**               │
│  │  Server)                        │                        │
│  │  ├─ JWT decoder → JWKS URI      │  Validates Bearer JWT  │
│  │  ├─ Realm roles → ROLE_*        │                        │
│  │  └─ Client roles → ROLE_*       │                        │
│  └─────────────────────────────────┘                        │
│                                                              │
│  H2 in-memory DB  (Keycloak metadata + app entities)        │
└──────────────────────────────────────────────────────────────┘
```

**Startup sequence:**
1. Spring Boot starts, registers Keycloak JAX-RS servlet at `/auth`
2. `EmbeddedKeycloakApplication` imports `my-realm.json`, creates master admin user
3. JNDI mock wires the app's DataSource and thread pool into Keycloak
4. Spring Security resource server wires up `NimbusJwtDecoder` against the embedded JWKS endpoint
5. App is ready — no manual Keycloak setup required

---

## Project Structure

```
KEYCLOAK/appone/
├── src/
│   ├── main/
│   │   ├── java/com/securefirst/appone/
│   │   │   ├── keycloak/
│   │   │   │   ├── cluster/       # Cluster-mode stubs
│   │   │   │   ├── config/
│   │   │   │   │   └── KeycloakConfig.java          # Embeds Keycloak as JAX-RS servlet
│   │   │   │   ├── provider/      # Custom in-memory SPI providers
│   │   │   │   │   ├── InMemoryAuthenticationSession*.java
│   │   │   │   │   ├── InMemoryUserSession*.java
│   │   │   │   │   ├── InMemorySingleUseObject*.java
│   │   │   │   │   └── PassthroughStickySession*.java
│   │   │   │   ├── server/
│   │   │   │   │   ├── EmbeddedKeycloakApplication.java   # Realm import + admin bootstrap
│   │   │   │   │   ├── EmbeddedKeycloakRequestFilter.java
│   │   │   │   │   ├── KeycloakClientConnectionFilter.java
│   │   │   │   │   ├── KeycloakServerProperties.java      # keycloak.server.* config
│   │   │   │   │   └── RegularJsonConfigProviderFactory.java
│   │   │   │   └── spi/
│   │   │   │       ├── ResteasyKeycloakProvider.java
│   │   │   │       └── SpringBootPlatformProvider.java
│   │   │   ├── security/
│   │   │   │   └── KeycloakSecurityConfig.java    # JWT filter chain, CORS, role extraction
│   │   │   ├── web/
│   │   │   │   └── TestController.java            # Public / Secured / Admin endpoints
│   │   │   └── ApponeApplication.java
│   │   └── resources/
│   │       ├── application.yml          # Default config
│   │       ├── application-local.yml    # Local profile (port 8082)
│   │       └── my-realm.json            # Keycloak realm export — imported at startup
│   └── test/
│       └── java/com/securefirst/appone/
└── pom.xml
```

---

## API Endpoints

| Method | Path | Auth Required | Role | Description |
|---|---|---|---|---|
| GET | `/api/public/hello` | No | — | Public endpoint — no token needed |
| GET | `/api/secured/hello` | Yes | Any authenticated | Returns greeting + username |
| GET | `/api/admin/hello` | Yes | `admin` | Admin-only endpoint |
| ANY | `/auth/**` | — | — | Embedded Keycloak (token issue, JWKS, etc.) |
| GET | `/actuator/health` | No | — | Health check |
| GET | `/actuator/**` | No | — | Metrics, info, env, beans, mappings |
| GET | `/h2-console/**` | No | — | H2 database console (dev only) |

---

## Security Configuration

- **Session management**: Stateless — no server-side HTTP sessions
- **CSRF**: Disabled (Bearer token flow)
- **JWT decoder**: `NimbusJwtDecoder` fetches realm public key from `{auth-server-url}/realms/my-realm/protocol/openid-connect/certs`
- **Authority extraction**: Both realm-level (`realm_access.roles`) and client-level (`resource_access.<client>.roles`) roles are mapped to `ROLE_*` Spring authorities
- **CORS**: Credentials allowed from `localhost:4200` (Angular) and `localhost:8082`
- **401 entry point**: Unauthenticated requests receive `HTTP 401` (no redirect to login page)

---

## Running Locally

### Prerequisites

- Java 17+
- Maven 3.8+

No external database or Keycloak installation required.

### Build

```bash
cd KEYCLOAK/appone
mvn clean package -DskipTests
```

### Start (local profile)

```bash
java -Dspring.profiles.active=local -jar target/appone-0.0.1-SNAPSHOT.jar
```

The app starts on **port 8082**. Keycloak is available at `http://localhost:8082/auth`.

### Verify startup

```bash
# Health check
curl http://localhost:8082/actuator/health

# Keycloak OIDC discovery
curl http://localhost:8082/auth/realms/my-realm/.well-known/openid-configuration
```

---

## Getting a Token

Use the Keycloak token endpoint for the imported realm and client:

```bash
curl -X POST http://localhost:8082/auth/realms/my-realm/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=my-app-client" \
  -d "username=<user>" \
  -d "password=<password>"
```

The response contains `access_token` — use it as a Bearer token in subsequent API calls.

---

## Testing the API

```bash
# Public — no token
curl http://localhost:8082/api/public/hello

# Secured — requires valid token
curl -H "Authorization: Bearer <access_token>" http://localhost:8082/api/secured/hello

# Admin — requires 'admin' role in the token
curl -H "Authorization: Bearer <access_token>" http://localhost:8082/api/admin/hello
```

---

## Realm Configuration

The `my-realm.json` file is a full Keycloak realm export. It is automatically imported on first startup.

Key settings defined in the realm:

- **Realm name**: `my-realm`
- **Client**: `my-app-client` (public, bearer-only)
- **Roles**: at minimum an `admin` role for the admin endpoint
- **Users and credentials**: pre-configured test users

To modify the realm, make changes through the Keycloak Admin Console at `http://localhost:8082/auth/admin` (credentials: `admin` / `admin`), then export and replace `my-realm.json`.

---

## Configuration Properties

### `keycloak.server.*` (KeycloakServerProperties)

| Property | Default | Description |
|---|---|---|
| `keycloak.server.context-path` | `/auth` | URL prefix for all Keycloak endpoints |
| `keycloak.server.realm-import-file` | `my-realm.json` | Classpath realm JSON to import at startup |
| `keycloak.server.admin-user.username` | `admin` | Master realm admin username |
| `keycloak.server.admin-user.password` | `admin` | Master realm admin password |

### Profile: `local` (application-local.yml)

| Setting | Value |
|---|---|
| Server port | `8082` |
| Bind address | `127.0.0.1` |
| Auth server URL | `http://localhost:8082/auth` |
| JWKS URI | `http://localhost:8082/auth/realms/my-realm/protocol/openid-connect/certs` |
| Database | H2 in-memory (`jdbc:h2:mem:keycloak-local`) |
| Actuator endpoints | health, info, env, beans, mappings, metrics |

---

## Custom SPI Extensions

The `keycloak/provider` package implements lightweight in-memory replacements for Keycloak's default Infinispan-backed providers, making the embedded setup self-contained without a distributed cache:

| Provider | Purpose |
|---|---|
| `InMemoryAuthenticationSessionProvider` | Authentication session lifecycle (login flows) |
| `InMemoryUserSessionProvider` | User session storage post-login |
| `InMemorySingleUseObjectProvider` | One-time codes, PKCE verifiers, etc. |
| `PassthroughStickySessionEncoderProvider` | No-op sticky session encoding (single node) |

---

## Testing

```bash
mvn test
```

Tests use Spring Security Test utilities and H2 for isolated, reproducible runs without external services.
