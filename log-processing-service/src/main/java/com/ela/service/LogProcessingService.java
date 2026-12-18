package com.ela.service;

import com.ela.model.ProcessedLogEvent;
import com.ela.repository.ProcessedLogRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.regex.Pattern;

@Service
public class LogProcessingService {

    private static final Logger logger = LoggerFactory.getLogger(LogProcessingService.class);

    private final ProcessedLogRepository repository;
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    @Value("${spring.kafka.topic.name}")
    private String topicName;

    private final ExecutorService workerPool;
    private final Counter processedCounter;
    private final Counter failedCounter;
    private final Timer processingTimer;

    // Pattern for extracting error types from stack traces / messages
    private static final Pattern ERROR_PATTERN = Pattern.compile(
            "(NullPointerException|IllegalArgumentException|IllegalStateException|"
                    + "RuntimeException|OutOfMemoryError|SQLException|TimeoutException|"
                    + "ConnectionException|HTTP\\s\\d{3})");

    // Redis keys
    private static final String METRICS_KEY_PREFIX = "logmetrics:";
    private static final Duration METRICS_TTL = Duration.ofHours(24);

    @Autowired
    public LogProcessingService(ProcessedLogRepository repository,
                                RedisTemplate<String, Object> redisTemplate,
                                ObjectMapper objectMapper,
                                MeterRegistry registry) {
        this.repository = repository;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.meterRegistry = registry;

        this.workerPool = Executors.newFixedThreadPool(
                Runtime.getRuntime().availableProcessors());

        this.processedCounter = Counter.builder("log.processed.total")
                .description("Total processed log events")
                .register(registry);
        this.failedCounter = Counter.builder("log.processing.failed")
                .description("Failed log processing attempts")
                .register(registry);
        this.processingTimer = Timer.builder("log.processing.duration")
                .description("Log processing duration")
                .register(registry);
    }

    /**
     * Kafka batch listener - consumes log events in batches for efficiency.
     * Manual acknowledgment ensures at-least-once delivery.
     */
    @KafkaListener(
            topics = "${spring.kafka.topic.name}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "batchFactory",
            concurrency = "3"
    )
    public void consumeBatch(List<String> messages, Acknowledgment ack) {
        Instant start = Instant.now();
        List<ProcessedLogEvent> toSave = new ArrayList<>(messages.size());

        try {
            // Fan out parse/enrich work across the worker pool
            List<CompletableFuture<ProcessedLogEvent>> futures = new ArrayList<>(messages.size());
            for (String message : messages) {
                futures.add(CompletableFuture.supplyAsync(() -> processOne(message), workerPool));
            }

            // Collect results, isolating failures per record
            for (int i = 0; i < futures.size(); i++) {
                try {
                    ProcessedLogEvent event = futures.get(i).join();
                    if (event != null) {
                        toSave.add(event);
                    }
                } catch (CompletionException e) {
                    failedCounter.increment();
                    logger.warn("Skipping malformed record {}: {}", i, e.getCause().getMessage());
                }
            }

            saveBatch(toSave);
            updateLiveMetrics(toSave);

            ack.acknowledge();

            processingTimer.record(Duration.between(start, Instant.now()));
            processedCounter.increment(toSave.size());

            logger.info("Processed batch of {} records ({} saved, {} skipped) in {} ms",
                    messages.size(), toSave.size(), messages.size() - toSave.size(),
                    Duration.between(start, Instant.now()).toMillis());
        } catch (Exception e) {
            failedCounter.increment();
            logger.error("Batch processing failed, not acknowledging offset", e);
            // Not acknowledging means the batch will be redelivered (at-least-once)
        }
    }

    private ProcessedLogEvent processOne(String message) {
        try {
            JsonNode node = objectMapper.readTree(message);

            ProcessedLogEvent event = new ProcessedLogEvent();
            event.setTimestamp(Instant.parse(node.path("timestamp").asText(Instant.now().toString())));
            event.setLevel(node.path("level").asText("INFO"));
            event.setLogger(node.path("logger").asText(""));
            event.setMessage(node.path("message").asText(""));
            event.setSource(node.path("source").asText("unknown"));
            event.setTraceId(node.path("trace_id").asText(null));
            event.setSpanId(node.path("span_id").asText(null));
            event.setUserId(node.path("user_id").asText(null));
            event.setSessionId(node.path("session_id").asText(null));
            event.setProcessedAt(Instant.now());

            // Enrichment: classify ERROR logs by type
            if ("ERROR".equalsIgnoreCase(event.getLevel()) || "FATAL".equalsIgnoreCase(event.getLevel())) {
                event.setErrorType(classifyError(event.getMessage()));
            }

            return event;
        } catch (Exception e) {
            throw new CompletionException("Failed to parse log record", e);
        }
    }

    private String classifyError(String message) {
        if (message == null) {
            return "UNKNOWN";
        }
        var matcher = ERROR_PATTERN.matcher(message);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "GENERIC_ERROR";
    }

    @Transactional
    protected void saveBatch(List<ProcessedLogEvent> events) {
        if (events.isEmpty()) {
            return;
        }
        repository.saveAll(events);

        // Cache the most recent events per source for fast dashboard reads
        for (ProcessedLogEvent event : events) {
            String cacheKey = METRICS_KEY_PREFIX + "recent:" + event.getSource();
            redisTemplate.opsForList().leftPush(cacheKey, event.getId());
            redisTemplate.opsForList().trim(cacheKey, 0, 99);
            redisTemplate.expire(cacheKey, METRICS_TTL);
        }
    }

    private void updateLiveMetrics(List<ProcessedLogEvent> events) {
        Instant now = Instant.now();
        String minuteBucket = String.valueOf(now.getEpochSecond() / 60);

        for (ProcessedLogEvent event : events) {
            String key = METRICS_KEY_PREFIX + "count:" + event.getLevel() + ":" + minuteBucket;
            redisTemplate.opsForHash().increment(key, "count", 1);
            redisTemplate.expire(key, METRICS_TTL);

            if (event.getErrorType() != null) {
                String errKey = METRICS_KEY_PREFIX + "errors:" + event.getSource();
                redisTemplate.opsForHash().increment(errKey, event.getErrorType(), 1);
                redisTemplate.expire(errKey, METRICS_TTL);
            }
        }
    }

    public void shutdown() {
        workerPool.shutdown();
        try {
            if (!workerPool.awaitTermination(30, TimeUnit.SECONDS)) {
                workerPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            workerPool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}