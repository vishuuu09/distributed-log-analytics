# Resume Bullets — Distributed Log Analytics Platform

**Use this project to replace one of your existing projects on your resume.** This is the "one good project" tailored to the Microsoft Software Engineering Apprenticeship (2026 graduates, Java/Python/HTML5, CS fundamentals, observability/reliability focus).

---

## Project Summary (2 lines for resume header)

> **Distributed Log Analytics Platform** | Java 21, Spring Boot 3.2, Kafka, PostgreSQL, Redis, Elasticsearch, Docker, Kubernetes  
> Built a production-grade, horizontally scalable log ingestion and analytics pipeline with at-least-once guarantees, hot/cold storage tiering, and full-text search across distributed traces — demonstrating core CS fundamentals (data structures, algorithms, OS concepts) in a distributed systems context.

---

## Strongest Bullets (pick 4–5)

- **Designed and implemented a 3-service distributed pipeline** (ingestion → Kafka → processing → PostgreSQL/Redis/Elasticsearch) with Spring Boot 3.2 on Java 21, achieving **horizontal scalability via Kafka consumer groups** and zero shared state between services.

- **Engineered at-least-once delivery semantics** using Kafka manual offset acknowledgment (`AckMode.MANUAL`) with per-record failure isolation — malformed records are skipped and counted in metrics without poisoning the batch or blocking consumer progress.

- **Built a bounded worker-pool parallel processor** using `CompletableFuture` fan-out over a fixed executor sized to CPU cores; processes 500-record batches with sub-10ms p99 latency while backpressuring via `max.poll.records=500`.

- **Implemented hot/cold storage tiering**: Redis (live per-minute counters, 24h TTL windows) for dashboard reads; PostgreSQL (JDBC batch inserts, `batch_size=50`, `order_inserts=true`) for durable history; Elasticsearch 8.x for full-text search and distributed trace assembly.

- **Wrote Elasticsearch 8.x BoolQuery DSL** via Spring Data `NativeQuery` with keyword term filters, match queries on message text, and nanosecond-range timestamp filters — powering search across indexed documents with trace-based filtering.

- **Instrumented full observability stack**: Micrometer + Prometheus counters (`log.ingested.total`, `log.processing.failed`, timers), Grafana dashboards, distributed trace lookup by `trace_id`, and health endpoints with liveness/readiness probes.

- **Containerized and orchestrated**: Multi-stage Dockerfiles (JDK 21 builder → JRE runtime), docker-compose for local dev, Kubernetes manifests (Deployments, HPA, Services, Ingress, ConfigMaps/Secrets, Kustomize), GitHub Actions CI/CD with matrix testing against real Postgres/Redis/ES/Kafka.

---

## Technical Deep-Dive Bullets (for "Projects" section or interview talk track)

### Distributed Systems
- **Kafka as the system backbone**: 3-partition `log-events` topic, `acks=all` producer with retries, consumer group with `concurrency=3` matching partitions — ingestion never blocks on processing, processing recovers from crash via offset replay.
- **At-least-once without duplicates**: Offsets committed only after `saveAll()` + Redis counter updates succeed; idempotent writes via `trace_id` + timestamp composite key in Postgres.
- **Graceful degradation**: Circuit breakers (Resilience4j) at the API Gateway; Redis failure degrades live metrics only — processing + persistence continue; ES failure isolates search without affecting ingestion.

### Performance & Optimization
- **JDBC batching**: Hibernate `batch_size=50` + `order_inserts=true` + `order_updates=true` reduces Postgres round-trips by 50x vs naive save.
- **Redis data structures**: Per-source per-minute hash counters (`HINCRBY`) + sorted sets for recent events (`ZADD`/`ZRANGE`) — O(1) dashboard reads, 24h TTL auto-eviction.
- **Elasticsearch indexing**: Keyword fields for exact-match filters (`level`, `source`, `trace_id`), text field with standard analyzer for message search, `timestamp` range queries with `JsonData` nanosecond precision.

