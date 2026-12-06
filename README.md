# fraud-AML-prediction

Unified fraud and AML (FRAML) lab. Ten Spring Boot services, one Flink job, one Spark job, a Kafka broker, and a React panel. The panel calls api-edge only.

Specs live in `specs/greenfield/` and `specs/frontend/`. The control tree is `.assets/SDD-Structure.txt`. Gate 2 is approved in `GATE2_APPROVAL.txt` (`[APPROVED: yitin]`).

There is no login in v1. Spring Security is `specs/brownfield/01-security-deferred.md` and is not implemented.

## Prerequisites

- JDK 21
- Maven 3.9+
- Node.js 24, for the panel only
- MySQL 8 already listening on port **3306**. Database `framl`, user `root`, charset `utf8mb4`. This repo does not start a second MySQL.
- Docker, only for Kafka. Image `apache/kafka:3.8.0`.

Set `DB_PASSWORD` to the local MySQL password when it differs from the lab default. That default is declared only in `specs/greenfield/TECH_STACK.md` and each module `application.yml`. Do not copy the value into the audit log, metrics, or scenario Outputs.

On this machine, `localhost` can stall on IPv6 while MySQL is busy. Use `127.0.0.1`:

```powershell
$env:DB_HOST = "127.0.0.1"
```

The dev profile is already selected in each `application.yml`. Each module runs `classpath:db/schema.sql` on startup (`CREATE TABLE IF NOT EXISTS`). Hibernate does not create tables.

## Tests

From `backend/`:

```powershell
mvn clean test
```

JaCoCo fails a module below 80% line coverage. The 2026-12-06 run exited 0. Aggregate line ratio **0.899** (792 covered, 89 missed). The lowest module was **0.853**. Those numbers are also in `SDLC_METRICS.json`.

From `frontend/`:

```powershell
npm install
npm test
```

The 2026-12-06 Vitest run passed 3 tests. They mock `fetch` and do not start Spring.

From each job directory, `mvn test`. Those tests do not start MySQL or a Flink cluster.

## Host MySQL

Confirm the server that is already installed:

```powershell
Get-NetTCPConnection -LocalPort 3306 -State Listen
Get-Service | Where-Object { $_.Name -match "mysql" -or $_.DisplayName -match "MySQL" }
```

Start or stop that Windows service only when you intend to take the machine's MySQL down. Other labs on this PC use the same port. This repository has no MySQL container and must not publish 3306.

```powershell
Start-Service -Name "<name from Get-Service>"
Stop-Service -Name "<name from Get-Service>"
```

Create database `framl` once if it is missing (`utf8mb4` / `utf8mb4_unicode_ci`). `schema.sql` does not contain `CREATE DATABASE`.

## Kafka

From the repo root. The compose file has one service, `kafka`, host port **9092**.

Start (foreground):

```powershell
docker compose up
```

Start detached:

```powershell
docker compose up -d
```

Stop the broker and keep the volume:

```powershell
docker compose stop
```

Stop and remove the compose container:

```powershell
docker compose down
```

`docker compose down` does not stop MySQL and does not stop the Spring processes.

## Package the Spring modules

From `backend/`:

```powershell
mvn -DskipTests package
```

Each command below assumes that package step has already produced `target\*.jar`, and that the shell is in `backend/` with `DB_HOST` set. One module listens on one port. Start the next module after `GET /health` on the previous port returns `{"status":"UP"}`. Starting all ten JVMs in the same second can make MySQL refuse connections.

Stop one module by the port it listens on:

```powershell
$listen = Get-NetTCPConnection -LocalPort <port> -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($listen) { Stop-Process -Id $listen.OwningProcess }
```

Stop every Spring module:

```powershell
8080..8089 | ForEach-Object {
  $listen = Get-NetTCPConnection -LocalPort $_ -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
  if ($listen) { Stop-Process -Id $listen.OwningProcess }
}
```

### api-edge — port 8080

The only origin the panel calls. Forwards other `/v1` paths to the owning module.

```powershell
java -jar framl-api-edge\target\framl-api-edge-0.1.0.jar
```

Stop: the shared stop command with port **8080**.

### payment-gateway — port 8081

`POST /v1/framl/score` and decision reads. Publishes to Kafka when the broker is up. Scoring still returns if publish fails.

```powershell
java -jar framl-payment-gateway\target\framl-payment-gateway-0.1.0.jar
```

Stop: port **8081**.

### rules-guardrail — port 8082

Sanctions, corridors, freezes, and `POST /v1/rules/evaluate`.

```powershell
java -jar framl-rules-guardrail\target\framl-rules-guardrail-0.1.0.jar
```

Stop: port **8082**.

### feature-store — port 8083

`PUT` and `GET /v1/features/{accountId}/snapshot`.

```powershell
java -jar framl-feature-store\target\framl-feature-store-0.1.0.jar
```

Stop: port **8083**.

### scoring — port 8084

Champion `framl-ensemble-v4.2.1`. Pure Java weights. No XGBoost process.

```powershell
java -jar framl-scoring\target\framl-scoring-0.1.0.jar
```

Stop: port **8084**.

### graph-intel — port 8085

Neighborhood, hop distance, and rings.

```powershell
java -jar framl-graph-intel\target\framl-graph-intel-0.1.0.jar
```

Stop: port **8085**.

### entity-resolution — port 8086

Entities, onboarding assessment, and session score.

```powershell
java -jar framl-entity-resolution\target\framl-entity-resolution-0.1.0.jar
```

Stop: port **8086**.

### pkyc-risk — port 8087

