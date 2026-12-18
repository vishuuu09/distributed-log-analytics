# 🚀 Distributed Log Analytics Platform

A production-ready distributed system for real-time log aggregation, processing, and analytics. Built with microservices architecture, demonstrating scalable data processing at enterprise scale.

## 🎯 Overview

This platform processes high-volume log data from multiple sources in real-time, providing:
- **Real-time log ingestion** with Kafka streaming
- **Distributed processing** with Spring Batch and Reactive programming
- **Elastic search capabilities** with custom indexing
- **Real-time dashboards** with WebSocket updates
- **Horizontal scalability** with Docker/Kubernetes

## 🏗️ Architecture

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Log Producers │───▶│     Kafka       │───▶│  Log Consumers  │
│ (Apps/Services) │    │   (Cluster)     │    │  (Processors)   │
└─────────────────┘    └─────────────────┘    └─────────────────┘
                                │
                                ▼
                    ┌─────────────────┐
                    │   Redis Cache   │
                    │   (Hot Data)    │
                    └─────────────────┘
                                │
                                ▼
                    ┌─────────────────┐    ┌─────────────────┐
                    │ PostgreSQL      │    │ Elasticsearch   │
                    │ (Cold Storage)  │    │ (Search Index)  │
                    └─────────────────┘    └─────────────────┘
                                │
                                ▼
                    ┌─────────────────┐
                    │  Web Dashboard  │
                    │ (React + WS)    │
                    └─────────────────┘
```

## ✨ Key Features

| Component | Technology | Purpose |
|-----------|------------|---------|
| **Log Ingestion** | Spring Boot + Kafka | Real-time log streaming from multiple sources |
| **Log Processing** | Spring Batch + Reactive | Distributed log parsing and enrichment |
| **Storage Layer** | PostgreSQL + Redis | Hot/cold data separation |
| **Search Engine** | Elasticsearch | Fast log search and analytics |
| **API Gateway** | Spring Cloud Gateway | Centralized routing and load balancing |
| **Monitoring** | Prometheus + Grafana | System metrics and health monitoring |
| **Orchestration** | Docker + Kubernetes | Container deployment and scaling |

## 🚀 Quick Start

### Prerequisites
- Java 21+
- Docker & Docker Compose
- Maven 3.8+
- Node.js 18+ (for frontend)

### 1. Start Infrastructure
```bash
docker-compose up -d
```

### 2. Build and Start Services
```bash
# Build all services
mvn clean package

# Start individual services
java -jar log-ingestion-service/target/log-ingestion-service-0.0.1-SNAPSHOT.jar
java -jar log-processing-service/target/log-processing-service-0.0.1-SNAPSHOT.jar
java -jar analytics-service/target/analytics-service-0.0.1-SNAPSHOT.jar
```

### 3. Access Dashboard
```
http://localhost:3000
```

## 📁 Project Structure

```
distributed-log-analytics/
├── log-ingestion-service/     # Kafka producer - receives logs
│   ├── src/main/java/com/ela/
│   │   ├── controller/        # REST endpoints
│   │   ├── service/          # Log ingestion logic
│   │   ├── config/           # Kafka configuration
│   │   └── model/            # Log event models
│   └── pom.xml
├── log-processing-service/   # Kafka consumer - processes logs
│   ├── src/main/java/com/ela/
│   │   ├── service/          # Log processing pipeline
│   │   ├── worker/           # Batch processing
│   │   └── repository/      # Data access
│   └── pom.xml
├── analytics-service/        # Query and analytics
│   ├── src/main/java/com/ela/
│   │   ├── controller/        # Analytics API
│   │   ├── service/          # Search and aggregation
│   │   └── repository/      # Elasticsearch integration
│   └── pom.xml
├── api-gateway/              # Spring Cloud Gateway
├── dashboard/                # React frontend
├── docker-compose.yml        # Local development
├── k8s/                     # Kubernetes manifests
└── docs/                    # Documentation
```

## 🔧 Tech Stack

- **Backend**: Java 21, Spring Boot 3.2, Spring Cloud
- **Message Queue**: Apache Kafka (cluster)
- **Database**: PostgreSQL (primary), Redis (cache)
- **Search**: Elasticsearch 8.x
- **Frontend**: React 18, TypeScript, WebSocket
- **Monitoring**: Prometheus, Grafana
- **Orchestration**: Docker, Kubernetes
- **Build**: Maven 3.8+

## 📊 Metrics & Monitoring

- **Log ingestion rate**: logs/second
- **Processing latency**: p50, p95, p99
- **System throughput**: messages/minute
- **Error rates**: by service and source
- **Resource utilization**: CPU, memory, disk

## 🧪 Testing

```bash
# Run all tests
mvn test

# Integration tests
mvn verify

# Load testing with JMeter
./scripts/load-test.sh
```

## 🚀 Deployment

### Kubernetes Deployment
```bash
kubectl apply -f k8s/
```

### Production Considerations
- Auto-scaling based on queue depth
- Circuit breakers for service resilience
- Data partitioning for horizontal scaling
- Multi-region deployment support

---

🤖 Generated with [Claude Code](https://claude.com/claude-code)