package com.ela.service;

import com.ela.model.LogEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class LogIngestionService {

    private static final Logger logger = LoggerFactory.getLogger(LogIngestionService.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final MetricsService metricsService;
    private final String topicName;

    public LogIngestionService(KafkaTemplate<String, Object> kafkaTemplate,
                               MetricsService metricsService,
                               @Value("${spring.kafka.topic.name}") String topicName) {
        this.kafkaTemplate = kafkaTemplate;
        this.metricsService = metricsService;
        this.topicName = topicName;
    }

    /**
     * Validates, enriches, and publishes a single log event.
     *
     * Validation and enrichment run synchronously so callers get immediate
     * feedback on malformed input (the controller maps that to 400). The
     * Kafka send itself is asynchronous — the producer buffers and retries
     * internally — and its outcome is recorded in metrics via whenComplete.
     */
    public void ingestLog(LogEvent logEvent) {
        validateLogEvent(logEvent);

        if (logEvent.getTimestamp() == null) {
            logEvent.setTimestamp(Instant.now());
        }

        if (logEvent.getSource() == null) {
            logEvent.setSource("unknown-service");
        }

        kafkaTemplate.send(topicName, logEvent)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        logger.error("Failed to send log event to Kafka topic {}", topicName, ex);
                        metricsService.incrementFailedCount();
                    } else {
                        metricsService.incrementIngestedCount();
                    }
                });
    }

    /**
     * Ingests a batch with per-record failure isolation: one malformed event
     * is rejected and counted, but cannot fail the remaining records.
     *
     * @return the number of events accepted for send
     */
    public int ingestBatch(Iterable<LogEvent> logEvents) {
        int accepted = 0;
        for (LogEvent logEvent : logEvents) {
            try {
                ingestLog(logEvent);
                accepted++;
            } catch (IllegalArgumentException e) {
                logger.warn("Rejected log event in batch: {}", e.getMessage());
                metricsService.incrementFailedCount();
            }
        }
        return accepted;
    }

    private void validateLogEvent(LogEvent logEvent) {
        if (logEvent == null) {
            throw new IllegalArgumentException("Log event cannot be null");
        }

        if (logEvent.getLevel() == null || logEvent.getLevel().trim().isEmpty()) {
            throw new IllegalArgumentException("Log level is required");
        }

        if (logEvent.getLogger() == null || logEvent.getLogger().trim().isEmpty()) {
            throw new IllegalArgumentException("Logger name is required");
        }

        if (logEvent.getMessage() == null || logEvent.getMessage().trim().isEmpty()) {
            throw new IllegalArgumentException("Log message is required");
        }

        if (!isValidLogLevel(logEvent.getLevel())) {
            throw new IllegalArgumentException("Invalid log level: " + logEvent.getLevel());
        }
    }

    private boolean isValidLogLevel(String level) {
        return level.matches("^(INFO|WARN|ERROR|DEBUG|TRACE|FATAL)$");
    }

    public MetricsService.IngestionStats getIngestionStats() {
        return metricsService.getStats();
    }
}
