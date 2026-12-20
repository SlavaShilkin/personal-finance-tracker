# Personal Finance Tracker

A full-stack personal finance management application and hands-on AWS learning project. Its purpose is to demonstrate production-minded Senior Java engineering: financial domain modeling, transactional consistency, security, messaging, testing, cloud infrastructure and delivery.

**Status:** planning / Project Foundation. The features and deployment described below are targets, not claims about implemented functionality.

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

Implementation starts with the backend. JDK 25, Git and Docker with Compose are required for the current local setup; a supported Node.js LTS version will be needed when frontend work begins. The Maven Wrapper pins Maven 3.9.16, so a separate Maven installation is optional. Spring Boot 4.2.0 is selected because its documented Java range includes Java 25. PostgreSQL 17.12 uses the official `postgres:17.12-trixie` image; the 17 series is supported, and the 17.12 tag is published. Versions of later dependencies will be checked when those dependencies are introduced.

Create an untracked `.env` file in the repository root with these variables. Set `POSTGRES_PASSWORD` to a unique local password before starting the database:

```dotenv
POSTGRES_USER=finance
POSTGRES_DB=finance
POSTGRES_PASSWORD=
```

Then start the local database from the repository root:

```sh
docker compose up -d postgres
docker compose ps
```

The database is available at `localhost:5432` with the database and user from `.env`. `docker compose ps` should show `postgres` as healthy. The published port listens on all host interfaces, so use this setup only on a trusted local network. `.env` is ignored by Git; do not commit its contents. The named volume preserves data across `docker compose down` and restarts. The API does not connect to PostgreSQL yet; Flyway and application database configuration are PF-06.

Stop the database with `docker compose down`. To **delete all local database data** and recreate it, run `docker compose down --volumes` followed by `docker compose up -d postgres`. Changing credentials in `.env` does not update an initialized database; a volume reset is required to reinitialize it.

Build the current backend modules from a clean checkout:

```sh
cd backend
./mvnw verify
```

Run the API after building:

```sh
java -jar finance-api/target/finance-api-0.1.0-SNAPSHOT.jar
```

In another terminal, check `curl http://localhost:8080/actuator/health`. The response should report `"status":"UP"`. Stop the application with Ctrl+C. The API currently exposes only the Actuator health endpoint; database configuration and finance endpoints come in later tasks.

### IntelliJ IDEA

Open the repository folder in IntelliJ IDEA. In the Maven tool window, use **Link Maven Projects** and select `backend/pom.xml`, then **Reload All Maven Projects**. The parent project should list `finance-core` and `finance-api`. Set the Project SDK to JDK 25 in **File > Project Structure > Project**, and use JDK 25 for Maven importing and running in **Settings > Build, Execution, Deployment > Build Tools > Maven**. Select the Maven Wrapper as the Maven home path if IDEA has not selected it automatically. If Maven is not shown in the tool windows, confirm the bundled Maven plugin is enabled. IDEA project files under `.idea/` are local and ignored by Git.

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
