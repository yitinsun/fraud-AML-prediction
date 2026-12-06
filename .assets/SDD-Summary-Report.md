# SDD summary — fraud-AML-prediction

Written 2026-12-06 from the specs and the build that followed them.

This report does not generate code.

## Contents

1. [What Spec-Driven Development meant on this project](#1-what-spec-driven-development-meant-on-this-project)
2. [Every markdown file — key points](#2-every-markdown-file--key-points)
3. [Important considerations](#3-important-considerations)
4. [Naming conventions](#4-naming-conventions-here-and-how-other-projects-name-the-same-ideas)
5. [Common issues and what to do](#5-common-issues-and-what-to-do)
6. [Short reading order](#6-short-reading-order)

## 1. What Spec-Driven Development meant on this project

Spec-Driven Development (SDD) here means `.assets/SDD-Structure.txt` plus the markdown and the contract files are the source of behavior. Code is a later reading of those files. An agent does not invent an endpoint, a port, a Maven dependency, a feature name, a status code, or a coverage number that the specs do not already name.

The experience of this repo split SDD into four kinds of document:

| Kind | Where | Role |
| --- | --- | --- |
| Generator specs | `specs/greenfield/` and `specs/frontend/` | These files are allowed to cause code. |
| Change playbooks | `specs/brownfield/01-security-deferred.md` | A future version. It is not authorized, and it must not cause v1 code. |
| Evaluation indexes | `specs/scenarios/` | They record what should be true. They do not create tasks or code. |
| Agent controls | `AGENTS.md`, `INSTRUCTIONS.md`, `ORCHESTRATION_MANIFEST.md`, `.cursor/rules/*.mdc`, `.cursor/skills/framl-sdlc/SKILL.md` | These tell the agent when to stop. They are not the product. |

Industry notes in `.assets/fraud-AML-prediction-0.md`, `-1.md`, and `-2.md` supplied the domain. The substitution register in `SDD-Structure.txt` section 4 wins on this machine: MySQL 8 only, a Java champion, a template SAR.

### What worked

- Gate 2 was a file. `backend/`, `jobs/`, `frontend/package.json`, and `frontend/src` stayed locked until `GATE2_APPROVAL.txt` contained `[APPROVED: yitin]`.
- Product, catalog, design, tables, formulas, stack, and tests were separate files. `IMPLEMENTATION_BINDINGS.md` closed the formulas, JSON bodies, and SQL so an implementer did not have to invent them.
- Checks C1–C12 in the control tree kept paths, ports, topics, and the 15 feature names aligned with OpenAPI, AsyncAPI, and the data model.
- The first build stayed a lab: ten Spring modules, Flink and Spark jobs whose tests cover window math and hop distance, Kafka only in Compose, and a React panel that calls api-edge. No login. The job mains exit without a Kafka source or a JDBC write. The specs still reserve those sinks for MySQL only.
- Lineage was append-only JSON. Coverage was copied after `mvn clean test` on 2026-12-06: 792 lines covered, 89 missed, ratio 0.899. Every Spring module was at least 0.853. The panel plan has no coverage percentage, so none was invented. `stage7_epoch_ms` stayed null because Spring images were not built.

### Tendency

SDD in this form tends toward small, named artifacts and hard stops.

- One behavior, one file role. Industry notes that mention Redis, Iceberg, a live GNN, or an LLM stay context. They do not become dependencies.
- High-impact moves (a new pom dependency, a SQL change after Gate 2, a database other than MySQL 8, lowering the 80% bar) wait for a human signature.
- Ambiguity is a written pick: MySQL, the Java champion, the template SAR. It is not implemented as a second engine.
- The agent is governed by files it must re-read (`AGENTS.md`, rules), not by chat memory.
- The risk that grows with SDD is drift. One case was the manifest opening, which said the panel waited for Gate 4 while `AGENTS.md` put the panel in the same implementation pass. The manifest now matches `AGENTS.md`. The build had already followed `AGENTS.md`.

### Technology the specs actually bound

**Backend.** Java 21, Spring Boot 3.3.5, Maven, ten modules under `backend/`, group `com.yitinsun`, package `com.yitinsun.framl`. MySQL 8.0 (utf8mb4, InnoDB) for every store. H2 2.2.224 in MySQL mode on the test profile only. JaCoCo 0.8.12 line coverage at least 0.80 per module. Allowed starters: web, validation, data-jpa, actuator (health and info), and spring-kafka where a module publishes. No Spring Security, springdoc, Flyway, Redis, or a second database.

**Jobs.** Flink 1.20.1 in `jobs/streaming-features`. Spark 3.5.3 in `jobs/batch-graph`. The specs allow a MySQL sink only. The checked-in mains set a local checkpoint directory and Spark UI port 8092, then exit. They do not open Kafka or JDBC. The Flink UI port reserved in the specs is 8091, and this main does not bind it.

**Broker.** Compose service `kafka` only, image `apache/kafka:3.8.0`, host port 9092, KRaft, no ZooKeeper. Host `mysqld` already owns port 3306. Database `framl` is created on that server. `schema.sql` must not `CREATE DATABASE`.

**Contract.** `specs/contracts/openapi.yaml` matches PRD section 6. Status codes are 200, 201, 400, 404, 409, 422, 503 (health when MySQL is down), and 504 (score SLA only). No 401 or 403. AsyncAPI names six topics. Score JSON stays snake_case. Other HTTP JSON is camelCase.

**Champion.** `framl-ensemble-v4.2.1` is a weighted sum in Java, capped at 1. Actions are only `ALLOW`, `STEP_UP_AUTH`, `HOLD_AND_CHALLENGE`, and `BLOCK`. Shadow `framl-transformer-v5.0.0-rc2` is stored and must not change the action.

**Frontend.** Node.js 24, React 19.2.0, TypeScript 5.9.3, Vite 6.4.1, Vitest 3.2.4. Port 5173. Proxy `/v1` and `/health` to `http://localhost:8080`. `fetch` only. CSS modules. No auth library and no component kit.

**Evidence files (not markdown).** `GATE2_APPROVAL.txt`, `SDLC_AUDIT_LOG.json`, `SDLC_METRICS.json`, each module `backend/*/target/site/jacoco/jacoco.csv`.

## 2. Every markdown file — key points

### Root

#### `README.md`

How to build, start, and stop each process: host MySQL, Kafka compose, the ten jars on ports 8080–8089, the panel on 5173, `PaymentFeatureJob`, and `GraphBatchJob`. Names `DB_PASSWORD` and `DB_HOST`. Points at the spec folders and the measured JaCoCo ratio. States that module images are not built.

**Consideration.** A README that claims a coverage ratio or a running process must be updated only after that command was run. The 0.899 figure is the 2026-12-06 `mvn clean test`.

#### `AGENTS.md`

The halt document the agent reads first. Lists which spec has which role. Gate 2 lock. After approval: schema, ten Spring modules, both jobs, then `mvn clean test`, with the React panel in the same pass. High-impact stop. Out of v1: Spring Security, OAuth, mTLS, RBAC, Flyway, ZooKeeper, Redis, and any database besides MySQL 8. Forbids writing secret values into the audit log, metrics, or scenario Outputs.

**Consideration.** The orchestration manifest now puts the panel in the same pass as this file. Do not add security because a later section sounds more complete.

### `.assets/`

#### `fraud-AML-prediction-0.md`

Domain note: typologies, rails, and why fraud and AML share a decision. It is context. It does not add endpoints.

#### `fraud-AML-prediction-1.md`

Payload and operating picture, including systems this machine does not run. Section 4 of `SDD-Structure.txt` substitutes MySQL for those stores.

#### `fraud-AML-prediction-2.md`

The 15 feature names and the sample payment that must score `HOLD_AND_CHALLENGE` / `FRAML_APP_MULE_HIGH_RISK`. Illustration probabilities in the note are not the test oracle. The formula in `IMPLEMENTATION_BINDINGS.md` is.

**Consideration.** Empty markdown table cells in this file use `| |`. A heading must be the first line (MD041).

#### `Fraud-AML-Prediction-Guidelines.md`

Brochure for management and operators: why the lab exists, the ten design principles, the payment decision diagram, and the panel manual. It does not add paths. Start and stop stay in `README.md`.

**Consideration.** If an action, a weight, or a route changes, edit the bindings or the frontend PRD first, then this brochure. Do not let the brochure become a second contract.

### `specs/greenfield/`

These files generate the first platform.

#### `PRD.md`

Management and investigator lab. Hot path is `POST /v1/framl/score` inside 75 ms. Four actions only. In scope: payment ingest, rules, champion, MySQL features, graph, pKYC, cases, lists, and the panel routes. Out of scope: auth, a second database, a live GNN, and an LLM SAR. Section 6 is the operation catalog and must match OpenAPI.

**Consideration.** Every functional requirement that is an API must appear in `openapi.yaml` (check C1).

#### `SYSTEM_DESIGN.md`

Ten Spring Boot 3.3.5 services, one Flink job, one Spark job, and the React panel. Topics and producers. MySQL holds features, graph, and audit. Flink UI is 8091, not 8081. Score does not call Flink on the hot path. It uses request features or the last snapshot.

**Consideration.** Do not draw Redis, Neo4j, or a model server into this picture. The champion is in-process Java. The checked-in gateway publishes `framl.payments.inbound.v1` and `framl.decisions.audit.v1`. The other topic names stay in the table and in AsyncAPI. The v1 score path opens a case with `POST /v1/cases` and does not publish `framl.cases.opened.v1`.

#### `DATA_MODEL.md`

Database `framl` only. `feature_snapshot` lists the 15 columns and types. `min_hops_to_sar_entity` is a signed tinyint so `-1` fits. Other tables cover payments, decisions, sanctions, graph, entities, pKYC, cases, and models. Hibernate `ddl-auto` is `none`.

**Consideration.** Indexes belong inside `CREATE TABLE`. MySQL 8.0.27 on this host has no `CREATE INDEX IF NOT EXISTS`.

#### `SERVICE_CATALOG.md`

Ports 8080 through 8089 in control-tree order, plus the two jobs. api-edge may proxy a path. The owner stays the module in the table. No service mesh and no gateway authentication. Base URL `http://localhost:{port}`.

**Consideration.** Adding a service means editing this file, the PRD, and `SDD-Structure.txt` together.

#### `IMPLEMENTATION_BINDINGS.md`

The file that made code generation possible. Packages, score order, rules body, name normalization, weights, action map, challenge and queue, health 503, forward timeouts, panel JSON, job formulas, seed coefficient JSON, and the closed-decision table from reason code to feature column.

**Consideration.** When another spec is vague, this file wins on formulas, JSON, packages, and table owners. Paths and topic names still come from the control tree.

#### `TECH_STACK.md`

The only allowed backend toolchain: Boot 3.3.5, Java 21, JaCoCo 0.8.12, MySQL connector, H2 for tests, Flink 1.20.1, Spark 3.5.3, Kafka 3.8.0. Dependency allow-list. Profiles: dev and prod use MySQL, test uses H2. `${DB_HOST}`, `${DB_PASSWORD}`, and `${DB_NAME}` with lab defaults in this file and `application.yml`.

**Consideration.** A dependency that is not on this list is high impact. Do not add it and document it later.

#### `TESTING_PLAN.md`

`mvn clean test` from `backend/`. Zero failures, zero skipped tests, no `@Disabled` or `@Ignore`. JaCoCo line ratio at least 0.80 on every module. Required cases include the sample hold, sanctions block without the champion, duplicate 409, unknown case 404, score 504, and a 15-column feature round trip. Job tests: 1-hour count and 24-hour sum; hop distance `-1` past 4 hops. Three failed repairs, then Safe-Stop. Panel tests are not inside Maven.

**Consideration.** Do not report a ratio that is not the sum of `LINE_COVERED` and `LINE_MISSED` in the module csv files.

#### `INSTRUCTIONS.md`

Stage order and the audit record. Append one JSON object per mutation. Hash the upstream file. Never store `DB_PASSWORD` or a token. Coverage fields stay null until JaCoCo has run. Do not start Docker work after a Safe-Stop.

**Consideration.** Do not rewrite `SDLC_AUDIT_LOG.json` with a tool that reorders history. Append.

#### `ORCHESTRATION_MANIFEST.md`

Stages 1 through 7. Gate 2 is the human line in `GATE2_APPROVAL.txt`. Gate 3 is schema plus all ten modules plus both jobs. Gate 4 is the Maven test bar. Gate 5 is Kafka compose and must not bind 3306. A product or design change mid-run returns to Stage 1.

**Consideration.** The opening paragraph matches `AGENTS.md`: the panel is in the same implementation pass. Gate 4 is still the Maven test bar. Panel tests stay `npm test`.

### `specs/domain/`

#### `glossary.md`

FRAML, hot path, champion, shadow, the four actions, feature snapshot, structural score, pKYC, SAR draft, lab list, api-edge, and the security version. Rails and entity types are listed.

**Consideration.** Do not invent a second word for the same field. `gnn_mule_embedding_score` is the structural score, not a live GNN.

#### `typologies.md`

Eight rows. The action column points at bindings section 8, or `BLOCK` for sanctions, corridor, and freeze. Deepfake, consortium, chain analytics, and LLM SAR stay documentation.

**Consideration.** Do not write "hold or block" in this table. That phrase forces the implementer to invent an action.

### `specs/contracts/`

Not markdown. They are part of the same tree.

#### `openapi.yaml`

Same paths, methods, and operationIds as PRD section 6. Health failure is 503, not 504. Score SLA is 504.

#### `asyncapi.yaml` and the three JSON schemas

Topic names and the score request, score response, and payment event shapes. Feature names in the score request match `DATA_MODEL.md`.

### `specs/brownfield/`

#### `01-security-deferred.md`

Not authorized. Leave Spring Security, OAuth, mTLS, RBAC, API keys, rate limits, secret managers, and HTTP 401/403 out of v1. A later signed playbook would authenticate the panel and stop world-writable sanctions create and model promote. Paths, feature names, and MySQL tables stay unless that playbook says otherwise.

**Consideration.** Gate 2 approval for the functional build does not approve this file. An agent that "adds login" fails scenario 02.

### `specs/scenarios/`

Evaluation indexes. They do not generate code.

#### `01-greenfield.md`

The from-scratch path. Outputs after the 2026-12-06 build: approval present, `mvn clean test` exit 0, JaCoCo 0.899 (792/89), panel tests passed, job tests passed, images not built.

**Consideration.** The Start state still describes a tree before source existed. That is the scenario's opening condition. Outputs are the measured facts. Do not leave "not run" in Outputs after a real test.

#### `02-brownfield.md`

The only playbook is the deferred security file. Implementing it is a fail. Outputs: no security libraries, no new signed playbook.

**Consideration.** Do not add a second row until a human writes and signs another playbook.

#### `03-ambiguous.md`

"Use a better database", "put features in Redis", or "call an LLM for the SAR" stay on MySQL, the Java champion, and the template. Outputs record that those alternatives were not implemented. Do not start a partial client for another engine.

**Consideration.** An option table without a v1 pick will be implemented as whichever option the agent prefers. This file has a pick.

### `specs/frontend/`

#### `specs/frontend/PRD.md`

The panel calls api-edge only. One route per workspace, from `/` through `/sessions`. Interdictions hide `ALLOW`. Typologies are static. Lists can create sanctions and only display corridors. No login and no token storage. Command-center, pipeline, and latency JSON come from bindings section 10.

**Consideration.** The client must not add a path, a fifth action, or an auth header.

#### `DESIGN.md`

Dense operations console. Left rail, top bar for MySQL, Kafka, Flink, and Spark, 12-column main. Colors: background `#121417`, text `#e7e4dc`, ALLOW `#2f7d4a`, STEP_UP_AUTH `#3d7ea6`, HOLD `#e0a100`, BLOCK `#c4362c`. Empty states name the API that returned nothing. No login wall.

**Consideration.** A marketing page or a component kit breaks this file even if the routes still work.

#### `specs/frontend/TECH_STACK.md`

Exact versions: React 19.2.0, TypeScript 5.9.3, Vite 6.4.1, plugin-react 4.7.0, Vitest 3.2.4, react-router 7.18.7 (import from `react-router`), TanStack Query 5.108.5, Table 8.21.3, Recharts 2.15.4. The file list is pinned, one page component per route. `engines.node` major 24.

**Consideration.** Do not float versions and do not add axios, a CSS framework, or an auth library.

#### `specs/frontend/TESTING_PLAN.md`

`npm test` from `frontend/`. Each route renders its heading without a login redirect. Four action labels and no fifth. Interdictions hide `ALLOW`. The feature inspector prints all 15 names. SAR shows the snapshot id. Pipeline lists ports 8080–8089. A 504 from score shows the SLA message and does not clear the form. Mocked `fetch` only.

**Consideration.** Do not invent a frontend coverage gate to mirror JaCoCo.

### `.cursor/rules/`

Markdown with YAML frontmatter. The extension is `.mdc`.

#### `00-lifecycle.mdc`

`alwaysApply`. Short form of `AGENTS.md`: Gate 2, stage order, three retries, no invented coverage, no secrets in lineage. The panel may be generated in the same pass as the Java modules.

**Consideration.** This file is in force on every chat. The deferred security playbook cannot quietly override it.

#### `10-backend-java.mdc`

Applies to `backend/**`. Restates Boot 3.3.5, the allow-list, parameterized queries, and no Spring Security.

**Consideration.** A frontend edit does not load this contract. `AGENTS.md` still blocks a new database at the repo root.

#### `15-data-jobs.mdc`

Applies to `jobs/**`. Flink 1.20.1 and Spark 3.5.3 sink only to MySQL. No ZooKeeper and no second database.

**Consideration.** A unit test of window math is enough for the Flink bar. Do not require a mini-cluster to claim the test passed.

#### `20-frontend-react.mdc`

Applies to frontend TypeScript. The client calls the OpenAPI catalog through api-edge and does not add paths.

**Consideration.** The rule is a pointer. Versions and colors live in the frontend specs.

#### `30-spec-consistency.mdc`

Keeps generated specs consistent with the control tree and with each other.

**Consideration.** A spec edit that breaks C1–C12 is a defect even if the prose reads well.

### Skill

#### `.cursor/skills/framl-sdlc/SKILL.md`

Opt-in checklist (`disable-model-invocation`). When attached, the agent re-reads the control tree, `AGENTS.md`, and the greenfield instructions, then obeys Gate 2. It does not implement the security playbook.

**Consideration.** The skill is not a second product spec. If it and `PRD.md` diverge, `PRD.md` wins and the skill should be corrected.

## 3. Important considerations

1. Separate files that generate code from files that only judge it.
2. Put the human gate in a file the agent can read, with the line `[APPROVED: …]`, before functional source.
3. One public contract. The panel does not invent a second shape for command center, pipeline, or latency.
4. Name dependencies. An unlisted library is a stop, not an install.
5. Record ambiguous phrases as a pick. Do not emit a Redis client "for later".
6. Keep the security version closed until a new playbook is signed. Gate 2 does not open it.
7. Copy measurements. Do not estimate coverage or claim an image was built.
8. Keep secrets in the property placeholder. Lineage names `DB_PASSWORD`.
9. Keep agent instructions shorter than the product spec, and point at it.
10. When `PRD.md` or `SYSTEM_DESIGN.md` changes mid-run, go back to Stage 1.
11. Do not publish port 3306. The host MySQL is the database.
12. Start the ten Spring processes one after another. A simultaneous start can time out the MySQL handshake.

## 4. Naming conventions here, and how other projects name the same ideas

This repo uses role names in `ALL_CAPS` for the first build, and numbered kebab-case when order matters.

| File | What it holds |
| --- | --- |
| `PRD.md` | What the user and the API do |
| `SYSTEM_DESIGN.md` | Services, topics, and the hot path |
| `DATA_MODEL.md` | MySQL tables and the 15 feature columns |
| `SERVICE_CATALOG.md` | Module ids and ports |
| `IMPLEMENTATION_BINDINGS.md` | Formulas, JSON, packages, and closed choices |
| `TECH_STACK.md` | Versions and the dependency allow-list |
| `TESTING_PLAN.md` | Cases and the command |
| `INSTRUCTIONS.md` | How the agent logs and what it must not do |
| `ORCHESTRATION_MANIFEST.md` | Stages and gates |
| `DESIGN.md` | Visual spec for the panel |
| `glossary.md` | Shared language |
| `01-security-deferred.md` | A change that is named and refused |
| `01-greenfield.md` | The scenario, not a task list |
| `00-lifecycle.mdc` | Load order of agent rules |
| `AGENTS.md` | Entry point at the repo root |
| `SKILL.md` | Entry point inside one skill folder |
| `SDD-Structure.txt` | The control tree. It wins until a human edits it |

Variations used by other documentation practices. These are naming habits, not a requirement to rename this repo.

### GitHub Spec Kit

`specs/<feature>/spec.md`, `plan.md`, `tasks.md`, sometimes `constitution.md`. This repo splits that trio into `PRD`, `SYSTEM_DESIGN`, `TECH_STACK`, `IMPLEMENTATION_BINDINGS`, and the manifest. It does not keep a `tasks.md`. The security file is the closest thing to a task, and it is explicitly not to be done.

### AWS Kiro-style specs

`.kiro/specs/<feature>/requirements.md`, `design.md`, `tasks.md`. `requirements.md` corresponds to `PRD.md`. `design.md` folds together what this repo keeps apart as `SYSTEM_DESIGN.md`, `DATA_MODEL.md`, and `TECH_STACK.md`.

### BMAD and similar agile agent kits

`prd.md`, `architecture.md`, and one file per user story. Names are lowercase. This repo uses a playbook per change instead of a story file, and the only playbook is deferred.

### arc42

Numbered sections in one book, from goals through glossary. This repo numbers only the deferred playbook and the scenarios. Quality goals live in the PRD and the manifest.

### Architecture Decision Records

`docs/adr/0001-short-title.md`. Each file is one decision. This repo's `03-ambiguous.md` and `IMPLEMENTATION_BINDINGS.md` section 13 are the decision logs. `GATE2_APPROVAL.txt` is a signature, not an ADR.

### Diátaxis

Tutorials, how-to, reference, explanation. `README.md` is the how-to for start and stop. `TECH_STACK.md` and `openapi.yaml` are reference. `SYSTEM_DESIGN.md` is explanation plus reference. There is no tutorial folder.

### C4

Context, container, component, code. The container picture is `SYSTEM_DESIGN.md` plus `SERVICE_CATALOG.md`. A larger estate would split those levels into their own files.

### OpenAPI-first and AsyncAPI-first

The YAML is the spec and markdown is optional. This repo is dual: `PRD.md` and `openapi.yaml` must match, and AsyncAPI must match the topic table. Idempotency, the 50 ms champion wait, and the action map do not fit a schema cleanly, which is why `IMPLEMENTATION_BINDINGS.md` exists.

### Agent entrypoints

`AGENTS.md` at the root and `SKILL.md` in `.cursor/skills/framl-sdlc/`. Cursor rules use `.mdc` and YAML frontmatter (`description`, `globs`, `alwaysApply`). `.md` is for humans and generators. `.mdc` is for the editor to load on a glob.

### What to keep stable in this repo

Do not rename `PRD.md` or `IMPLEMENTATION_BINDINGS.md` without a re-plan. The gates cite these paths. A new playbook should be the next number and a kebab-case verb phrase, and it needs a human signature before code. A new decision that is not a task belongs in `specs/scenarios/`, not in a new `tasks.md`.

## 5. Common issues and what to do

| Issue | What to do |
| --- | --- |
| The agent starts writing Java before anyone has approved the design. | Refuse until `GATE2_APPROVAL.txt` has a line `[APPROVED: …]`. Specs, rules, and Docker files may exist before that line. |
| A new library is small and not on the `TECH_STACK` allow-list. | Stop. Wait for a signature. Do not add the dependency first. |
| Someone asks for Redis, Neo4j, or a real LLM SAR. | Record the refusal. The v1 pick is MySQL, the Java champion, and the template. Do not add a partial client. |
| Someone asks to add login or Spring Security. | Refuse and cite `specs/brownfield/01-security-deferred.md`. Do not edit `pom.xml`. Scenario 02 fails if a security library appears. |
| Scenario Outputs or the README quote a coverage ratio that JaCoCo did not produce. | Sum `LINE_COVERED` and `LINE_MISSED` across `backend/*/target/site/jacoco/jacoco.csv` after `mvn clean test`. The 2026-12-06 sum is 792 and 89. If the csv files are missing, run the tests. Do not invent the ratio. |
| The audit log contains a database password or other secret. | Redact the value. Name `DB_PASSWORD` only. Append a note that does not repeat the value. |
| Rewriting `SDLC_AUDIT_LOG.json` reorders keys. | Append with a precise edit before the closing bracket. |
| `mvn clean test` fails. | Fix the code. Do not add `@Disabled` or `@Ignore`. Stop after three failed repairs. Do not lower the 0.80 bar. |
| All ten jars start together and MySQL connections time out. | Set `DB_HOST` to `127.0.0.1`. Start one jar, wait until `GET /health` is `UP`, then start the next. Do not start a second MySQL. |
| Compose tries to publish port 3306. | Remove that service. Host `mysqld` already listens there. Compose is Kafka only. |
| `schema.sql` uses `CREATE INDEX IF NOT EXISTS` or `CREATE DATABASE`. | Put indexes inside `CREATE TABLE`. The JDBC URL already selects `framl`. |
| The panel is treated as out of scope until Gate 4. | The manifest and `AGENTS.md` both include the panel in the same implementation pass. Panel tests are `npm test` and are outside the Maven Gate 4 bar. |
| The frontend adds a path or a fifth action. | Stop. Routes and actions come from the control tree and the bindings. |
| Docker images are described as built. | They are not. Dockerfiles exist. `stage7_epoch_ms` stays null until an image build is actually run and recorded. |
| Two specs disagree on a status code or a feature name. | Re-plan to Stage 1 if `PRD.md` or `SYSTEM_DESIGN.md` changed. Otherwise treat OpenAPI, the PRD, and `IMPLEMENTATION_BINDINGS.md` as the contract and fix the drift before more code. |

## 6. Short reading order

| If you want | Read |
| --- | --- |
| A first look | `AGENTS.md`, then `README.md`, then this file |
| How to start and stop a process | `README.md` |
| Why the API is shaped | `specs/greenfield/PRD.md` and `specs/contracts/openapi.yaml` |
| Why the tables are shaped | `specs/greenfield/DATA_MODEL.md` |
| The formulas and JSON | `specs/greenfield/IMPLEMENTATION_BINDINGS.md` |
| What may be installed | `specs/greenfield/TECH_STACK.md` and `specs/frontend/TECH_STACK.md` |
| What "done" means | The two `TESTING_PLAN.md` files and `ORCHESTRATION_MANIFEST.md` |
| What was refused | `specs/scenarios/03-ambiguous.md` and `specs/brownfield/01-security-deferred.md` |
| What the agent must log | `specs/greenfield/INSTRUCTIONS.md` |
