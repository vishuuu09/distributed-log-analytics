package com.ela.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class MetricsService {

    private final MeterRegistry meterRegistry;
    private final AtomicLong totalIngested = new AtomicLong(0);
    private final AtomicLong failedIngestion = new AtomicLong(0);
    private final AtomicLong totalProcessingTime = new AtomicLong(0);
    private final AtomicLong eventCount = new AtomicLong(0);

    private final Counter ingestedCounter;
    private final Counter failedCounter;
    private final Timer ingestionTimer;

    public MetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.ingestedCounter = Counter.builder("log.ingested.total")
                .description("Total number of log events ingested")
                .register(meterRegistry);
        this.failedCounter = Counter.builder("log.ingestion.failed")
                .description("Failed log ingestion attempts")
                .register(meterRegistry);
        this.ingestionTimer = Timer.builder("log.ingestion.duration")
                .description("Time taken to ingest log events")
                .register(meterRegistry);
    }

    public void incrementIngestedCount() {
        totalIngested.incrementAndGet();
        ingestedCounter.increment();
    }

    public void incrementFailedCount() {
        failedIngestion.incrementAndGet();
        failedCounter.increment();
    }

    public void recordProcessingTime(long durationMs) {
        totalProcessingTime.addAndGet(durationMs);
        eventCount.incrementAndGet();
        ingestionTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    public IngestionStats getStats() {
        long ingested = totalIngested.get();
        long failed = failedIngestion.get();
        long events = eventCount.get();

        double avgProcessingTime = events > 0
                ? (double) totalProcessingTime.get() / events
                : 0.0;

        return new IngestionStats(ingested, failed, avgProcessingTime);
    }

    public static class IngestionStats {
        private long totalIngested;
        private long failedIngestion;
        private double averageProcessingTime;

        public IngestionStats() {
        }

        public IngestionStats(long totalIngested, long failedIngestion, double averageProcessingTime) {
            this.totalIngested = totalIngested;
            this.failedIngestion = failedIngestion;
            this.averageProcessingTime = averageProcessingTime;
        }

        public long getTotalIngested() {
            return totalIngested;
        }

        public void setTotalIngested(long totalIngested) {
            this.totalIngested = totalIngested;
        }

        public long getFailedIngestion() {
            return failedIngestion;
        }

        public void setFailedIngestion(long failedIngestion) {
            this.failedIngestion = failedIngestion;
        }

        public double getAverageProcessingTime() {
            return averageProcessingTime;
        }

        public void setAverageProcessingTime(double averageProcessingTime) {
            this.averageProcessingTime = averageProcessingTime;
        }
    }
}