Risk rating, rescore queue, and `POST /v1/pkyc/{entityId}/rescore`.

```powershell
java -jar framl-pkyc-risk\target\framl-pkyc-risk-0.1.0.jar
```

Stop: port **8087**.

### case-investigation — port 8088

Cases, dispositions, and the SAR template.

```powershell
java -jar framl-case-investigation\target\framl-case-investigation-0.1.0.jar
```

Stop: port **8088**.

### model-governance — port 8089

Model list, promote, and decision audit read.

```powershell
java -jar framl-model-governance\target\framl-model-governance-0.1.0.jar
```

Stop: port **8089**.

### Health

```powershell
8080..8089 | ForEach-Object {
  $response = Invoke-WebRequest -Uri "http://127.0.0.1:$_/health" -UseBasicParsing
  "$_ $($response.Content)"
}
```

`UP` is HTTP 200. MySQL ping failure is HTTP 503 `{"status":"DOWN"}`.

On 2026-12-06 the ten jars were started on this workstation and each health call returned `UP`. They are ordinary Java processes. A reboot stops them. Module images have not been built. `backend/*/Dockerfile` is `eclipse-temurin:21-jre` plus `java -jar /app.jar` for a later image build.

## Panel — port 5173

From `frontend/`, after api-edge is listening on 8080 if you want live data:

```powershell
npm install
npm run dev
```

Open `http://localhost:5173`. Vite proxies `/v1` and `/health` to `http://localhost:8080`. The panel does not add API paths.

Stop: Ctrl+C in that terminal, or:

```powershell
$listen = Get-NetTCPConnection -LocalPort 5173 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($listen) { Stop-Process -Id $listen.OwningProcess }
```

Routes: `/`, `/decisions`, `/interdictions`, `/entities/:id`, `/graph`, `/features`, `/cases`, `/cases/:id`, `/typologies`, `/models`, `/pkyc`, `/lists`, `/pipeline`, `/onboarding`, `/sessions`.

## streaming-features (Flink 1.20.1)

No HTTP port of its own. The port reserved for a Flink UI is **8091**, so it does not collide with payment-gateway on 8081. This entry point does not set that port. `execute` returns immediately, so the process does not stay up to serve 8091. Pipeline health probes 8091 and reports Flink down unless some other process is listening there. Checkpoints go to `file:///tmp/framl-flink-checkpoints`. The entry point is `com.yitinsun.framl.streaming.PaymentFeatureJob`. The required test is the 1-hour count and 24-hour sum in `WindowMathTest`; it does not need a cluster.

From `jobs\streaming-features`:

```powershell
mvn -q test
mvn -q -DskipTests package
mvn -q dependency:build-classpath "-Dmdep.outputFile=target\cp.txt"
$cp = Get-Content target\cp.txt
java -cp "target\streaming-features-0.1.0.jar;$cp" com.yitinsun.framl.streaming.PaymentFeatureJob
```

The job has no Kafka source wired in the main method, so `execute` returns and the process exits. Stop a stuck process:

```powershell
Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" |
  Where-Object { $_.CommandLine -match "PaymentFeatureJob" } |
  ForEach-Object { Stop-Process -Id $_.ProcessId }
```

## batch-graph (Spark 3.5.3)

No HTTP port of its own. Spark local mode uses UI port **8092** while the process is alive. The entry point is `com.yitinsun.framl.batchgraph.GraphBatchJob`. The required test is hop distance `-1` when the path is longer than 4.

From `jobs\batch-graph`:

```powershell
mvn -q test
mvn -q -DskipTests package
mvn -q dependency:build-classpath "-Dmdep.outputFile=target\cp.txt"
$cp = Get-Content target\cp.txt
java -cp "target\batch-graph-0.1.0.jar;$cp" com.yitinsun.framl.batchgraph.GraphBatchJob
```

`GraphBatchJob` opens `local[*]`, then stops the session, so the process exits by itself. Stop a stuck process:

```powershell
Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" |
  Where-Object { $_.CommandLine -match "GraphBatchJob" } |
  ForEach-Object { Stop-Process -Id $_.ProcessId }
```

## URLs the panel uses through port 8080

- `GET /health`
- `GET /v1/panel/command-center`
- `GET /v1/panel/pipeline-health`
- `GET /v1/panel/latency-budget`
- `POST /v1/framl/score` and `GET /v1/framl/decisions`
- Case, entity, graph, feature, model, pKYC, list, onboarding, and session paths in `specs/contracts/openapi.yaml`

Actions are only `ALLOW`, `STEP_UP_AUTH`, `HOLD_AND_CHALLENGE`, and `BLOCK`. Champion version `framl-ensemble-v4.2.1`.

## Specs and lineage

- `specs/greenfield/` — product, design, bindings, tests
- `specs/frontend/` — panel
- `specs/brownfield/01-security-deferred.md` — not v1
- `specs/scenarios/` — evaluation indexes, not code generators
- `.assets/Fraud-AML-Prediction-Guidelines.md` — purpose, principles, and the panel manual
- `.assets/SDD-Summary-Report.md` — how this spec set was used
- `GATE2_APPROVAL.txt`
- `SDLC_AUDIT_LOG.json`
- `SDLC_METRICS.json`

## Limits

- MySQL 8 is the only database. Redis, Neo4j, and a second engine are out.
- Compose is Kafka only.
- No Spring Security, OAuth, API keys, or HTTP 401/403.
- SAR text is a template. There is no external model call.
- Shadow model `framl-transformer-v5.0.0-rc2` is recorded and does not change the action.
- Stage 7 is open: `stage7_epoch_ms` is null, and Spring images have not been built.
