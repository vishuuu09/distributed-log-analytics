package com.ela.service;

import com.ela.model.ProcessedLogEvent;
import com.ela.repository.ProcessedLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.support.Acknowledgment;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the Kafka batch consumer.
 *
 * The consumer is the heart of the pipeline's delivery guarantees, so these
 * tests pin down the contract that matters most: a batch is acknowledged only
 * after the records that could be parsed are persisted, and malformed records
 * are skipped rather than poisoning the batch or blocking the offset commit.
 */
@ExtendWith(MockitoExtension.class)
class LogProcessingServiceTest {

    @Mock
    private ProcessedLogRepository repository;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ListOperations<String, Object> listOperations;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @Mock
    private Acknowledgment acknowledgment;

    private SimpleMeterRegistry meterRegistry;
    private LogProcessingService service;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        service = new LogProcessingService(
                repository, redisTemplate, new ObjectMapper(), meterRegistry);

        lenient().when(redisTemplate.opsForList()).thenReturn(listOperations);
        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOperations);
    }

    @AfterEach
    void tearDown() {
        service.shutdown();
    }

    private static String json(String level, String message, String source) {
        return "{\"timestamp\":\"2026-12-18T10:00:00.000Z\",\"level\":\"" + level
                + "\",\"logger\":\"com.test.App\",\"message\":\"" + message
                + "\",\"source\":\"" + source + "\",\"trace_id\":\"trace-1\","
                + "\"span_id\":\"span-1\",\"user_id\":\"u-1\",\"session_id\":\"s-1\"}";
    }

    private static ProcessedLogEvent event(long id, String source) {
        ProcessedLogEvent event = new ProcessedLogEvent();
        event.setId(id);
        event.setSource(source);
        event.setLevel("INFO");
        event.setTimestamp(Instant.parse("2026-12-18T10:00:00.000Z"));
        return event;
    }

    private void stubSavePassingThrough() {
        when(repository.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.<ProcessedLogEvent>getArgument(0));
    }

    @Test
    void consumeBatch_validBatch_persistsEventsAndAcknowledges() {
        stubSavePassingThrough();

        service.consumeBatch(
                List.of(json("INFO", "first request", "svc-a"),
                        json("ERROR", "boom", "svc-b")),
                acknowledgment);

        ArgumentCaptor<List<ProcessedLogEvent>> captor =
                ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertEquals(2, captor.getValue().size());
        assertEquals("svc-a", captor.getValue().get(0).getSource());
        assertEquals("svc-b", captor.getValue().get(1).getSource());
        verify(acknowledgment).acknowledge();
        assertEquals(2.0, meterRegistry.get("log.processed.total").counter().count());
    }

    @Test
    void consumeBatch_malformedRecord_skipsItAndStillAcknowledges() {
        stubSavePassingThrough();

        service.consumeBatch(
                List.of(json("INFO", "good record", "svc-a"), "this is not json"),
                acknowledgment);

        ArgumentCaptor<List<ProcessedLogEvent>> captor =
                ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertEquals(1, captor.getValue().size());
        assertEquals("good record", captor.getValue().get(0).getMessage());
        verify(acknowledgment).acknowledge();
        assertEquals(1.0, meterRegistry.get("log.processing.failed").counter().count());
    }

    @Test
    void consumeBatch_allRecordsMalformed_savesNothingButAcknowledges() {
        service.consumeBatch(List.of("bad1", "bad2"), acknowledgment);

        verify(repository, never()).saveAll(anyList());
        verify(acknowledgment).acknowledge();
        assertEquals(2.0, meterRegistry.get("log.processing.failed").counter().count());
    }

    @Test
    void consumeBatch_persistenceFailure_doesNotAcknowledge() {
        when(repository.saveAll(anyList()))
                .thenThrow(new DataAccessResourceFailureException("database down"));

        service.consumeBatch(List.of(json("INFO", "good record", "svc-a")), acknowledgment);

        // No acknowledgement means the batch is redelivered from Kafka (at-least-once).
        verify(acknowledgment, never()).acknowledge();
        assertEquals(1.0, meterRegistry.get("log.processing.failed").counter().count());
    }

    @Test
    void consumeBatch_errorRecord_classifiesErrorType() {
        stubSavePassingThrough();

        service.consumeBatch(
                List.of(json("ERROR", "java.sql.SQLException: connection refused", "svc-a")),
                acknowledgment);

        ArgumentCaptor<List<ProcessedLogEvent>> captor =
                ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertEquals("SQLException", captor.getValue().get(0).getErrorType());
    }

    @Test
    void consumeBatch_infoRecord_hasNoErrorType() {
        stubSavePassingThrough();

        service.consumeBatch(List.of(json("INFO", "all good", "svc-a")), acknowledgment);

        ArgumentCaptor<List<ProcessedLogEvent>> captor =
                ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertNull(captor.getValue().get(0).getErrorType());
    }

    @Test
    void consumeBatch_mapsTraceAndUserFields() {
        stubSavePassingThrough();

        service.consumeBatch(List.of(json("INFO", "trace test", "svc-a")), acknowledgment);

        ArgumentCaptor<List<ProcessedLogEvent>> captor =
                ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        ProcessedLogEvent saved = captor.getValue().get(0);
        assertEquals("trace-1", saved.getTraceId());
        assertEquals("span-1", saved.getSpanId());
        assertEquals("u-1", saved.getUserId());
        assertEquals("s-1", saved.getSessionId());
        assertNotNull(saved.getProcessedAt());
    }

    @Test
    void consumeBatch_updatesRedisLiveMetrics() {
        stubSavePassingThrough();

        service.consumeBatch(
                List.of(json("ERROR", "NullPointerException at foo", "svc-a")),
                acknowledgment);

        verify(hashOperations).increment(
                argThat(key -> key.startsWith("logmetrics:count:ERROR:")),
                eq("count"), eq(1L));
        verify(hashOperations).increment(
                eq("logmetrics:errors:svc-a"), eq("NullPointerException"), eq(1L));
    }

    @Test
    void consumeBatch_largeBatch_processesEveryRecord() {
        List<String> messages = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            messages.add(json(i % 2 == 0 ? "INFO" : "ERROR", "msg-" + i, "svc-" + (i % 3)));
        }
        stubSavePassingThrough();

        service.consumeBatch(messages, acknowledgment);

        ArgumentCaptor<List<ProcessedLogEvent>> captor =
                ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(captor.capture());
        assertEquals(25, captor.getValue().size());
        verify(acknowledgment).acknowledge();
        assertEquals(25.0, meterRegistry.get("log.processed.total").counter().count());
    }

    @Test
    void saveBatch_cachesRecentEventIdsPerSourceInRedis() {
        service.saveBatch(List.of(event(1L, "svc-a"), event(2L, "svc-b")));

        verify(listOperations).leftPush("logmetrics:recent:svc-a", 1L);
        verify(listOperations).trim("logmetrics:recent:svc-a", 0, 99);
        verify(redisTemplate).expire("logmetrics:recent:svc-a", Duration.ofHours(24));
        verify(listOperations).leftPush("logmetrics:recent:svc-b", 2L);
        verify(listOperations).trim("logmetrics:recent:svc-b", 0, 99);
    }

    @Test
    void saveBatch_emptyList_isANoOp() {
        service.saveBatch(List.of());

        verifyNoInteractions(repository);
        verifyNoInteractions(redisTemplate);
    }
}