# Personal Finance Tracker

A full-stack personal finance management application and hands-on AWS learning project. Its purpose is to demonstrate production-minded Senior Java engineering: financial domain modeling, transactional consistency, security, messaging, testing, cloud infrastructure and delivery.

**Status:** Stage 3 authentication and security. AUTH-01 adds a local OIDC provider; API token validation and protected endpoints are later tasks. The features and deployment described below are targets, not claims about implemented functionality.

## Planned features

- Personal accounts in EUR, USD and UAH; manual income, expenses and transfers.
- Transaction history, categories, reversals and accurate account balances.
- Monthly budgets, financial dashboard, spending analytics and historical exchange rates.
- Bank statement CSV import with preview, mapping, duplicate detection and asynchronous processing.
- PDF/CSV reports, scheduled reports and notifications.
- Responsive React web application with isolated user data.

## Planned technology

Java 25, Spring Boot 4.2.0, Maven 3.9.16, Spring Security, JPA/Hibernate, PostgreSQL, Flyway; React, TypeScript, Vite, Material UI, TanStack Query; Docker Compose, LocalStack (where supported), AWS SDK for Java v2, Terraform and GitHub Actions.

Target AWS environment: ECS Fargate, ECR, RDS PostgreSQL, S3, SQS/DLQ, Cognito, EventBridge Scheduler, SNS, CloudWatch, IAM, Secrets Manager, ALB and CloudFront. Lambda is reserved for an optional learning exercise, not required for the Java-first core.

## Documentation

| Document | Purpose |
| --- | --- |
| [Project specification](docs/PROJECT_SPECIFICATION.md) | Product scope, rules and acceptance requirements |
| [Roadmap](docs/ROADMAP.md) | Twelve incremental delivery stages |
| [Architecture](docs/ARCHITECTURE.md) | Target design, data model, runtime and trade-offs |
| [Tasks](docs/TASKS.md) | Backlog and current task status |
| [Agent instructions](AGENTS.md) | Codex implementation and review rules |

## Local development

Implementation starts with the backend. Use these prerequisites from a clean checkout:

| Tool | Required version or source |
| --- | --- |
| JDK | 25 |
| Git | Required to clone the repository |
| Docker Engine and Compose | Docker with the `docker compose` or `docker-compose` CLI; verified with Engine 25.0.3 and Compose 2.24.5 |
| Maven | 3.9.16 via `backend/mvnw`; a separate installation is optional |

Run the commands below from the repository root unless a step says to enter `backend/`. Confirm `java -version`, `docker compose version` and `./backend/mvnw -version` before building. The parent POM pins Spring Boot 4.2.0 and Java 25; `compose.yaml` pins PostgreSQL to `postgres:17.12-trixie`. Versions of later dependencies will be checked when those dependencies are introduced. A supported Node.js LTS version will be needed when frontend work begins.

For a first checkout, run `git clone https://github.com/SlavaShilkin/personal-finance-tracker.git` and `cd personal-finance-tracker` before creating `.env`.

Create an untracked `.env` file in the repository root with these variables. Set `POSTGRES_PASSWORD` to a unique local password before starting the database:

```dotenv
POSTGRES_USER=finance
POSTGRES_DB=finance
POSTGRES_PASSWORD=replace-with-a-unique-local-password
```

Then start the local database from the repository root:

```sh
docker compose up -d postgres
docker compose ps
```

The database is available at `localhost:5432` with the database and user from `.env`. `up -d` can return before PostgreSQL is ready; wait until `docker compose ps` shows `postgres` as healthy before building or starting the API. The published port listens on all host interfaces, so use this setup only on a trusted local network. `.env` is ignored by Git; do not commit its contents. The named volume preserves data across `docker compose down` and restarts.

Stop the database with `docker compose down`. To **delete all local database data** and recreate it, run `docker compose down --volumes` followed by `docker compose up -d postgres`. Changing credentials in `.env` does not update an initialized database; a volume reset is required to reinitialize it.

Build and test the current backend modules from the repository root. Maven tests use the PostgreSQL service started by Compose and read the connection settings from the root `.env`. The migration test creates and removes a temporary schema; it does not reset the development volume:

