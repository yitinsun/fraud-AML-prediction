# Technology stack (v1)

This is the only allowed toolchain. Versions match `.assets/SDD-Structure.txt`
section 2. Packages not listed here are high-impact.

The patch pin for Spring Boot is **3.3.5**, the parent used by the reference
URL-shortener app on this machine. Stay on the 3.3.x line.

## 1. Backend

- Java 21
- Spring Boot parent 3.3.5
- Maven 3.9+
- Module root: `backend/` (packaging `pom`, ten child modules)
- MySQL Connector/J from the Boot BOM
- H2, test scope only, MySQL compatibility mode
- JaCoCo 0.8.12, line ratio ≥ 0.80 per module, `mvn clean test`

Allowed starters and libraries, unversioned except where noted:

- `spring-boot-starter-web`
- `spring-boot-starter-validation`
- `spring-boot-starter-data-jpa`
- `spring-boot-starter-actuator` (health and info only)
- `spring-kafka` (Boot BOM)
- `com.mysql:mysql-connector-j` runtime
- `org.projectlombok:lombok` optional
- `spring-boot-starter-test` test
- `com.h2database:h2` test

No Spring Security, springdoc, Flyway, Liquibase, Resilience4j, or Redis client.

## 2. Jobs

- Flink 1.20.1 in `jobs/streaming-features`
- Spark 3.5.3 in `jobs/batch-graph`
- Kafka client libraries aligned to the 3.8 broker API
- MySQL JDBC driver for sinks

## 3. Platform images

- Host MySQL Server 8.0.27 on `localhost:3306`. Database `framl` is already
  created with `utf8mb4` / `utf8mb4_unicode_ci`. Do not add a MySQL container.
  Port 3306 is taken by that server.
- `apache/kafka:3.8.0` in KRaft mode, the only Compose service

## 4. Configuration

Every Spring module uses the same dev datasource. The lab default for
`DB_PASSWORD` is the reference machine default `Tiger`. Do not copy that
value into `SDLC_AUDIT_LOG.json`, `SDLC_METRICS.json`, or scenario Outputs.

```yaml
server:
  port: 8080
spring:
  datasource:
    url: jdbc:mysql://${DB_HOST:localhost}:3306/${DB_NAME:framl}?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&characterEncoding=UTF-8&connectionCollation=utf8mb4_unicode_ci
    username: ${DB_USER:root}
    password: ${DB_PASSWORD:Tiger}
    driver-class-name: com.mysql.cj.jdbc.Driver
  sql:
    init:
      mode: always
      schema-locations: classpath:db/schema.sql
  jpa:
    hibernate:
      ddl-auto: none
    properties:
      hibernate:
        dialect: org.hibernate.dialect.MySQLDialect
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP:localhost:9092}
```

Replace `server.port` with the module port from the control tree.
Test profile URL, and only the test profile:

`jdbc:h2:mem:framl;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE`

H2 user `sa`, empty password. Test profile sets
`spring.jpa.database-platform` to `org.hibernate.dialect.H2Dialect`.
`ddl-auto: none` in every profile. `spring.sql.init.continue-on-error` is
`false`. Prod profile sets `spring.sql.init.mode` to `never`.

`schema.sql` does not create the database. Every table is
`CREATE TABLE IF NOT EXISTS` with `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_unicode_ci`. Indexes live inside that statement.
`min_hops_to_sar_entity` is signed `TINYINT` so `-1` is legal.
Seed rows use `INSERT IGNORE`. The same statements run on MySQL 8.0.27 and
on H2 2.2.224 in MySQL mode.

## 5. Coordinates

`groupId` `com.yitinsun`, parent artifact `framl-platform`, base package
`com.yitinsun.framl`. Child artifactIds and table owners are
`IMPLEMENTATION_BINDINGS.md` sections 1 and 2. Do not pick other names.

## 6. Coding constraints

Same Lombok and record rules as `.cursor/rules/10-backend-java.mdc`.
Native SQL strings built by concatenation are banned.

## 7. Frontend

Node.js 24 and the React panel are `specs/frontend/TECH_STACK.md`.
They are not dependencies of any `pom.xml`.

## 8. Explicitly out of v1

Redis, Postgres, MongoDB, Neo4j, Elasticsearch, Cassandra, Iceberg,
ZooKeeper, an LLM client, ONNX, XGBoost, and LightGBM.
Also out: Spring Security, OAuth2, OIDC, mTLS, RBAC, API keys, WAF,
rate limits, secret managers, and SAR visibility separation.
The score contract still uses the version strings from the payment note.
The v1 champion is a pure Java weighted scorer whose coefficients live in
`model_version`.
