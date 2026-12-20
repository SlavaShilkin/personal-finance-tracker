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

Java 25, Spring Boot, Maven, Spring Security, JPA/Hibernate, PostgreSQL, Flyway; React, TypeScript, Vite, Material UI, TanStack Query; Docker Compose, LocalStack (where supported), AWS SDK for Java v2, Terraform and GitHub Actions.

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

Implementation starts with the backend. Exact build and launch commands will be documented and tested in Stage 1. Prerequisites will be JDK 25, Git, Docker with Compose and, when frontend work begins, a supported Node.js LTS version.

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
