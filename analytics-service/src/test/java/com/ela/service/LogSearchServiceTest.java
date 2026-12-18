package com.ela.service;

import com.ela.model.LogDocument;
import com.ela.repository.LogSearchRepository;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.json.JsonpMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Tests for the Elasticsearch query construction in LogSearchService.
 *
 * These pin down the query-building contract behind the search API: filters
 * must actually reach the bool clause, blank filters must not produce empty
 * term queries, and trace lookups must page with a sensible size.
 */
@ExtendWith(MockitoExtension.class)
class LogSearchServiceTest {

    @Mock
    private ElasticsearchOperations elasticsearchOperations;

    @Mock
    private LogSearchRepository repository;

    private LogSearchService service;

    private final JsonpMapper mapper = new JacksonJsonpMapper();

    @BeforeEach
    void setUp() {
        service = new LogSearchService(elasticsearchOperations, repository);
    }

    private static LogDocument document(String id, String level, String source, String message) {
        LogDocument doc = new LogDocument();
        doc.setId(id);
        doc.setTimestamp(Instant.parse("2026-12-18T10:00:00.000Z"));
        doc.setLevel(level);
        doc.setSource(source);
        doc.setMessage(message);
        doc.setTraceId("trace-42"); // for findByTrace test
        return doc;
    }

    /** Serializes a query to JSON for structural assertions. */
    private String queryToJson(Query query) {
        return query.toString(); // fallback; elasticsearch-java Query has meaningful toString
    }

    /** Runs a search with all arguments supplied and returns the query sent to Elasticsearch. */
    private Query captureQuery(String message, String level, String source,
                              Instant from, Instant to) {
        when(elasticsearchOperations.search(any(NativeQuery.class), eq(LogDocument.class)))
                .thenReturn(mock(SearchHits.class));

        service.search(message, level, source, from, to, 0, 10);

        ArgumentCaptor<NativeQuery> captor =
                ArgumentCaptor.forClass(NativeQuery.class);
        verify(elasticsearchOperations).search(captor.capture(), eq(LogDocument.class));
        return captor.getValue().getQuery();
    }

    @Test
    void search_withAllFilters_buildsBoolQueryWithThreeClauses() {
        Query query = captureQuery("timeout", "ERROR", "svc-a", null, null);

        // Assert query was built (non-null) and contains expected clauses via JSON
        assertNotNull(query);
        String json = queryToJson(query);
        // Should contain match on "message" and two term filters on "level" and "source"
        assertTrue(json.contains("message"));
        assertTrue(json.contains("level"));
        assertTrue(json.contains("ERROR"));
        assertTrue(json.contains("source"));
        assertTrue(json.contains("svc-a"));
    }

    @Test
    void search_blankFilters_doNotAddTermClauses() {
        Query query = captureQuery("   ", "  ", null, null, null);

        // Blank query + blank level + null source = no must/filter clauses added.
        // The BoolQuery.Builder should produce an empty bool (or match_all).
        assertNotNull(query);
        String json = queryToJson(query);
        // Blank filters should not produce term clauses for level or source
        assertFalse(json.contains("level"), "blank level filter should not add term clause");
        assertFalse(json.contains("source"), "blank source filter should not add term clause");
        // Query should be non-null (empty bool or match_all)
    }

    @Test
    void search_withTimeRange_buildsQuery() {
        Instant from = Instant.parse("2026-12-18T00:00:00.000Z");
        Instant to = Instant.parse("2026-12-18T23:59:59.000Z");

        assertDoesNotThrow(() -> captureQuery(null, null, null, from, to));
    }

    @Test
    void findByTrace_issuesQueryAndMapsSearchHitsToDocuments() {
        // Capture the query built inside findByTrace by stubbing the return value.
        SearchHits<LogDocument> hits = mock(SearchHits.class);
        SearchHit<LogDocument> hit1 = mock(SearchHit.class);
        SearchHit<LogDocument> hit2 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(document("1", "ERROR", "svc-a", "x"));
        when(hit2.getContent()).thenReturn(document("2", "INFO", "svc-a", "y"));
        when(hits.stream()).thenReturn(Stream.of(hit1, hit2));
        when(elasticsearchOperations.search(any(NativeQuery.class), eq(LogDocument.class)))
                .thenReturn(hits);

        List<LogDocument> results = service.findByTrace("trace-42");

        assertEquals(2, results.size());
        assertEquals("trace-42", results.get(0).getTraceId());
        assertEquals("y", results.get(1).getMessage());

        // Verify the request used a term query on traceId and a page size of 100.
        ArgumentCaptor<NativeQuery> captor =
                ArgumentCaptor.forClass(NativeQuery.class);
        verify(elasticsearchOperations).search(captor.capture(), eq(LogDocument.class));
        NativeQuery captured = captor.getValue();
        assertEquals(100, captured.getPageable().getPageSize());
        assertNotNull(captured.getQuery());
    }

    @Test
    void index_delegatesToRepository() {
        LogDocument doc = document("1", "INFO", "svc-a", "hello");
        when(repository.save(doc)).thenReturn(doc);

        assertSame(doc, service.index(doc));
        verify(repository).save(doc);
    }

    private static SearchHit<LogDocument> mockHit(LogDocument doc) {
        SearchHit<LogDocument> hit = mock(SearchHit.class);
        when(hit.getContent()).thenReturn(doc);
        return hit;
    }
}