# ADR-002: Local OIDC identity and Cognito portability

Status: Accepted by owner (AUTH-01)

## Context

The API needs a local sign-in provider before resource-server authentication and user ownership can be implemented. The browser will later use the same OIDC protocol with Cognito in AWS. Application user IDs must remain stable and separate from provider-specific subjects. AUTH-01 covers the provider and browser session contract; JWT validation, database mapping, and ownership are separate tasks.

## Decision

Use Keycloak 26.8.3 in a local Docker Compose `auth` profile. A checked-in realm import defines `finance-local` and one public `finance-web` client. The client permits authorization code flow with mandatory PKCE S256, one exact local callback URI, one exact post-logout URI, and the local Vite origin. Implicit and password grants are disabled. The access token includes the `finance-api` audience for later resource-server validation. No client secret or test user is committed. A unique local administrator password is supplied through the ignored `.env` file.

The local realm allows self-registration. Email verification and password recovery remain disabled until an email delivery path exists; a real public deployment must enable and test both. Keycloak handles interactive login, refresh tokens, and RP-initiated logout. The web client must use the provider's discovery metadata, keep authorization code and token exchange tied to PKCE, and clear its local session on logout. The API will validate signature, expiry, issuer, and audience in AUTH-02; it will never issue its own tokens.

The database user key is an application UUID. AUTH-03 will map it to a unique `(issuer, subject)` pair from validated tokens. Email is profile data, not an identity key, because it can change. Cognito will have a different issuer and subjects; local accounts are not automatically migrated to cloud accounts. A deliberate account-link or migration process would be required to preserve application data across providers.

Keycloak is bound to `127.0.0.1:8081` and uses its development database inside the container. `docker compose --profile auth down` removes the container and its registered users. This is intentional for a repeatable, disposable local realm; the PostgreSQL finance data remains in its named volume. The configuration is for local development only and must not be used as a production identity deployment.

## Consequences

- AUTH-02 can configure an OIDC resource server against `http://localhost:8081/realms/finance-local` and require `finance-api` in the access token audience.
- FE-01 can use client ID `finance-web`, callback `http://localhost:5173/auth/callback`, and logout return `http://localhost:5173/`.
- Tests that need users must register or provision synthetic identities in each new Keycloak container. They must not depend on a committed password or stable Keycloak subject.
- The issuer URL is local to the host. A containerized API will need an explicit issuer/network configuration that preserves issuer validation; this is deferred until that runtime is introduced.

## Alternatives considered

- A custom login or token issuer in the API would duplicate identity-provider security work and break the resource-server design.
- A local Cognito dependency would require AWS credentials and cloud resources during local development.
- A persistent Keycloak database would preserve users but complicate deterministic realm changes at this stage. Revisit when local end-to-end tests need persistent accounts.
