# ADR 0014: Close v1 and Establish a Spring-Based v2 Parity Baseline

## Status
Accepted

## Context
ADR 0001 kept Library Express framework-free and proposed moving Spring adoption to a separate future project. With v1's authentication and RBAC scope complete, the project needs a clear closure point and a safe way to change its architecture without changing user-visible behavior at the same time.

## Decision

- Version **1.0.0** closes the framework-free v1 API and its documented operational contract.
- V2 may evolve Library Express using Spring. The first v2 milestone must preserve the v1 API, OpenAPI contract, and end-to-end behavior before new product scope is added.
- Keep tenant isolation, multi-tenancy, and external-organization administrators out of v1. E11, E12, E13, E17, and E18 are moved to v2.
- Treat ADR 0001 as superseded only for the direction after v1. Its explanation of why the delivered v1 intentionally avoids frameworks remains part of the project's history.

## Alternatives considered

| Alternative | Reason not selected |
|---|---|
| Keep the project permanently framework-free | Preserves the learning constraint but prevents the project from demonstrating a framework-backed evolution of the same API. |
| Add Spring during v1 closure | Mixes an architecture migration with authentication, authorization, and release changes, making parity harder to verify. |
| Start v2 with new product features | Changes architecture and behavior simultaneously, weakening the v1 API as a reliable baseline. |
| Add tenant accounts before isolation exists | Risks exposing one organization's records to another; tenant data isolation must precede external accounts. |

## Consequences

- V1 remains a useful standalone framework-free implementation and is frozen at its `1.0.0` contract.
- V2 starts with API/OpenAPI/E2E parity, then may add scope after that baseline passes.
- The current v1 `SA`, `ADMIN`, `SUPERVISOR`, and `OPERATOR` roles are for one library; do not invite administrators for external organizations.
- The version bump and release tag are a release-flow action separate from merging feature work into `develop`.
