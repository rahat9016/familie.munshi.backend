# Familie Munshi Backend

[![Java](https://img.shields.io/badge/Java-26-orange)](https://www.java.com/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1.0-green)](https://spring.io/projects/spring-boot)

REST API for Familie Munshi, built with Spring Boot and PostgreSQL. The backend provides user authentication, branch management, platform roles, permissions, and branch administrator onboarding through an N-tier architecture.

## Features

- User registration and login.
- JWT access tokens and refresh tokens.
- Authenticated user profile and permission-protected user browsing.
- Platform role creation and browsing.
- Permission listing, lookup, and grouping by module.
- Branch creation, listing, lookup, and partial updates.
- Branch administrator provisioning and password-based activation.
- MinIO storage for branch logos with presigned URLs.
- Optional super administrator bootstrap.
- Request validation, centralized exception handling, and paginated responses.
- OpenAPI documentation with Swagger UI.

## Technology Stack

| Component | Technology |
| --- | --- |
| Language | Java 26 |
| Framework | Spring Boot 4.1.0 |
| Build | Maven Wrapper |
| Database | PostgreSQL, Spring Data JPA / Hibernate |
| Security | Spring Security, JJWT 0.12.6 |
| Object storage | MinIO |
| Production cache | Redis |
| API documentation | springdoc OpenAPI 3.0.2 |
| Boilerplate reduction | Lombok |
| Containers | Docker and Docker Compose |

Versions above reflect the repository configuration. Local caching is disabled; the production profile configures Redis.

## Architecture

Requests pass through Spring Security and controllers to services and JPA repositories. Request/response DTOs, service entities, and persistence DAOs have separate responsibilities.

| Package | Responsibility |
| --- | --- |
| `com.familiemunshi.http.controllers` | REST endpoints |
| `com.familiemunshi.http.dtos.requests` | Request validation and DTO conversion |
| `com.familiemunshi.http.dtos.responses` | API response models |
| `com.familiemunshi.service` | Business logic |
| `com.familiemunshi.service.entities` | Service/domain models |
| `com.familiemunshi.service.enums` | Permission codes and role scopes |
| `com.familiemunshi.service.filters` | Search and filter models |
| `com.familiemunshi.jpa` | Persistence layer |
| `com.familiemunshi.common` | Security, configuration, bootstrap, storage, utilities, and exceptions |


## Prerequisites

- JDK 26, matching `pom.xml`.
- Git.
- Docker with a recent Docker Compose version supporting `dockerfile_inline`.
- Internet access to resolve Maven dependencies and build the MinIO service.

The Maven Wrapper is included; a separate Maven installation is optional.

## Getting Started

### 1. Clone the repository

```bash
git clone https://github.com/rahat9016/familie.munshi.backend.git
cd familie.munshi.backend
chmod +x mvnw
```

### 2. Start PostgreSQL and MinIO

```bash
docker compose up -d postgres minio
```

| Service | Local address |
| --- | --- |
| PostgreSQL | `localhost:5433` by default |
| MinIO API | http://localhost:9000 |
| MinIO console | http://localhost:9001 |

Compose maps PostgreSQL host port **5433** to container port **5432**. The checked-in local Spring configuration uses host port **5432**, so override the datasource URL as shown below.

The Compose MinIO service builds from source on its first run.

### 3. Configure the local application

Set environment variables in the same terminal that will run Spring Boot, or configure equivalent values in your IDE.

```bash
export SPRING_PROFILES_ACTIVE=local
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5433/familie_munshi_db
export SPRING_DATASOURCE_USERNAME=postgres
export SPRING_DATASOURCE_PASSWORD=9016

export JWT_SECRET="$(openssl rand -hex 32)"
export DATA_ENCRYPTION_KEY="$(openssl rand -base64 32)"
export BRANCH_ADMIN_EMAIL_DOMAIN=accounts.example.com
export BRANCH_ADMIN_COMMON_PASSWORD='REPLACE_WITH_A_LONG_RANDOM_SECRET'
```

The database password above matches the existing Compose development default. If you customize the Compose credentials, update the Spring variables to match. Use separate credentials for deployed environments.

Keep `JWT_SECRET` stable across restarts when existing tokens need to remain valid. The application reads its UTF-8 bytes directly as the HMAC key; use at least 32 bytes.

A Compose `.env` file supplies Compose interpolation values. It is not automatically loaded by a Spring Boot process started directly from your terminal.

### 4. Run the API

```bash
./mvnw spring-boot:run
```

- API base URL: http://localhost:8080/api/v1
- Swagger UI: http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

The local profile uses Hibernate `ddl-auto: update` to update the database schema.

## Configuration

| Variable | Purpose |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `local` or `prod`; base configuration selects `local` |
| `JWT_SECRET` | Required JWT signing key |
| `BRANCH_ADMIN_EMAIL_DOMAIN` | Domain used for generated branch administrator email addresses |
| `BRANCH_ADMIN_COMMON_PASSWORD` | Password used by the branch administrator provisioning flow |
| `SPRING_DATASOURCE_URL` | Direct Spring datasource URL override, useful locally |
| `SPRING_DATASOURCE_USERNAME` | Direct Spring datasource username override |
| `SPRING_DATASOURCE_PASSWORD` | Direct Spring datasource password override |
| `DATABASE_URL` | PostgreSQL JDBC URL consumed by the production profile |
| `DATABASE_USERNAME` | Production database username |
| `DATABASE_PASSWORD` | Production database password |
| `REDIS_HOST` | Production Redis host; default `redis` |
| `REDIS_PORT` | Production Redis port; default `6379` |
| `REDIS_PASSWORD` | Production Redis password |
| `MINIO_URL` | Production MinIO endpoint |
| `MINIO_ACCESS_KEY` | Production MinIO access key; falls back to `MINIO_ROOT_USER` |
| `MINIO_SECRET_KEY` | Production MinIO secret key; falls back to `MINIO_ROOT_PASSWORD` |
| `MINIO_BUCKET_NAME` | Production bucket; default `familiemunshi-bucket` |
| `PORT` | Production server port; default `8080` |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed frontend origins |
| `DATA_ENCRYPTION_KEY` | Required. Base64 of 32 random bytes (`openssl rand -base64 32`); AES key for encrypted columns (supplier bank data). Keep it stable and backed up: data encrypted with a lost key cannot be read |
| `GOOGLE_CLIENT_ID` | OAuth web client id for "Sign in with Google" (same value as the frontend's `NEXT_PUBLIC_GOOGLE_CLIENT_ID`); empty disables `POST /auth/google` |
| `RATE_LIMIT_ENABLED` | Per-IP limits on public write endpoints (sign-in, checkout, job applications, chat, coupons); default `true` |
| `RATE_LIMIT_TRUST_FORWARDED_FOR` | Take the client IP from `X-Forwarded-For`; set `true` only behind a proxy you control; default `false` |

The local profile has fixed MinIO settings. To override them locally, use `MINIO_URL`, `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY`, and `MINIO_BUCKET_NAME`, which map directly to the MinIO property names.

### Super administrator bootstrap

Bootstrap is disabled by default. To enable it, supply:

```bash
export SUPER_ADMIN_BOOTSTRAP_ENABLED=true
export SUPER_ADMIN_FIRST_NAME=Platform
export SUPER_ADMIN_LAST_NAME=Administrator
export SUPER_ADMIN_EMAIL=admin@gmail.com
export SUPER_ADMIN_PASSWORD='replace-with-a-strong-unique-password'
```

### IDE environment variables

For an IDE environment-variable field that accepts semicolon-separated entries, use:

```text
BRANCH_ADMIN_COMMON_PASSWORD=REPLACE_WITH_A_LONG_RANDOM_SECRET;BRANCH_ADMIN_EMAIL_DOMAIN=accounts.example.com;JWT_SECRET=REPLACE_WITH_A_RANDOM_SECRET_OF_AT_LEAST_32_BYTES;SUPER_ADMIN_BOOTSTRAP_ENABLED=true;SUPER_ADMIN_EMAIL=admin@gmail.com;SUPER_ADMIN_FIRST_NAME=Platform;SUPER_ADMIN_LAST_NAME=Administrator;SUPER_ADMIN_PASSWORD=REPLACE_WITH_A_STRONG_UNIQUE_PASSWORD
```

Replace the secret placeholders in your private run configuration. Keep real passwords and JWT signing keys out of this README and version control.

## API Overview

All paths below are relative to `/api/v1`. Consult Swagger for current request fields and response schemas.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/auth/signup` | Register a user |
| POST | `/auth/login` | Obtain access and refresh tokens |
| POST | `/auth/refresh-token` | Obtain a new access token |
| POST | `/auth/activate-branch-admin` | Activate a branch administrator |
| GET | `/users/me` | Retrieve the authenticated user's profile |
| GET | `/users` | List users; requires `USER_READ` |
| GET | `/users/{id}` | Retrieve a user; requires `USER_READ` |
| POST | `/system/roles` | Create a platform role |
| GET | `/system/roles` | List roles; requires `ROLE_READ` |
| GET | `/system/roles/{id}` | Retrieve a role |
| GET | `/permissions` | List permissions; requires `PERMISSION_READ` |
| GET | `/permissions/tree` | Group permissions by module; requires `PERMISSION_READ` |
| GET | `/permissions/{id}` | Retrieve a permission; requires `PERMISSION_READ` |
| POST | `/branches` | Create a branch and its administrator |
| GET | `/branches` | List branches; requires `BRANCH_READ` |
| GET | `/branches/{id}` | Retrieve a branch; requires `BRANCH_READ` |
| PATCH | `/branches/{id}` | Update a branch; requires `BRANCH_UPDATE` |
| GET | `/notifications` | My notifications; filters `branchId`, `category`, `unreadOnly` |
| GET | `/notifications/unread-count` | My unread count |
| PATCH | `/notifications/{id}/read` | Mark one as read |
| PATCH | `/notifications/read-all` | Mark all as read |

Branch creation and update use `multipart/form-data`. Paginated list endpoints use one-based page numbers, default `page=1`, default `size=20`, and maximum `size=100`.

### Authentication examples

Register:

```bash
curl -X POST http://localhost:8080/api/v1/auth/signup \
  -H 'Content-Type: application/json' \
  -d '{
    "firstName": "Minhaz",
    "lastName": "Rahman",
    "email": "minhaz@example.com",
    "password": "ExamplePass123!"
  }'
```

Log in:

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"minhaz@example.com","password":"ExamplePass123!"}'
```

Use the returned access token:

```bash
curl http://localhost:8080/api/v1/users/me \
  -H 'Authorization: Bearer YOUR_ACCESS_TOKEN'
```

Refresh the access token:

```bash
curl -X POST http://localhost:8080/api/v1/auth/refresh-token \
  -H 'Content-Type: application/json' \
  -d '{"refreshToken":"YOUR_REFRESH_TOKEN"}'
```

Access tokens expire after **15 minutes**; refresh tokens expire after **7 days**. The refresh endpoint returns a new access token without rotating the refresh token.

### Realtime notifications

| Sent with | Received by |
| --- | --- |
| `notifyBranch` | Staff with an active role in that branch (and the type's required permission, e.g. `ORDER_READ`), plus super admins |
| `notifyUser` | That user, plus super admins |
| `notifyPlatformStaff` | Users whose platform role holds the type's required permission, plus super admins |
| `notifySuperAdmins` | Super admins only |

Order notifications can only be sent with `notifyBranch`. Call it inside the transaction that saves the order; it is pushed after commit and discarded on rollback:

```java
notificationService.notifyBranch(
        NotificationType.ORDER_PLACED, branchId, "New order", "Order #1024", orderId);
```

Clients connect with STOMP over WebSocket at `/ws` and subscribe to `/user/queue/notifications`. Each message has the same shape as an item of `GET /notifications`.

```js
import { Client } from '@stomp/stompjs';

const client = new Client({
  brokerURL: 'ws://localhost:8080/ws',
  beforeConnect: async () => {
    client.connectHeaders = { Authorization: `Bearer ${await getFreshAccessToken()}` };
  },
  onConnect: () => {
    client.subscribe('/user/queue/notifications', m => show(JSON.parse(m.body)));
    // Also reload GET /notifications here: messages sent while offline are not replayed.
  },
});
client.activate();
```

The server closes a socket within about 30 seconds of its access token expiring or being logged out; the client then reconnects with a fresh token. Delivery is in-memory, so running several backend instances requires a shared broker.

### Website chat

Visitors chat with staff without logging in, or with their account. Chats are not tied to a branch: super admins receive all of them, and so does every user whose platform role holds `CHAT_READ`. Answering or closing a chat also requires `CHAT_REPLY`. Give these permissions to a role with `POST /system/roles/{id}/permissions`.

| Side | Method | Path |
| --- | --- | --- |
| Visitor | POST | `/chat/conversations` |
| Visitor (logged in) | GET | `/chat/conversations/mine` |
| Visitor | GET | `/chat/conversations/{id}` |
| Visitor | GET, POST | `/chat/conversations/{id}/messages` |
| Staff | GET | `/chat/staff/conversations` |
| Staff | GET | `/chat/staff/conversations/{id}` |
| Staff | GET, POST | `/chat/staff/conversations/{id}/messages` |
| Staff | PATCH | `/chat/staff/conversations/{id}/close` |

Only `message` is required to start a chat; guests may add `name`, `email` and `phone`. Starting a chat as a guest returns a `chatToken` once. Guests send it as the `X-Chat-Token` header, both over REST and in the STOMP `CONNECT` frame; everyone else uses `Authorization`. Both sides subscribe to `/user/queue/chat` on `/ws`. Messages are sent over REST.

The visitor's IP address and browser are stored when the chat starts and are only returned by the staff endpoints. Limits: 10 new chats per IP per hour, 20 visitor messages per chat per minute (HTTP 429).

## Build and Test

| Command | Purpose |
| --- | --- |
| `./mvnw spring-boot:run` | Run the application |
| `./mvnw test` | Run the test suite |
| `./mvnw clean verify` | Build and run Maven verification |
| `./mvnw clean package` | Build the executable JAR |
| `java -jar target/backend-0.0.1-SNAPSHOT.jar` | Run the packaged application |

On Windows, use `mvnw.cmd` instead of `./mvnw`. Application-context tests require the referenced infrastructure and configuration.

## Deployment Notes

- The production profile uses Hibernate `ddl-auto: validate`. Provision the schema before startup; production startup does not create it.
- Production caching requires Redis. The current Compose file defines PostgreSQL, MinIO, and the app, but no Redis service.
- The Compose app defaults to the local profile, whose datasource and MinIO settings point to localhost. Container deployment needs explicit Spring property overrides or a correctly configured production profile.
- The Compose app environment block does not forward `JWT_SECRET` or the branch administrator settings. Add those mappings through a Compose override or deployment configuration before running the app container.
- File uploads are limited to 10 MB; the configured extension allowlist is `jpg,jpeg,png,webp,pdf`.
- The current branch creation controller has no permission annotation, and branch routes have permissive filter rules. Review access control before exposing branch creation.
- Branch administrator activation is described as development-only, but its controller has no active profile restriction.
- This README documents the inspected source; startup, build, and deployment commands have not been executed as part of writing it.

## Repository

[rahat9016/familie.munshi.backend](https://github.com/rahat9016/familie.munshi.backend)

Documentation baseline: commit `35c2e52dedf34a76a5bd8490c7419c5fb791a062`.


## Database deployment

Schema changes ship only as new Flyway migrations in `src/main/resources/db/migration`
(never edit an applied one). Migrations V38–V45 (database audit, 2026-12-29) add
integrity constraints; each one first checks existing data and stops with a message
naming the offending rows instead of changing them silently.

### Local secrets

Copy `.env.example` to `.env` (gitignored) and fill in the values. The `local` profile
loads it (`spring.config.import: optional:file:.env[.properties]`) and so does
`docker compose`. Environment variables still win over `.env`.

### Least-privilege roles

`ops/db/least_privilege_roles.sql` creates `fm_migrator` (owns the schema, runs
Flyway) and `fm_app` (DML only, no DDL/TRUNCATE, cannot rewrite
`flyway_schema_history`). Run it once per database as a superuser, passing passwords
as psql variables (see the header of the script). Then set:

| Variable | Value |
|---|---|
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | `fm_app` credentials |
| `FLYWAY_USER` / `FLYWAY_PASSWORD` | `fm_migrator` credentials (prod profile) |
| `FLYWAY_ENABLED` | `false` on app instances when a separate step runs migrations |

Without `FLYWAY_USER`, Flyway uses the application credentials as before.

### Rolling out to staging / production

1. `pg_dump -Fc` backup and confirm it restores (`pg_restore --list`).
2. Run the preflight queries quoted in each migration's `RAISE EXCEPTION` text on a
   copy of production data; fix or decide on any rows they return.
3. Deploy to staging first; check `flyway_schema_history` reaches the new version and
   the app starts (`ddl-auto: validate`).
4. Production: deploy in a low-traffic window. Every migration sets
   `lock_timeout = 5s`, so a blocked DDL fails fast instead of queueing traffic;
   re-run the deploy when it does.
5. Large tables later on: create indexes with `CREATE INDEX CONCURRENTLY` in a
   migration of its own with `executeInTransaction=false`, and add constraints as
   `NOT VALID` followed by `VALIDATE CONSTRAINT`.

Each audit migration ends with a commented manual rollback; prefer restoring the
backup if a data backfill (V38 box codes, V42 dates, V44 currency codes) went wrong.

## E-mail (Microsoft 365)

The app sends mail through Microsoft Graph (`POST /users/{from}/sendMail`) with
an app-only token. SMTP AUTH is not used: Microsoft is retiring it for
Exchange Online. With `MAIL_PROVIDER=none` (the default, and in tests) mails
are only logged, with masked recipients and no body.

Code: `EmailService.sendAsync(EmailMessage)` never blocks or throws. Inside a
transaction it waits for the commit, then delivers on a virtual thread with up
to 3 attempts on throttling (429), 5xx and network errors.

### 1. Mailbox

In the Microsoft 365 admin center, add the domain `familiemunshi.de` and
create the sending mailbox, e.g. `noreply@familiemunshi.de` (a shared mailbox
needs no licence).

### 2. DNS at Namecheap (Domain List → Manage → Advanced DNS)

Use the exact values the Microsoft 365 domain wizard shows. Typically:

| Type | Host | Value |
|---|---|---|
| TXT | `@` | `MS=ms…` (domain verification) |
| MX | `@` | `familiemunshi-de.mail.protection.outlook.com`, priority 0 |
| TXT | `@` | `v=spf1 include:spf.protection.outlook.com -all` |
| CNAME | `autodiscover` | `autodiscover.outlook.com` |
| CNAME | `selector1._domainkey` | value from Defender → Email authentication → DKIM |
| CNAME | `selector2._domainkey` | value from the same page |
| TXT | `_dmarc` | `v=DMARC1; p=none; rua=mailto:dmarc@familiemunshi.de` |

Only one SPF record per host: if another service also sends for the domain,
merge its `include:` into the same record. Set Namecheap "Mail Settings" to
Custom MX, then enable DKIM in Defender once the CNAMEs resolve. Move DMARC to
`p=quarantine` after the reports look clean.

### 3. Entra ID app

1. Entra admin center → App registrations → New registration (single tenant).
2. Certificates & secrets → New client secret. Store it only in the server
   environment; note its expiry date and rotate it before then.
3. API permissions → Microsoft Graph → **Application** → `Mail.Send` →
   Grant admin consent.
4. Restrict the app to the sender mailbox. Without this, `Mail.Send` lets the
   app send as any mailbox in the tenant. In Exchange Online PowerShell, use
   RBAC for Applications with a management scope limited to that mailbox
   (`New-ManagementScope`, `New-ManagementRoleAssignment -Role "Application
   Mail.Send"`), then remove the tenant-wide Entra `Mail.Send` grant.

### 4. Environment

```
MAIL_PROVIDER=microsoft
MAIL_FROM=noreply@familiemunshi.de
MS_GRAPH_TENANT_ID=<directory (tenant) id>
MS_GRAPH_CLIENT_ID=<application (client) id>
MS_GRAPH_CLIENT_SECRET=<client secret value>
```

The app refuses to start with `MAIL_PROVIDER=microsoft` if any of these is
missing.
