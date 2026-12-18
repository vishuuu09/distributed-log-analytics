package com.ela.controller;

import com.ela.model.LogEvent;
import com.ela.service.LogIngestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/logs")
@Tag(name = "Log Ingestion", description = "API endpoints for ingesting log events into the distributed system")
public class LogIngestionController {

    @Autowired
    private LogIngestionService logIngestionService;

    @Operation(summary = "Ingest a single log event",
               description = "Validates the event and sends it to Kafka for distributed processing")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "202", description = "Log event accepted for processing"),
        @ApiResponse(responseCode = "400", description = "Invalid log event data")
    })
    @PostMapping
    public ResponseEntity<Map<String, Object>> ingestLog(
            @Parameter(description = "Log event to ingest", required = true)
            @RequestBody LogEvent logEvent) {

        try {
            logIngestionService.ingestLog(logEvent);

            Map<String, Object> response = new HashMap<>();
            response.put("status", "ACCEPTED");
            response.put("message", "Log event accepted for processing");
            response.put("timestamp", Instant.now());
            response.put("traceId", logEvent.getTraceId());

            return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
        } catch (IllegalArgumentException e) {
            Map<String, Object> response = new HashMap<>();
            response.put("status", "FAILED");
            response.put("message", e.getMessage());
            response.put("timestamp", Instant.now());

            return ResponseEntity.badRequest().body(response);
        }
    }

    @Operation(summary = "Ingest multiple log events",
               description = "Sends multiple log events to Kafka with per-record failure isolation")
    @ApiResponses(value = {
        @ApiResponse(responseCode = "202", description = "Log events accepted for processing"),
        @ApiResponse(responseCode = "400", description = "Invalid request body")
    })
    @PostMapping("/batch")
    public ResponseEntity<Map<String, Object>> ingestBatch(
            @Parameter(description = "List of log events to ingest", required = true)
            @RequestBody Iterable<LogEvent> logEvents) {

        try {
            int accepted = logIngestionService.ingestBatch(logEvents);

            Map<String, Object> response = new HashMap<>();
            response.put("status", "ACCEPTED");
            response.put("accepted", accepted);
            response.put("timestamp", Instant.now());

            return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
        } catch (IllegalArgumentException e) {
            Map<String, Object> response = new HashMap<>();
            response.put("status", "FAILED");
            response.put("message", e.getMessage());
            response.put("timestamp", Instant.now());

            return ResponseEntity.badRequest().body(response);
        }
    }

    @Operation(summary = "Health check",
               description = "Check if the log ingestion service is healthy")
    @ApiResponse(responseCode = "200", description = "Service is healthy")
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "log-ingestion-service");
        response.put("timestamp", Instant.now());
        return ResponseEntity.ok(response);
    }
}
