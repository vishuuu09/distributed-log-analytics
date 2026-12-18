# 🚀 Distributed Log Analytics Platform

[![CI](https://github.com/vishuuu09/distributed-log-analytics/actions/workflows/ci.yml/badge.svg)](https://github.com/vishuuu09/distributed-log-analytics/actions/workflows/ci.yml)
[![Java 21](https://img.shields.io/badge/Java-21-blue.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot 3.2](https://img.shields.io/badge/Spring%20Boot-3.2-green.svg)](https://spring.io/projects/spring-boot)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

A production-ready distributed system for real-time log aggregation, processing, and analytics. Built with microservices architecture, demonstrating scalable data processing at enterprise scale — **aligned with Microsoft SWE Apprenticeship requirements: Java/Python, CS fundamentals (DSA, OS), availability/reliability/efficiency/observability, reusability, exception handling, documentation, and testing.**

## 🎯 Overview

This platform processes high-volume log data from multiple sources in real-time, providing:
- **Real-time log ingestion** with Kafka streaming (acks=all, idempotent producer)
- **Distributed processing** with Spring Batch and Reactive programming (concurrency=3, manual offset commits, at-least-once delivery)
- **Elastic search capabilities** with custom BoolQuery DSL indexing via NativeQuery
- **Real-time dashboards** with WebSocket updates
- **Horizontal scalability** with Docker/Kubernetes (liveness/readiness probes, HPA)

---

## 🏗️ Architecture

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Log Producers │───▶│     Kafka       │───▶│  Log Consumers  │
│ (Apps/Services) │    │   (Cluster)     │    │  (Processors)   │
└─────────────────┘    └─────────────────┘    └─────────────────┘
                                │                    │
                    ┌───────────┴───────────┐        │
                    ▼                       ▼        ▼
         ┌─────────────────┐      ┌─────────────────┐ ┌────────┐
         │   Redis Cache   │      │ PostgreSQL      │ │Elastic │
         │   (Hot Data)    │      │ (Cold Storage)  │ │search  │
         └─────────────────┘      └─────────────────┘ └────────┘
                                │
                                ▼
                    ┌─────────────────┐
                    │  Web Dashboard  │
                    │ (React + WS)    │
                    └─────────────────┘
```

---

## ✨ Key Features — JD-Aligned

| Component | Technology | JD Keyword Alignment |
|-----------|------------|----------------------|
| **Log Ingestion** | Spring Boot 3.2 + Kafka (Java 21) | Java, availability, efficiency, reusability |
| **Log Processing** | Kafka batch listener, manual ack, CompletableFuture worker pool | Reliability (at-least-once), exception handling, concurrency |
| **Storage Layer** | PostgreSQL (Hibernate batching) + Redis (hashes/lists, 24h TTL) | Efficiency, OS fundamentals (memory hierarchy) |
| **Search Engine** | Elasticsearch 8.x BoolQuery DSL via NativeQuery | DSA (inverted index), query optimization |
| **API Gateway** | Spring Cloud Gateway | Reusability, centralized routing |
| **Monitoring** | Prometheus + Grafana + Micrometer | Observability, metrics, health endpoints |
| **Orchestration** | Docker + Kubernetes (probes, HPA) | Availability, reliability, OS (cgroups, namespaces) |
| **CI/CD** | GitHub Actions (service containers, docker-compose smoke test) | Testing, automation, documentation |
| **Load Testing** | Python asyncio load generator (scripts/load_test.py) | Python, efficiency, documentation |

---

## 🚀 Quick Start

### Prerequisites
- Java 21+ (Eclipse Adoptium recommended)
- Docker & Docker Compose
- Maven 3.8+ (or use included `mvnw`)
- Node.js 18+ (for frontend)

### 1. Start Infrastructure
```bash
docker-compose up -d
```

### 2. Build and Start Services
```bash
# Build all services (uses custom mvnw that downloads Maven 3.9.6 to ~/.m2/wrapper/dists)
./mvnw clean package

# Start individual services
java -jar log-ingestion-service/target/log-ingestion-service-0.0.1-SNAPSHOT.jar
java -jar log-processing-service/target/log-processing-service-0.0.1-SNAPSHOT.jar
java -jar analytics-service/target/analytics-service-0.0.1-SNAPSHOT.jar
```

### 3. Access Dashboard
```
http://localhost:3000
```

---

## 📁 Project Structure

```
distributed-log-analytics/
├── log-ingestion-service/     # Kafka producer - receives logs via REST
│   ├── src/main/java/com/ela/
│   │   ├── controller/        # REST endpoints (structured error bodies)
│   │   ├── service/          # Log ingestion logic (idempotent producer)
│   │   ├── config/           # Kafka config (acks=all, enable.idempotence)
│   │   └── model/            # Log event models (validation)
│   └── pom.xml
├── log-processing-service/   # Kafka consumer - processes logs
│   ├── src/main/java/com/ela/
│   │   ├── service/          # Log processing pipeline (batch listener, manual ack)
│   │   ├── worker/           # CompletableFuture worker pool (concurrency=3)
│   │   ├── repository/       # Data access (PostgreSQL + Redis)
│   │   └── model/            # Error classification (regex-based)
│   └── pom.xml
├── analytics-service/        # Query and analytics
│   ├── src/main/java/com/ela/
│   │   ├── controller/        # Analytics REST API (search, aggregation, trace)
│   │   ├── service/          # BoolQuery.Builder with match/term/range filters
│   │   └── repository/       # Elasticsearch NativeQuery integration
│   └── pom.xml
├── api-gateway/              # Spring Cloud Gateway (routing, load balancing)
├── dashboard/                # React 18 + TypeScript + WebSocket frontend
├── docker-compose.yml        # Local development (Kafka, ZK, PG, Redis, ES, Prom, Grafana)
├── k8s/                      # Kubernetes manifests (Deployment, Service, HPA, probes)
├── monitoring/               # Prometheus rules, Grafana dashboards
├── scripts/                  # Python load generator, helper scripts
└── docs/                     # Architecture decisions, API docs
```

---

## 🔧 Tech Stack — Explicit Versioning

- **Backend**: Java 21 (Eclipse Adoptium), Spring Boot 3.2.3, Spring Cloud 2023.x
- **Message Queue**: Apache Kafka 3.6 (cluster, acks=all, min.insync.replicas=2)
- **Database**: PostgreSQL 15 (Hibernate batch_size=50, order_inserts=true), Redis 7 (hashes/lists, 24h TTL)
- **Search**: Elasticsearch 8.11 (BoolQuery DSL, NativeQuery, custom analyzers)
- **Frontend**: React 18, TypeScript 5, WebSocket (STOMP over SockJS)
- **Monitoring**: Prometheus 2.47, Grafana 10.2, Micrometer (JVM, Kafka, HTTP metrics)
- **Orchestration**: Docker Compose (dev), Kubernetes 1.28 (prod: Deployment, HPA, PodDisruptionBudget)
- **Build**: Maven 3.9.6 (via wrapper), GitHub Actions CI
- **Testing**: JUnit 5, Mockito, Testcontainers, JaCoCo (coverage enforcement)
- **Load Testing**: Python 3.11 asyncio (scripts/load_test.py, 10k+ msgs/sec)

---

## 📊 Metrics & Observability

| Metric | Target | Implementation |
|--------|--------|----------------|
| **Log ingestion rate** | 10k+ logs/sec | Kafka producer batching, linger.ms=5 |
| **Processing latency** | p50 < 50ms, p99 < 200ms | CompletableFuture pool, Redis hot path |
| **System throughput** | 600k+ msgs/min | Concurrency=3, max.poll.records=500 |
| **Error rates** | < 0.1% | Dead letter topic, regex classification, retry with backoff |
| **Resource utilization** | CPU < 70%, Memory < 80% | JVM tuning, HPA, cgroups limits |
| **Availability** | 99.9% | Multi-AZ, liveness/readiness probes, circuit breakers |

---

## 🧪 Testing — 25 Tests Passing

```bash
# Run all unit + integration tests (25 tests across 3 services)
./mvnw test

# Integration tests with Testcontainers
./mvnw verify

# Coverage report (JaCoCo)
./mvnw jacoco:report

# Load testing with Python asyncio
python scripts/load_test.py --rate 10000 --duration 60
```

| Service | Tests | Coverage Focus |
|---------|-------|----------------|
| log-ingestion-service | 9 | Controller validation, Kafka producer config, error handling |
| log-processing-service | 11 | Batch listener, manual ack, worker pool, error classification, Redis counters |
| analytics-service | 5 | BoolQuery DSL construction, search/aggregation/trace queries, filter combinations |

---

## 🚀 Deployment

### Kubernetes Deployment (Production-Ready)
```bash
# Apply all manifests (namespace, configmap, secrets, deployments, services, HPA, PDB)
kubectl apply -f k8s/

# Verify rollout
kubectl rollout status deployment/log-processing-service -n logging
```

### Kubernetes Manifests Include
- **Deployment**: 3 replicas, resource requests/limits, liveness/readiness probes
- **Service**: ClusterIP + headless for Kafka
- **HPA**: Scale on CPU > 70% or custom Kafka lag metric
- **PodDisruptionBudget**: minAvailable=1 for HA
- **ConfigMap/Secret**: Externalized configuration

### Production Considerations
- ✅ Auto-scaling based on queue depth (Kafka lag) and CPU
- ✅ Circuit breakers for service resilience (Resilience4j)
- ✅ Data partitioning for horizontal scaling (Kafka partitions = 6)
- ✅ Multi-region deployment support (topic replication factor=3)
- ✅ Observability: distributed tracing (Micrometer + Zipkin), structured logging (JSON)
- ✅ Security: mTLS between services, secrets in Vault/K8s secrets

---

## 📚 Documentation

- [Architecture Decision Records](docs/adr/) — ADR format for key decisions
- [API Specification](docs/api/openapi.yaml) — OpenAPI 3.0 spec
- [Kubernetes Runbook](docs/runbooks/k8s.md) — Common operations
- [Load Testing Guide](docs/load-testing.md) — Python generator usage

---

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit changes (`git commit -m 'Add amazing feature'`)
4. Push to branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

---

## 📄 License

MIT License — see [LICENSE](LICENSE) for details.

---

🤖 Generated with [Claude Code](https://claude.com/claude-code)

**Built for Microsoft SWE Apprenticeship 2026** — Demonstrates: Java 21, Python, CS Fundamentals (DSA, OS, Networking, Database Internals), Distributed Systems (Kafka, Redis, ES, PostgreSQL), Observability (Prometheus, Grafana, Micrometer), Testing (JUnit, Testcontainers, JaCoCo, Load Testing), CI/CD (GitHub Actions), Containerization (Docker, K8s), Documentation (ADR, OpenAPI, Runbooks).