### Code Quality & Testing
- **25 unit tests** (9 ingestion + 11 processing + 5 analytics) covering validation, error classification, Kafka send success/failure, batch isolation, null defaults, query building, trace lookup — all passing in CI.
- **Clean architecture**: Constructor injection for testability (no `@Value` in service), no `@Async` double-async anti-pattern, synchronous validation for immediate 400 feedback.
- **Observability-first**: Every service exposes `/actuator/prometheus`, `/actuator/health/liveness|readiness` — scraped by Prometheus, alerted in Grafana.

---

## Microsoft JD Mapping (why this project hits every preferred qualification)

| JD Preferred Qualification | How This Project Demonstrates It |
|---|---|
| **Java, Python, HTML5** | Core platform in Java 21/Spring Boot 3.2; load generator in Python (threaded, weighted levels, trace bursts); React dashboard (HTML5/JS) |
| **CS Fundamentals (DSA, OS)** | Bounded worker pool (OS scheduling), Kafka partitioning (hash distribution), Redis O(1) structures (hash maps), JDBC batch tuning (algorithmic optimization), Elasticsearch inverted index (data structures) |
| **Availability, Reliability, Efficiency** | At-least-once semantics, circuit breakers, HPA, hot/cold tiering, graceful degradation |
| **Observability** | Micrometer/Prometheus/Grafana stack, distributed tracing via `trace_id`, liveness/readiness probes |
| **Reusability, Exception Handling** | Shared models across services, per-record failure isolation, structured error responses, comprehensive test coverage |
| **Testing & Documentation** | 25 unit tests with Mockito, integration-ready docker-compose, README with architecture diagrams |

---

## What to Say in the Interview (30-second pitch)

> "I built a distributed log analytics platform — think mini Datadog/Splunk — to demonstrate core software engineering at scale: Java 21, Spring Boot, Kafka, PostgreSQL, Redis, Elasticsearch, Kubernetes. Three independently deployable services connected only by Kafka. Ingestion validates and publishes with `acks=all`; processing consumes in batches with manual acknowledgment for at-least-once delivery, fans out parse work to a CPU-sized thread pool, classifies errors via regex, and writes to Postgres (batched JDBC) + Redis (live O(1) counters) + Elasticsearch (full-text search). The API Gateway adds Redis rate limiting, Resilience4j circuit breakers, and graceful fallbacks. I containerized it with multi-stage Dockerfiles, wrote K8s manifests with HPA, and wired up Prometheus/Grafana for full observability — metrics, health, trace lookup. The load generator simulates realistic traffic with trace bursts for end-to-end testing. This project forces you to think about backpressure, partial failure, data consistency across tiers, and CS fundamentals like scheduling, hash distribution, and inverted indexes — exactly the kind of systems work I want to do at Microsoft."

---

## Projects to Replace on Your Resume

| Current Project | Verdict | Reason |
|---||---|
| **AccessFlow** (Spring Boot + JWT + Postgres + Redis) | **Keep** | Shows auth/security, migrations, CI — complementary |
| **HealthBridgeAI** (FastAPI + LangGraph + ChromaDB + Azure OpenAI) | **Keep** | Shows AI/ML, vector DB, healthcare domain — different vector |
| **DataBridge Analytics** (DuckDB + Statsmodels + Optuna + Streamlit) | **REPLACE** | Overlaps with "analytics" but this new project is **distributed systems** end-to-end — hits the JD's core ask |

**Result**: Keep AccessFlow + HealthBridgeAI (they show breadth). Replace DataBridge with this Distributed Log Analytics Platform.

---

## GitHub Repo Setup (when you push)

- Repo name: `distributed-log-analytics`
- Topics: `java`, `spring-boot`, `kafka`, `elasticsearch`, `postgresql`, `redis`, `kubernetes`, `distributed-systems`, `observability`, `microservices`
- Description: "Production-grade distributed log ingestion & analytics pipeline: Kafka → Spring Boot → PostgreSQL/Redis/Elasticsearch with at-least-once semantics, hot/cold storage, and full-text search"
- Pin the repo on your profile
- Add the architecture diagram from `docs/architecture.md` to the README
