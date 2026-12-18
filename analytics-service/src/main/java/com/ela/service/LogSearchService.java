package com.ela.service;

import com.ela.model.LogDocument;
import com.ela.repository.LogSearchRepository;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class LogSearchService {

    private final ElasticsearchOperations elasticsearchOperations;
    private final LogSearchRepository repository;

    public LogSearchService(ElasticsearchOperations elasticsearchOperations,
                            LogSearchRepository repository) {
        this.elasticsearchOperations = elasticsearchOperations;
        this.repository = repository;
    }

    public SearchHits<LogDocument> search(String query, String level, String source,
                                          Instant from, Instant to, int page, int size) {
        BoolQuery.Builder boolBuilder = new BoolQuery.Builder();

        if (query != null && !query.isBlank()) {
            boolBuilder.must(m -> m.match(f -> f.field("message").query(query)));
        }

        if (level != null && !level.isBlank()) {
            boolBuilder.filter(f -> f.term(t -> t.field("level").value(level)));
        }

        if (source != null && !source.isBlank()) {
            boolBuilder.filter(f -> f.term(t -> t.field("source").value(source)));
        }

        if (from != null && to != null) {
            boolBuilder.filter(f -> f.range(r -> r
                    .field("timestamp")
                    .gte(co.elastic.clients.json.JsonData.of(from.toString()))
                    .lte(co.elastic.clients.json.JsonData.of(to.toString()))));
        }

        Query boolQuery = boolBuilder.build()._toQuery();

        NativeQuery nativeQuery = NativeQuery.builder()
                .withQuery(boolQuery)
                .withPageable(PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "timestamp")))
                .build();

        return elasticsearchOperations.search(nativeQuery, LogDocument.class);
    }

    public LogDocument index(LogDocument document) {
        return repository.save(document);
    }

    public List<LogDocument> findByTrace(String traceId) {
        NativeQuery query = NativeQuery.builder()
                .withQuery(q -> q.term(t -> t.field("traceId").value(traceId)))
                .withPageable(PageRequest.of(0, 100))
                .build();
        return elasticsearchOperations.search(query, LogDocument.class)
                .stream()
                .map(SearchHit::getContent)
                .toList();
    }
}