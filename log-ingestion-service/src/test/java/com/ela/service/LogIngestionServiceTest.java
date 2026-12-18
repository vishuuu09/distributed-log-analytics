package com.ela.service;

import com.ela.model.LogEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LogIngestionServiceTest {

    private static final String TOPIC = "log-events";

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Mock
    private MetricsService metricsService;

    private LogIngestionService service;

    @BeforeEach
    void setUp() {
        service = new LogIngestionService(kafkaTemplate, metricsService, TOPIC);
    }

    private LogEvent validEvent() {
        LogEvent event = new LogEvent();
        event.setTimestamp(Instant.now());
        event.setLevel("INFO");
        event.setLogger("com.test.Logger");
        event.setMessage("Test message");
        event.setSource("test-service");
        return event;
    }

    @Test
    void ingestLog_validEvent_sendsToKafka() {
        when(kafkaTemplate.send(eq(TOPIC), any(LogEvent.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        assertDoesNotThrow(() -> service.ingestLog(validEvent()));

        verify(kafkaTemplate).send(eq(TOPIC), any(LogEvent.class));
    }

    @Test
    void ingestLog_sendFailure_countsFailedMetric() {
        when(kafkaTemplate.send(eq(TOPIC), any(LogEvent.class)))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        service.ingestLog(validEvent());

        verify(metricsService).incrementFailedCount();
    }

    @Test
    void ingestLog_missingLevel_throwsWithoutSend() {
        LogEvent event = validEvent();
        event.setLevel(null);

        assertThrows(IllegalArgumentException.class, () -> service.ingestLog(event));
        verify(kafkaTemplate, never()).send(anyString(), any(LogEvent.class));
    }

    @Test
    void ingestLog_invalidLevel_throws() {
        LogEvent event = validEvent();
        event.setLevel("VERBOSE");

        assertThrows(IllegalArgumentException.class, () -> service.ingestLog(event));
        verify(kafkaTemplate, never()).send(anyString(), any(LogEvent.class));
    }

    @Test
    void ingestLog_missingMessage_throws() {
        LogEvent event = validEvent();
        event.setMessage("  ");

        assertThrows(IllegalArgumentException.class, () -> service.ingestLog(event));
    }

    @Test
    void ingestLog_nullEvent_throws() {
        assertThrows(IllegalArgumentException.class, () -> service.ingestLog(null));
    }

    @Test
    void ingestLog_nullTimestamp_setsCurrentTime() {
        when(kafkaTemplate.send(eq(TOPIC), any(LogEvent.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        LogEvent event = validEvent();
        event.setTimestamp(null);

        service.ingestLog(event);

        assertNotNull(event.getTimestamp());
    }

    @Test
    void ingestLog_nullSource_defaultsToUnknown() {
        when(kafkaTemplate.send(eq(TOPIC), any(LogEvent.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        LogEvent event = validEvent();
        event.setSource(null);

        service.ingestLog(event);

        assertEquals("unknown-service", event.getSource());
    }

    @Test
    void ingestBatch_mixedValidity_isolatesFailures() {
        when(kafkaTemplate.send(eq(TOPIC), any(LogEvent.class)))
                .thenReturn(CompletableFuture.completedFuture(null));

        LogEvent good = validEvent();
        LogEvent bad = validEvent();
        bad.setLevel("NOT_A_LEVEL");

        int accepted = service.ingestBatch(List.of(good, bad));

        assertEquals(1, accepted);
        verify(kafkaTemplate, times(1)).send(anyString(), any(LogEvent.class));
        verify(metricsService).incrementFailedCount();
    }
}