```sh
docker-compose up -d
cd backend
mvn clean install
cd ..
docker-compose down
```

The Maven Wrapper can be used in place of `mvn`: run `./mvnw clean install` from `backend/`. If `docker-compose` is unavailable, use `docker compose` for the same start and stop steps. The build should report seven core unit tests, 14 API tests (including eight resource-server security tests), and `BUILD SUCCESS`. If Maven starts before PostgreSQL is healthy, wait for the healthy status and rerun the build. The security tests serve a synthetic JWK set locally; Keycloak is not required for the Maven build.

Pull requests to `main` run the same backend build in GitHub Actions. CI creates a temporary `.env` with synthetic credentials, starts PostgreSQL with Compose, runs `./mvnw clean install`, then stops Compose. It also checks the PR diff for whitespace errors. The workflow does not use AWS credentials or deploy anything.

An [active branch ruleset](https://github.com/SlavaShilkin/personal-finance-tracker/rules/30073459) targets the default branch, requires a pull request and the `backend` status check, and allows zero required approvals for this solo project.

To run the API after the build, start the database again from the repository root. Export the variables from the root `.env` in the same terminal first (`.env` values must be valid shell assignments):

```sh
docker-compose up -d
cd backend
. ../.env
export POSTGRES_USER POSTGRES_DB POSTGRES_PASSWORD
java -jar finance-api/target/finance-api-0.1.0-SNAPSHOT.jar
```

Starting Compose alone does not run Flyway; the API applies migrations when it starts. At startup, Flyway creates `public.flyway_schema_history` in the `finance` database and records versions 1 through 3. You can check it from the repository root with `docker compose exec postgres psql -U finance -d finance -c 'SELECT version, description, success FROM public.flyway_schema_history;'` (use your `.env` user and database if different). V2 creates the core user, account, category, transaction, ledger entry and transfer detail tables. V3 adds exact `NUMERIC` scale and range checks for money and exchange rates. Stop and restart the API to confirm Flyway reports that the schema is up to date. In another terminal, check `curl http://localhost:8080/actuator/health`. The response should report `"status":"UP"`. Stop the application with Ctrl+C, return to the repository root, and run `docker-compose down`. The API currently exposes only the Actuator health endpoint; private paths require a valid bearer access token.

Spring Boot 4.2.0 manages Flyway 12.11.0 and PostgreSQL JDBC 42.7.14. The PostgreSQL Flyway module is required for PostgreSQL support; the JDBC starter supplies the application data source. These versions were verified against PostgreSQL 17.12.

### Local identity provider (AUTH-01)

Keycloak 26.8.3 runs in the optional `auth` Compose profile on `http://localhost:8081`. The version follows the [official Keycloak Docker quickstart](https://www.keycloak.org/getting-started/getting-started-docker). Add a unique, local-only administrator password to the ignored root `.env` file:

```dotenv
KEYCLOAK_ADMIN_PASSWORD=replace-with-a-unique-local-password
```

An optional `KEYCLOAK_ADMIN_USER` overrides the default `admin`. Do not commit the password or reuse a real account password. Start the provider from the repository root with `docker compose --profile auth up -d keycloak`. The first start imports [the local realm](local/keycloak/finance-local-realm.json); allow time for startup, then open `http://localhost:8081/realms/finance-local/.well-known/openid-configuration`. The `issuer` should be `http://localhost:8081/realms/finance-local`. Sign in as `admin` at the [admin console for the master realm](http://localhost:8081/admin/master/console/) with the password from `.env`; `admin` is not a user in `finance-local`. After signing in, choose `finance-local` in the realm selector to inspect the `finance-web` client.

The realm allows self-registration. Open the [account console](http://localhost:8081/realms/finance-local/account/), select **Sign in**, then **Register**. Create a synthetic local user, sign in, and sign out from the account console. Email verification and password recovery are disabled because no email sender is configured. The future web client uses authorization code with PKCE S256, client ID `finance-web`, callback `http://localhost:5173/auth/callback`, and logout return `http://localhost:5173/`. Password and implicit grants are disabled.

The API validates bearer access-token signature, expiry, issuer (`http://localhost:8081/realms/finance-local`), and the `finance-api` audience. `/actuator/health` is public; every other path requires authentication. The API uses `OIDC_ISSUER_URI`, `OIDC_JWK_SET_URI`, and `OIDC_AUDIENCE` to override the local defaults when running against another provider or network address. Supplying the JWK URL separately avoids a Keycloak connection at API startup; the public keys are fetched when a token is verified. Start Keycloak when exercising private API requests. Spring Boot 4.2.0 manages Spring Security 7.2.0, confirmed with `./mvnw -pl finance-api dependency:tree -Dincludes=org.springframework.security`. AUTH-02 verifies the filter chain with a test-only endpoint.

AUTH-03 adds `GET /api/v1/users/me` and `PATCH /api/v1/users/me`. The first authenticated request creates an application profile tied to the token's issuer and subject. The profile starts with EUR and UTC; choose the actual timezone with `PATCH`. The token may omit email, in which case the profile's `email` is null. For a manual check, start PostgreSQL and the API as described above, obtain a local Keycloak access token with the `finance-api` audience, then run `curl -H "Authorization: Bearer $ACCESS_TOKEN" http://localhost:8080/api/v1/users/me`. To update settings, send `curl -X PATCH -H "Authorization: Bearer $ACCESS_TOKEN" -H 'Content-Type: application/json' -d '{"baseCurrency":"USD","timezone":"Europe/Tallinn"}' http://localhost:8080/api/v1/users/me`. Repeat GET to verify the same `id` and saved settings. The [profile OpenAPI contract](docs/openapi-auth-03.yaml) describes responses and validation.

The realm is disposable: `docker compose --profile auth down` removes the Keycloak container and its registered users, while preserving the PostgreSQL data volume. On the next start the realm import runs again. Keycloak runs in development mode for local use only. [ADR-002](docs/adr/ADR-002-local-oidc-identity.md) records the identity and portability decisions.

### IntelliJ IDEA

Open the repository folder in IntelliJ IDEA. In the Maven tool window, use **Link Maven Projects** and select `backend/pom.xml`, then **Reload All Maven Projects**. The parent project should list `finance-core` and `finance-api`. Set the Project SDK to JDK 25 in **File > Project Structure > Project**, and use JDK 25 for Maven importing and running in **Settings > Build, Execution, Deployment > Build Tools > Maven**. Select the Maven Wrapper as the Maven home path if IDEA has not selected it automatically. If Maven is not shown in the tool windows, confirm the bundled Maven plugin is enabled. IDEA project files under `.idea/` are local and ignored by Git.

Start PostgreSQL with `docker compose up -d postgres`. Open `backend/finance-api/src/main/java/io/github/slavashilkin/finance/api/FinanceApiApplication.java` and run its `main` method. In **Run > Edit Configurations**, set the application's environment variables `POSTGRES_USER`, `POSTGRES_DB` and `POSTGRES_PASSWORD` to the values in the root `.env`. IDEA versions with an **Environment variables** file selector can point it at that `.env` instead. Keep the run configuration local because it contains the database password. On startup, the console should report Flyway migration V3 or that the schema is up to date; check `http://localhost:8080/actuator/health`.

The initial goal is a clean checkout that can build the backend, start PostgreSQL and apply Flyway migrations. AWS credentials are not required for the local foundation. Do not run deployment commands until the cloud environment and cost controls are approved.

## Development workflow

1. Choose one task from the backlog and agree on its acceptance criteria.
2. Implement it in a small feature branch, with tests.
3. Run relevant checks and create a pull request.
4. Review functionality, security, architecture and test evidence.
5. Update the backlog only after acceptance.

Documentation, code, UI labels and commit messages are in English. Project mentoring and discussions may be in Ukrainian.

Use synthetic financial data in examples, tests and demos. Never commit actual bank statements, passwords, AWS credentials or access tokens.

Repository: https://github.com/SlavaShilkin/personal-finance-tracker
