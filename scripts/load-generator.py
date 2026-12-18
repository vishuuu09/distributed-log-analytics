#!/usr/bin/env python3
"""
Load generator for the Distributed Log Analytics Platform.

Generates realistic log traffic (including deliberate errors and traces) and
POSTs it to the ingestion service. Useful for demonstrating throughput,
latency, and error-rate dashboards during a demo or load test.

Usage:
    python scripts/load-generator.py --rate 200 --duration 60 --url http://localhost:8081/api/v1/logs
"""

import argparse
import json
import random
import string
import threading
import time
import urllib.request
from datetime import datetime, timezone

LEVELS = ["INFO", "INFO", "INFO", "WARN", "ERROR", "DEBUG"]  # weighted
SERVICES = ["checkout-service", "payment-service", "user-service", "search-service", "inventory-service"]

ERROR_MESSAGES = [
    "NullPointerException at OrderMapper.map(OrderMapper.java:42)",
    "SQLException: connection timeout after 30s to db-primary",
    "TimeoutException waiting for payment-gateway response",
    "HTTP 502 from downstream inventory API",
    "OutOfMemoryError: Java heap space in worker-3",
    "IllegalArgumentException: invalid currency code XYZ",
]

INFO_MESSAGES = [
    "Order {oid} created for user {uid}",
    "Payment authorized for order {oid} amount {amt}",
    "Inventory reserved for SKU {sku}",
    "Search query executed in {ms} ms",
    "User {uid} session refreshed",
    "Cache miss for key user:{uid}, fetched from primary",
]

WARN_MESSAGES = [
    "Slow query detected: 1250 ms on orders table",
    "Retrying downstream call attempt {n} of 3",
    "Circuit breaker half-open for payment-gateway",
    "Connection pool usage at 85%",
]


def rand_trace_id():
    return "".join(random.choices(string.hexdigits.lower(), k=32))


def make_event(base_ts, trace_id=None):
    level = random.choice(LEVELS)
    source = random.choice(SERVICES)
    trace = trace_id or rand_trace_id()

    if level == "ERROR":
        message = random.choice(ERROR_MESSAGES)
    elif level == "WARN":
        message = random.choice(WARN_MESSAGES).format(n=random.randint(1, 3))
    else:
        message = random.choice(INFO_MESSAGES).format(
            oid=random.randint(100000, 999999),
            uid=random.randint(1, 10000),
            sku=random.randint(10000, 99999),
            amt=round(random.uniform(5, 500), 2),
            ms=random.randint(5, 900),
        )

    event = {
        "timestamp": datetime.fromtimestamp(base_ts, tz=timezone.utc).isoformat().replace("+00:00", "Z"),
        "level": level,
        "logger": f"com.acme.{source}.Controller",
        "message": message,
        "source": source,
        "trace_id": trace,
        "span_id": "".join(random.choices(string.hexdigits.lower(), k=16)),
        "user_id": str(random.randint(1, 10000)),
        "session_id": "".join(random.choices(string.ascii_lowercase + string.digits, k=24)),
        "metadata": {"region": random.choice(["us-east-1", "eu-west-1", "ap-south-1"])},
        "tags": {"env": "demo"},
    }
    return event


def worker(url, rate_per_sec, duration_s, stop_event, stats):
    interval = 1.0 / max(rate_per_sec, 1)
    end_at = time.time() + duration_s

    while time.time() < end_at and not stop_event.is_set():
        # Occasionally send a trace burst (multi-log distributed trace)
        if random.random() < 0.02:
            trace_id = rand_trace_id()
            events = [make_event(time.time(), trace_id) for _ in range(random.randint(3, 8))]
            payload = json.dumps(events).encode("utf-8")
            req = urllib.request.Request(
                url + "/batch", data=payload, headers={"Content-Type": "application/json"}
            )
        else:
            event = make_event(time.time())
            payload = json.dumps(event).encode("utf-8")
            req = urllib.request.Request(url, data=payload, headers={"Content-Type": "application/json"})

        try:
            with urllib.request.urlopen(req, timeout=5) as resp:
                stats["ok"] += 1
        except Exception as e:
            stats["fail"] += 1
            stats["last_error"] = str(e)

        time.sleep(interval)


def main():
    parser = argparse.ArgumentParser(description="Log load generator")
    parser.add_argument("--url", default="http://localhost:8081/api/v1/logs")
    parser.add_argument("--rate", type=int, default=100, help="events per second total")
    parser.add_argument("--duration", type=int, default=60, help="seconds to run")
    parser.add_argument("--workers", type=int, default=4)
    args = parser.parse_args()

    per_worker = max(args.rate // args.workers, 1)
    stop_event = threading.Event()
    stats = {"ok": 0, "fail": 0, "last_error": None}
    lock = threading.Lock()

    threads = []
    for i in range(args.workers):
        t = threading.Thread(
            target=worker_safe,
            args=(args.url, per_worker, args.duration, stop_event, stats, lock),
            daemon=True,
        )
        t.start()
        threads.append(t)

    print(f"Generating ~{args.rate} events/sec across {args.workers} workers for {args.duration}s -> {args.url}")

    try:
        for t in threads:
            t.join()
    except KeyboardInterrupt:
        stop_event.set()

    print(f"Done. accepted={stats['ok']} failed={stats['fail']}")
    if stats["last_error"]:
        print(f"last error: {stats['last_error']}")


def worker_safe(url, rate, duration, stop_event, stats, lock):
    local = {"ok": 0, "fail": 0, "last_error": None}
    try:
        worker(url, rate, duration, stop_event, local)
    finally:
        with lock:
            stats["ok"] += local["ok"]
            stats["fail"] += local["fail"]
            if local["last_error"]:
                stats["last_error"] = local["last_error"]


if __name__ == "__main__":
    main()