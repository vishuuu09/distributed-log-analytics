# Architecture — Distributed Log Analytics Platform

## System Context

Three independently deployable Spring Boot services communicate only through
Kafka and shared datastores. No direct service-to-service HTTP calls —
a consumer outage never blocks ingestion, and each service scales on its own axis.

```
                        ┌──────────────────────────┐
   REST POST /logs ───▶ │  log-ingestion-service   │
                        │  :8081                   │
                        │  · validation            │
                        │  · enrichment            │
                        │  · Kafka producer        │
                        └───────────┬──────────────┘
                                    │  produce (acks=all)
                                    ▼
                        ┌──────────────────────────┐
                        │     Kafka topic          │
                        │  log-events (3 parts)    │
                        └───────────┬──────────────┘
                                    │  consume (batch, manual ack)
                                    ▼
                        ┌──────────────────────────┐
                        │ log-processing-service   │
                        │  :8082                   │
                        │  · parallel parse/enrich │
                        │  · error classification  │
                        │  · JDBC batching         │
                        └────┬────────────┬────────┘
                             │            │
              persist        │            │  live counters / TTL windows
                             ▼            ▼
                   ┌──────────────┐  ┌──────────────┐
                   │  PostgreSQL  │  │    Redis     │
                   │ (cold store) │  │  (hot data)  │
                   └──────────────┘  └──────────────┘

                        ┌──────────────────────────┐
   GET /api/v1/search ─▶│   analytics-service      │
                        │  :8083                   │
                        │  · boolean + range DSL   │
                        │  · trace assembly        │
                        └───────────┬──────────────┘
                                    │  index / query
                                    ▼
                        ┌──────────────────────────┐
                        │      Elasticsearch       │
                        └──────────────────────────┘

   Prometheus scrapes /actuator/prometheus on all three services.
   Grafana reads Prometheus.
```

## Design Decisions

### 1. Kafka as the only transport between ingestion and processing
Ingestion and processing fail independently. If processing is down, logs
buffer in Kafka (hours of headroom) and drain on recovery — ingestion never
sees an error. Partition key = none (round-robin), so partitions fill evenly;
ordering is only assumed within a trace, and trace assembly re-sorts by timestamp.

### 2. At-least-once delivery with manual offset commit
The processing listener commits offsets only after a batch is persisted.
A crash mid-batch re-delivers that batch — no silent log loss. Records that
fail parsing are skipped individually (counted in `log.processing.failed`)
so one malformed record cannot poison a batch or wedge the consumer.

### 3. Bounded worker pool inside the consumer
Each Kafka batch is fanned out to `CompletableFuture`s over a fixed pool sized
to CPU cores. Parsing and error classification are CPU-bound; the pool keeps
the consumer from spawning unbounded threads under load while still using
every core. `MAX_POLL_RECORDS=500` keeps a batch's memory footprint predictable.

### 4. Hot/cold storage split
- **PostgreSQL** holds the full history (indexed on timestamp, level, source, trace_id)
  for queries older than minutes.
- **Redis** holds live per-minute counters and per-source error tallies with a 24h TTL
  — dashboard reads hit Redis, never scan Postgres.
This is the standard "write once, aggregate hot" pattern used by log platforms.

### 5. Elasticsearch for search, Postgres for truth
Search (full-text, level/source filters, time ranges, trace lookup) is served
from the ES index. Postgres remains the system of record. Re-indexing ES from
Postgres is always possible — the search layer is disposable.

### 6. Metrics, not logs, for self-observability
Each service exposes Micrometer counters (`log.ingested.total`,
`log.processing.failed`, timers for ingestion/processing duration) in
Prometheus format. The platform watches itself with the same machinery it
provides.

## Scaling Path (what changes at 10x, 100x)

| Bottleneck | Change | Code impact |
|---|---|---|
| Ingestion throughput | More ingestion replicas behind LB | None (stateless) |
| Kafka backpressure | More partitions, more consumer instances | `concurrency` + partition count |
| Processing CPU | Scale processing replicas in the same group | None (group rebalance) |
| Postgres write I/O | Time-partition tables + monthly archival | Repository queries |
| ES index size | ILM: rollover 30d indexes, shrink replicas | Index template |
| Cross-region | Kafka MirrorMaker 2, per-region stacks | Deployment only |

No design element assumes a single box: every service is stateless, all state
lives in Kafka/Postgres/Redis/ES, and all coordination is via consumer groups.

## Failure Modes & Behavior

| Failure | Behavior |
|---|---|
| Kafka broker down | Ingestion returns 202 but buffers in producer; retries 3x; producer buffer absorbs burst |
| Processing service crash | Offsets uncommitted → batch redelivered on restart (at-least-once) |
| Malformed log record | Skipped, counted in `log.processing.failed`, batch continues |
| Postgres down | Batch not persisted → offset not committed → redelivery after recovery |
| Redis down | Live metrics degrade; processing + persistence unaffected (best-effort update) |
| ES down | Search unavailable; ingestion/processing unaffected; re-index from Postgres |
