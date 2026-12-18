package com.ela.repository;

import com.ela.model.ProcessedLogEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ProcessedLogRepository extends JpaRepository<ProcessedLogEvent, Long> {

    List<ProcessedLogEvent> findByLevelAndTimestampAfter(String level, Instant after);

    List<ProcessedLogEvent> findBySourceAndTimestampAfter(String source, Instant after);

    List<ProcessedLogEvent> findByTraceIdOrderByTimestampAsc(String traceId);

    @Query("SELECT e FROM ProcessedLogEvent e WHERE e.timestamp BETWEEN :start AND :end ORDER BY e.timestamp DESC")
    List<ProcessedLogEvent> findByTimeRange(@Param("start") Instant start, @Param("end") Instant end);

    @Query("SELECT e.errorType, COUNT(e) FROM ProcessedLogEvent e " +
           "WHERE e.level = 'ERROR' AND e.timestamp >= :since " +
           "GROUP BY e.errorType ORDER BY COUNT(e) DESC")
    List<Object[]> countErrorsByType(@Param("since") Instant since);

    @Query("SELECT e.source, COUNT(e) FROM ProcessedLogEvent e " +
           "WHERE e.timestamp >= :since GROUP BY e.source ORDER BY COUNT(e) DESC")
    List<Object[]> countBySource(@Param("since") Instant since);
}