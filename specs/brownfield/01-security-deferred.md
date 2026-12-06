# Brownfield 01 — security version (do not implement)

Status: deferred. This playbook is not authorized by Gate 2 and is not part
of v1. Management asked for a first version they can review and hand to the
next implementation pass. Authentication and authorization wait.

## Leave untouched in v1

- Spring Security and any security starter
- OAuth2, OIDC, mTLS, API keys
- RBAC and SAR visibility separation
- WAF, rate limits, secret managers
- HTTP `401` and `403`

## What a later version would add

When a human opens a new playbook after this one and signs it:

- Authenticate the panel and the service calls.
- Separate list-admin, investigator, and read-only management roles.
- Stop world-writable `POST /v1/lists/sanctions` and `promoteModel`.
- Replace lab `${DB_PASSWORD:…}` defaults with a secret store.
- Keep the same paths, feature names, and MySQL tables unless that playbook
  says otherwise.

Until that signature exists, agents refuse this work even if Gate 2 is approved
for the functional build.
