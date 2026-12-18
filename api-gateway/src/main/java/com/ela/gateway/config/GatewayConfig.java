package com.ela.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                // Log Ingestion Service routes
                .route("ingestion-health", r -> r.path("/api/v1/logs/health")
                        .uri("lb://log-ingestion-service"))
                .route("ingestion-single", r -> r.path("/api/v1/logs")
                        .and().method(org.springframework.http.HttpMethod.POST)
                        .filters(f -> f
                                .requestRateLimiter(c -> c.setRateLimiter(redisRateLimiter(1000, 2000)))
                                .retry(c -> c.setRetries(3)
                                        .setStatuses(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                                                org.springframework.http.HttpStatus.BAD_GATEWAY,
                                                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                                        .setMethods(org.springframework.http.HttpMethod.POST))
                                .circuitBreaker(c -> c.setName("ingestion-circuit").setFallbackUri("forward:/fallback/ingestion")))
                        .uri("lb://log-ingestion-service"))
                .route("ingestion-batch", r -> r.path("/api/v1/logs/batch")
                        .and().method(org.springframework.http.HttpMethod.POST)
                        .filters(f -> f
                                .requestRateLimiter(c -> c.setRateLimiter(redisRateLimiter(100, 200)))
                                .retry(c -> c.setRetries(2)
                                        .setStatuses(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                                                org.springframework.http.HttpStatus.BAD_GATEWAY,
                                                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)
                                        .setMethods(org.springframework.http.HttpMethod.POST))
                                .circuitBreaker(c -> c.setName("ingestion-circuit").setFallbackUri("forward:/fallback/ingestion")))
                        .uri("lb://log-ingestion-service"))

                // Log Processing Service routes
                .route("processing-health", r -> r.path("/api/v1/processing/health")
                        .uri("lb://log-processing-service"))
                .route("processing-logs", r -> r.path("/api/v1/processing/logs/**")
                        .filters(f -> f
                                .requestRateLimiter(c -> c.setRateLimiter(redisRateLimiter(500, 1000)))
                                .circuitBreaker(c -> c.setName("processing-circuit").setFallbackUri("forward:/fallback/processing")))
                        .uri("lb://log-processing-service"))
                .route("processing-errors", r -> r.path("/api/v1/processing/errors/**")
                        .filters(f -> f
                                .requestRateLimiter(c -> c.setRateLimiter(redisRateLimiter(200, 500)))
                                .circuitBreaker(c -> c.setName("processing-circuit").setFallbackUri("forward:/fallback/processing")))
                        .uri("lb://log-processing-service"))
                .route("processing-sources", r -> r.path("/api/v1/processing/sources/**")
                        .filters(f -> f
                                .requestRateLimiter(c -> c.setRateLimiter(redisRateLimiter(200, 500)))
                                .circuitBreaker(c -> c.setName("processing-circuit").setFallbackUri("forward:/fallback/processing")))
                        .uri("lb://log-processing-service"))
                .route("processing-trace", r -> r.path("/api/v1/processing/trace/**")
                        .filters(f -> f
                                .circuitBreaker(c -> c.setName("processing-circuit").setFallbackUri("forward:/fallback/processing")))
                        .uri("lb://log-processing-service"))

                // Analytics Service routes
                .route("analytics-health", r -> r.path("/api/v1/search/health")
                        .uri("lb://analytics-service"))
                .route("analytics-search", r -> r.path("/api/v1/search")
                        .filters(f -> f
                                .requestRateLimiter(c -> c.setRateLimiter(redisRateLimiter(500, 1000)))
                                .circuitBreaker(c -> c.setName("analytics-circuit").setFallbackUri("forward:/fallback/analytics")))
                        .uri("lb://analytics-service"))
                .route("analytics-trace", r -> r.path("/api/v1/search/trace/**")
                        .filters(f -> f
                                .circuitBreaker(c -> c.setName("analytics-circuit").setFallbackUri("forward:/fallback/analytics")))
                        .uri("lb://analytics-service"))

                // Prometheus metrics scraping
                .route("ingestion-metrics", r -> r.path("/actuator/prometheus")
                        .and().path("/api/v1/logs/actuator/prometheus")
                        .uri("lb://log-ingestion-service"))
                .route("processing-metrics", r -> r.path("/api/v1/processing/actuator/prometheus")
                        .uri("lb://log-processing-service"))
                .route("analytics-metrics", r -> r.path("/api/v1/search/actuator/prometheus")
                        .uri("lb://analytics-service"))

                .build();
    }

    @Bean
    public RedisRateLimiter redisRateLimiter(int replenishRate, int burstCapacity) {
        return new RedisRateLimiter(replenishRate, burstCapacity);
    }
}
