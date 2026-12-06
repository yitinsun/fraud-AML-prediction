# Fraud and AML prediction — guidelines

Brochure for management, payments operations, investigators, and model
owners. It states why the lab exists, the rules the design follows, and how
to use the panel. It does not add endpoints, ports, or formulas. Those stay
in `.assets/SDD-Structure.txt` and `specs/`. Start and stop commands are in
`README.md`.

## Contents

1. [Business purpose](#1-business-purpose)
2. [Design principles](#2-design-principles)
3. [How one payment is decided](#3-how-one-payment-is-decided)
4. [User manual](#4-user-manual)
5. [What this version does not do](#5-what-this-version-does-not-do)

## 1. Business purpose

Fraud controls and AML monitoring must see the same payment, the same
entity, and the same case. Instant rails (FedNow, RTP, SEPA Instant) need
that decision inside 75 ms. An overnight batch is not the hot path.

v1 is one FRAML lab, not two case systems. A payment comes in as an
ISO 20022 `pacs.008` style event. Deterministic list rules run first. The
champion score runs only when those rules do not block. The platform
returns one of four actions, keeps the feature snapshot and the decision
in MySQL, and can open a case with a template SAR draft.

### Who it is for

| Reader | What they use the lab for |
| --- | --- |
| Management | Command center: action mix, open cases, pKYC queue, champion version. No privileged role is enforced. |
| Payments operations | Holds and releases on the decision tape and the interdiction queue. |
| Fraud and AML investigators | Entity, graph, case dossier, disposition, and the SAR template. |
| Model and typology owners | Champion, shadow, reason codes, and the typology catalog. |

### What a decision protects

| Action | Business meaning |
| --- | --- |
| ALLOW | The payment may proceed. No challenge and no investigation queue. |
| STEP_UP_AUTH | Ask for a stronger authentication step before release. |
| HOLD_AND_CHALLENGE | Cooling-off warning and an out-of-band callback. The case goes to the priority FRAML queue. |
| BLOCK | Stop the payment. Sanctions, a blocked corridor, or an account freeze. A case is still opened. |

A hard rule block does not wait for the model. If the champion does not
answer within 50 ms, the lab stores a fallback and returns HTTP 504. The
stored fallback action is the rules result (`BLOCK` or `ALLOW`), disposition
`FRAML_SLA_FALLBACK`.

The sample payment in `.assets/fraud-AML-prediction-2.md` is the business
illustration of a coached push-payment to a mule-like beneficiary. Under
the champion formula it is `HOLD_AND_CHALLENGE` with disposition
`FRAML_APP_MULE_HIGH_RISK`. The probabilities printed in that note are an
illustration. The formula in `IMPLEMENTATION_BINDINGS.md` is the oracle.

## 2. Design principles

1. **One platform.** Fraud and AML share the payment, the entity, and the
   case. The panel does not keep a second product.
2. **Rules before the model.** Sanctions name, sanctions score at or above
   0.92, a blocked corridor, and an account freeze return `BLOCK` and skip
   the champion. The HTTP result of that block is 200.
3. **A time budget with a recorded fallback.** End to end is 75 ms. The
   champion wait is 50 ms. A miss is stored. It is not a silent allow.
4. **Point-in-time evidence.** The decision keeps the feature snapshot id,
   the reason codes, and an audit row in MySQL database `framl`.
5. **One database.** Features, graph, lists, cases, and model rows are
   MySQL 8 tables. Redis, Neo4j, and a lakehouse are not in this version.
6. **A Java champion.** `framl-ensemble-v4.2.1` is a fixed weighted sum.
   Shadow `framl-transformer-v5.0.0-rc2` is recorded after the action and
   must not change it.
7. **One front door.** The panel calls api-edge only. It does not add
   paths and it does not call ports 8081–8089 from the browser.
8. **A lab, not a production control.** There is no login. List create and
   model promote are world-writable so management can review the flow.
   That is not an access-control design. The security version is
   `specs/brownfield/01-security-deferred.md`.
9. **A template SAR.** `auto_draft_sar_dossier` fills a narrative from case
   fields. There is no external model call.
10. **Named signals only.** The typology page lists signals the feature
    row can carry. Deepfake liveness, consortium queries, live chain
    analytics, and an LLM adverse-media pass stay documentation.

## 3. How one payment is decided

```mermaid
flowchart TD
  pay[Payment event] --> rules[Rules: sanctions, corridor, freeze]
  rules -->|BLOCK| blocked[BLOCK, champion skipped]
  rules -->|ALLOW| features[Request features or latest snapshot]
  features --> champion[Champion framl-ensemble-v4.2.1]
  champion --> map{Action map}
  map -->|composite high and mule signal| hold[HOLD_AND_CHALLENGE]
  map -->|composite mid or new device| step[STEP_UP_AUTH]
  map -->|otherwise| allow[ALLOW]
  hold --> caseNode[POST case and template SAR]
  blocked --> caseNode
  champion -.-> shadow[Shadow recorded after the action]
```

The champion adds a weight only when its condition is true, then caps the
sum at 1. Fraud probability is the fired fraud weights. AML probability is
the fired remaining weights. At most three reason codes are returned,
heaviest first. Full weights are `IMPLEMENTATION_BINDINGS.md` section 7.

| If this is true | Action | Disposition |
| --- | --- | --- |
| Rules returned BLOCK for a sanctions name or score | BLOCK | FRAML_SANCTIONS_BLOCK |
| Rules returned BLOCK for a corridor | BLOCK | FRAML_CORRIDOR_BLOCK |
| Rules returned BLOCK for a freeze | BLOCK | FRAML_ACCOUNT_FREEZE |
| Composite at least 0.85 and call, pass-through, or graph fired | HOLD_AND_CHALLENGE | FRAML_APP_MULE_HIGH_RISK |
| Composite at least 0.65, or a new device with a high amount | STEP_UP_AUTH | FRAML_STEP_UP |
| Otherwise | ALLOW | FRAML_ALLOW |

| Action | Challenge | Queue |
| --- | --- | --- |
| ALLOW | NONE | NONE |
| STEP_UP_AUTH | STEP_UP_AUTH | FRAUD_STEP_UP |
| HOLD_AND_CHALLENGE | COOLING_OFF_WARNING_AND_OUT_OF_BAND_CALLBACK | PRIORITY_FRAML_INVESTIGATIONS |
| BLOCK | NONE | SANCTIONS_REVIEW |

`HOLD_AND_CHALLENGE` and `BLOCK` open a case and draft the SAR template.
The case event name `framl.cases.opened.v1` is declared. The v1 score path
opens the case with `POST /v1/cases` and does not publish that topic.

### Where the pieces sit

```mermaid
flowchart LR
  panel[Panel :5173] --> edge[api-edge :8080]
  edge --> gw[payment-gateway :8081]
  edge --> rest[Modules :8082-8089]
  gw --> mysql[(MySQL framl :3306)]
  gw --> kafka[Kafka :9092]
```

MySQL is the host server already on port 3306. This repo does not start a
second database. Kafka is the only Compose service. Flink and Spark are
jobs. Their UI ports are reserved at 8091 and 8092 so they do not use
8081. The checked-in job mains exit after setup. Pipeline health can show
Flink and Spark down while the Spring modules are up. That matches this
build.

## 4. User manual

### 4.1 Before you open the panel

Follow `README.md` for each start and stop command. In short:

1. Confirm host MySQL is already listening on port 3306. Database `framl`.
   Set `DB_HOST` to `127.0.0.1` when `localhost` stalls. The password
   property is `DB_PASSWORD`. Do not copy its value into notes or tickets.
2. Start Kafka from the repo root with `docker compose up`.
3. Package the Spring modules from `backend/`, then start each jar and
   wait until `GET /health` on that port returns `{"status":"UP"}`. Start
   the next jar only after that. Starting all ten at once can time out
   MySQL.
4. From `frontend/`, run `npm install` once, then `npm run dev`.
5. Open `http://localhost:5173`.

Stop a module by its port, Kafka with `docker compose stop`, and the panel
with Ctrl+C. Those commands are in the README. Stopping MySQL affects
other labs on this machine.

Health `UP` is HTTP 200. If MySQL does not answer, health is HTTP 503
`{"status":"DOWN"}`. There is no login page and no HTTP 401 or 403.

### 4.2 How the screen is organized

The panel is a dense operations console. The left rail lists every
workspace and stays visible. The top bar shows MySQL, Kafka, Flink, and
Spark as up or down, plus champion `framl-ensemble-v4.2.1`. Lists keep a
table and an inspector. You do not leave the page to read one row.

Colors: ALLOW `#2f7d4a`, STEP_UP_AUTH `#3d7ea6`, HOLD_AND_CHALLENGE
`#e0a100`, BLOCK `#c4362c`. Background `#121417`, text `#e7e4dc`. An empty
table names the API that returned nothing.

### 4.3 Workspaces

| Route | Use it when you need to |
| --- | --- |
| `/` | Read the command center: action counts, open cases, pKYC depth, and the latest decisions. |
| `/decisions` | Read the decision tape and submit a score. A 504 shows `SCORE_SLA` and leaves the form text in place. |
| `/interdictions` | Work the queue. ALLOW is hidden. STEP_UP_AUTH, HOLD_AND_CHALLENGE, and BLOCK remain. |
| `/entities/:id` | Open an entity: identity, UBOs, and pKYC rating. |
| `/graph` | Read rings, neighborhood, and hop distance. |
| `/features` | Inspect one account snapshot. All 15 feature names are listed. |
| `/cases` | List cases and open one. |
| `/cases/:id` | Read the dossier, record a disposition, and draft the SAR. The snapshot id stays visible. |
| `/typologies` | Read the static catalog. This page does not call an API. |
| `/models` | Compare champion and shadow. Promote is a lab control with no access check. |
| `/pkyc` | Read the rescore queue and request a rescore. |
| `/lists` | Read and create sanctions. Corridors are display only. |
| `/pipeline` | See MySQL, Kafka, Flink, Spark, and ports 8080–8089. |
| `/onboarding` | Submit an onboarding assessment. |
| `/sessions` | Submit a session score. |

A decision inspector also reads `GET /v1/framl/decisions/{txId}` and
`GET /v1/audits/decisions/{txId}`.

### 4.4 Investigator checklist

1. Start from Interdictions, not from the full tape. ALLOW is already
   filtered out.
2. Open the row. Read the top reason code and the feature values in the
   inspector.
3. Open the entity and the graph when the reason is fan-in, shared device,
   or hop distance.
4. Open the case. Disposition outcomes are only `CONFIRMED`,
   `FALSE_POSITIVE`, and `ESCALATED`. Case status stays `OPEN`. There is
   no close API in v1.
5. Draft the SAR from the case. The narrative is a template. Cite the
   snapshot id that the draft shows. Do not expect an external writer.

### 4.5 Payments operations checklist

1. Use Decisions to see what just scored, including ALLOW.
2. Use Interdictions for anything that needs a person.
3. `HOLD_AND_CHALLENGE` means cooling-off and a callback, not a sanctions
   block.
4. `BLOCK` means a list or freeze hit. The champion did not run.
5. HTTP 504 on a score means the time budget fired. Read `fallbackAction`.
   Do not treat a timeout as a missing payment. Duplicate `tx_id` is HTTP
   409.

### 4.6 Management checklist

1. Command center first. The four counts are ALLOW, STEP_UP_AUTH,
   HOLD_AND_CHALLENGE, and BLOCK.
2. Pipeline next. A down chip is a process that is not listening. Flink
   and Spark down is expected when those jobs are not running.
3. Models shows which version is champion. Promoting another version is
   immediate and has no approval step in this lab.

### 4.7 Typologies you can actually see

| Typology | What lights up |
| --- | --- |
| APP scam with live coaching | `active_call_new_payee` |
| Mule pass-through | `in_to_out_ratio_1h` at least 0.90 |
| Fan-in collection account | `bene_fan_in_unique_24h` at least 8 |
| Shared-device ring | `device_shared_cust_7d` at least 3 |
| New-device high amount | `new_device_and_high_amt` |
| Early bust-out | account younger than 30 days and amount z-score at least 3 |
| Sanctions, corridor, or freeze | rules, then BLOCK |
| Synthetic onboarding | the onboarding form, not the payment hot path |

Rails on a payment event are `FEDNOW`, `RTP`, `SEPA_INSTANT`, `ACH`,
`WIRE`, `CARD`, and `CRYPTO`. Entity types are `INDIVIDUAL`, `CORPORATE`,
and `TRUST`.

## 5. What this version does not do

- No login, no role switcher, no API keys, and no HTTP 401 or 403.
- No second database and no live graph-neural-network runtime. The column
  `gnn_mule_embedding_score` is a stored structural score.
- No consortium call, no chain analytics node, and no LLM SAR.
- No Spring module images in this build. Dockerfiles exist. Compose runs
  Kafka only.
- Job mains do not keep Flink or Spark running and do not write MySQL by
  themselves. Window math and hop distance are covered by unit tests.

Formulas, JSON fields, and table owners: `specs/greenfield/IMPLEMENTATION_BINDINGS.md`.
HTTP paths: `specs/contracts/openapi.yaml`. Panel behavior:
`specs/frontend/PRD.md` and `specs/frontend/DESIGN.md`.
