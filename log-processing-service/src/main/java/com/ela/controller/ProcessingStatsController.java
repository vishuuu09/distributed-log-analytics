package com.ela.controller;

import com.ela.model.ProcessedLogEvent;
import com.ela.repository.ProcessedLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/processing")
public class ProcessingStatsController {

    @Autowired
    private ProcessedLogRepository repository;

    @GetMapping("/logs")
    public ResponseEntity<List<ProcessedLogEvent>> getLogs(
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String source,
            @RequestParam(defaultValue = "50") int limit) {

        List<ProcessedLogEvent> logs;
        Instant since = Instant.now().minusSeconds(86400);

        if (level != null) {
            logs = repository.findByLevelAndTimestampAfter(level, since);
        } else if (source != null) {
            logs = repository.findBySourceAndTimestampAfter(source, since);
        } else {
            logs = repository.findByTimeRange(since, Instant.now());
        }

        return ResponseEntity.ok(logs.stream().limit(limit).toList());
    }

    @GetMapping("/trace/{traceId}")
    public ResponseEntity<List<ProcessedLogEvent>> getTrace(@PathVariable String traceId) {
        return ResponseEntity.ok(repository.findByTraceIdOrderByTimestampAsc(traceId));
    }

    @GetMapping("/errors/summary")
    public ResponseEntity<List<Map<String, Object>>> getErrorSummary(
            @RequestParam(defaultValue = "24") int hours) {

        Instant since = Instant.now().minusSeconds(hours * 3600L);
        List<Object[]> rows = repository.countErrorsByType(since);

        List<Map<String, Object>> summary = rows.stream().map(row -> {
            Map<String, Object> map = new HashMap<>();
            map.put("errorType", row[0]);
            map.put("count", row[1]);
            return map;
        }).toList();

        return ResponseEntity.ok(summary);
    }

    @GetMapping("/sources/summary")
    public ResponseEntity<List<Map<String, Object>>> getSourceSummary(
            @RequestParam(defaultValue = "24") int hours) {

        Instant since = Instant.now().minusSeconds(hours * 3600L);
        List<Object[]> rows = repository.countBySource(since);

        List<Map<String, Object>> summary = rows.stream().map(row -> {
            Map<String, Object> map = new HashMap<>();
            map.put("source", row[0]);
            map.put("count", row[1]);
            return map;
        }).toList();

        return ResponseEntity.ok(summary);
    }
}