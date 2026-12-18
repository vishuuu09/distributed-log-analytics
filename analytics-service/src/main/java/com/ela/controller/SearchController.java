package com.ela.controller;

import com.ela.model.LogDocument;
import com.ela.service.LogSearchService;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/search")
public class SearchController {

    private final LogSearchService searchService;

    public SearchController(LogSearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        SearchHits<LogDocument> hits = searchService.search(q, level, source, from, to, page, size);

        Map<String, Object> response = new HashMap<>();
        response.put("total", hits.getTotalHits());
        response.put("page", page);
        response.put("size", size);
        response.put("results", hits.getSearchHits().stream()
                .map(SearchHit::getContent)
                .toList());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/trace/{traceId}")
    public ResponseEntity<List<LogDocument>> trace(@PathVariable String traceId) {
        return ResponseEntity.ok(searchService.findByTrace(traceId));
    }
}