#!/bin/sh
# ----------------------------------------------------------------------------
# Demo script: end-to-end walkthrough of the Distributed Log Analytics Platform
#
# Prerequisites:
#   1. Infrastructure running:   docker-compose up -d
#   2. Services running:
#        log-ingestion-service   (port 8081)
#        log-processing-service  (port 8082)
#        analytics-service       (port 8083)
#   3. JDK 21 active (JAVA_HOME set)
# ----------------------------------------------------------------------------

set -e

INGESTION_URL=${INGESTION_URL:-http://localhost:8081/api/v1/logs}
PROCESSING_URL=${PROCESSING_URL:-http://localhost:8082/api/v1/processing}
ANALYTICS_URL=${ANALYTICS_URL:-http://localhost:8083/api/v1/search}

step() {
    echo ""
    echo "=============================================================="
    echo "  $1"
    echo "=============================================================="
    echo ""
}

step "1. Health check - all services"
curl -s "$INGESTION_URL/health"; echo ""
curl -s "http://localhost:8082/actuator/health" | head -c 200; echo ""
curl -s "http://localhost:8083/actuator/health" | head -c 200; echo ""

step "2. Generate load - 100 events/sec for 30 seconds"
python scripts/load-generator.py --rate 100 --duration 30 --workers 4

step "3. Query recent logs (processing service, PostgreSQL store)"
curl -s "$PROCESSING_URL/logs?limit=5" | python -m json.tool | head -40

step "4. Error summary (last 24h)"
curl -s "$PROCESSING_URL/errors/summary?hours=24" | python -m json.tool

step "5. Per-source throughput summary"
curl -s "$PROCESSING_URL/sources/summary?hours=24" | python -m json.tool

step "6. Full-text search (analytics service, Elasticsearch)"
curl -s "$ANALYTICS_URL?q=NullPointerException&size=3" | python -m json.tool | head -50

step "7. Filter by level=ERROR"
curl -s "$ANALYTICS_URL?level=ERROR&size=3" | python -m json.tool | head -50

step "8. Distributed trace lookup (all logs sharing a trace_id)"
TRACE_ID=$(curl -s "$ANALYTICS_URL?size=1" | python -c "import sys,json; d=json.load(sys.stdin); print(d['results'][0]['traceId'] if d['results'] else '')")
if [ -n "$TRACE_ID" ]; then
    echo "Trace: $TRACE_ID"
    curl -s "$ANALYTICS_URL/trace/$TRACE_ID" | python -m json.tool | head -40
else
    echo "No logs indexed yet"
fi

step "9. Prometheus metrics sample (ingestion counters)"
curl -s "http://localhost:8081/actuator/prometheus" | grep -E "^log_" | head -10

step "Demo complete. Open Grafana at http://localhost:3001 (admin/admin) for dashboards."
