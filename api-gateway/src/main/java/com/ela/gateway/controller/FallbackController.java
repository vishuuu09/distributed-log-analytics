package com.ela.gateway.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/fallback")
public class FallbackController {

    @GetMapping("/ingestion")
    public ResponseEntity<Map<String, Object>> ingestionFallback() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "SERVICE_UNAVAILABLE");
        response.put("service", "log-ingestion-service");
        response.put("message", "Ingestion service temporarily unavailable. Requests are being buffered.");
        response.put("timestamp", Instant.now());
        response.put("retryAfter", 30);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    @GetMapping("/processing")
    public ResponseEntity<Map<String, Object>> processingFallback() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "SERVICE_UNAVAILABLE");
        response.put("service", "log-processing-service");
        response.put("message", "Processing service temporarily unavailable. Kafka will buffer messages.");
        response.put("timestamp", Instant.now());
        response.put("retryAfter", 30);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    @GetMapping("/analytics")
    public ResponseEntity<Map<String, Object>> analyticsFallback() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "SERVICE_UNAVAILABLE");
        response.put("service", "analytics-service");
        response.put("message", "Search service temporarily unavailable. Try again shortly.");
        response.put("timestamp", Instant.now());
        response.put("retryAfter", 30);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }
}
