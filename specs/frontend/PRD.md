# Panel product requirements

The panel is the management and investigator console. It calls api-edge only
(`http://localhost:8080` via the Vite proxy). It does not add paths.

Routes are section 10 of `.assets/SDD-Structure.txt`.

| Route | Reads or writes |
| --- | --- |
| / | GET /v1/panel/command-center |
| /decisions | GET /v1/framl/decisions |
| /interdictions | GET /v1/framl/decisions, hide ALLOW, show the other three actions |
| /entities/:id | GET /v1/entities/{entityId}, ubos, rating |
| /graph | GET /v1/graph/rings and neighborhood |
| /features | GET /v1/features/{accountId}/snapshot |
| /cases | GET /v1/cases and POST /v1/cases |
| /cases/:id | GET case, POST disposition, POST sar-draft |
| /typologies | No API. Renders `specs/domain/typologies.md` content shipped as a static module. |
| /models | GET /v1/models and POST promote |
| /pkyc | GET /v1/pkyc/queue and POST rescore |
| /lists | GET/POST sanctions and GET corridors |
| /pipeline | GET /v1/panel/pipeline-health |
| /onboarding | POST /v1/onboarding/assess |
| /sessions | POST /v1/sessions/score |

A decision detail drawer uses `GET /v1/framl/decisions/{txId}` and
`GET /v1/audits/decisions/{txId}`.

Actions shown on screen are only `ALLOW`, `STEP_UP_AUTH`,
`HOLD_AND_CHALLENGE`, and `BLOCK`.

There is no login, no role switcher, and no token storage.
Aggregate JSON for the command center, pipeline, and latency pages is
`IMPLEMENTATION_BINDINGS.md` section 10. Do not invent a second shape.
