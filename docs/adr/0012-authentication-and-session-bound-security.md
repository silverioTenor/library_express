# ADR 0012: Authentication, Session-Bound Tokens, and Account Lockout

## Status
Accepted

## Context
Library Express's business API initially had no authentication. The v1 security design must protect every business route, support invited staff accounts without sharing passwords, and make access revocable before token expiry while preserving the project's framework-free architecture.

## Decision

- Sign access, refresh, and activation tokens with **ES256**. Publish public signing keys through JWKS and pin verification to ES256. Keep a current private JWK and an optional previous public JWK in `JWT_SECRET` so key rotation can overlap.
- Use **Argon2id** for passwords. Bound hashing concurrency so expensive password verification cannot exhaust application threads or memory.
- Keep account credentials and account state in the `Identity` aggregate, separate from the staff profile and role in `User`. `User` owns its `Identity`; a pending identity has no password hash.
- Bind all token types to a persisted session identifier (`sid`). The database is authoritative for session expiry and revocation. Access, refresh, and activation tokens have distinct `typ` and audience values and cannot be substituted for one another.
- Keep activation tokens single-use, with their expiry equal to the activation session deadline. Persist only the session row, never the token. Password activation/recovery revokes existing AUTH sessions.
- Apply authorization through explicit `Permission` guards after authentication. Resolve the user's role from the database, not from the JWT role claim.
- Count failed password attempts only for active identities. The fourth consecutive failure locks the account for 30 minutes; the next failure after the lock expires blocks it. A superior may unlock a blocked subordinate without changing its password.
- Keep session state in PostgreSQL and use atomic conditional updates for token consumption, revocation, and lockout transitions.

## Alternatives considered

| Alternative | Reason not selected |
|---|---|
| HS256 | Every verifier would need signing material; ES256 allows the API to publish verification keys without exposing a signing secret. |
| BCrypt | It is CPU-hard but not memory-hard; Argon2id provides a better memory-hard password-hashing choice. |
| External identity provider | Adds an operational dependency and does not satisfy the v1 invitation, session, and learning requirements. |
| Spring Security | Would introduce a framework into a deliberately framework-free v1; Spring remains a v2 direction, not a v1 dependency. |
| Redis-backed revocation | Requires another production service; PostgreSQL already owns durable sessions and supports indexed lookup by `sid`. |
| Exponential backoff | More complex to explain and test; fixed thresholds and a fixed cooldown are explicit and deterministic for this bounded v1. |
| Username login | Email is already the unique identity key and avoids introducing another credential identifier. |

## Consequences

- Logout and activation can revoke sessions immediately without waiting for token expiry.
- Login, refresh, and guards depend on indexed database session lookup; database errors must remain visible as service failures rather than silently accepting a token.
- The role hierarchy is intentionally internal-user administration only. `SA` has no book, customer, or loan permissions.
- Lockout thresholds and duration are domain constants in v1, not runtime configuration.
- External organization accounts must wait for tenant isolation.
