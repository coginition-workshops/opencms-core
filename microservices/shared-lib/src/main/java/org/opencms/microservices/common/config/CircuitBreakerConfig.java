package org.opencms.microservices.common.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class CircuitBreakerConfig {

    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        io.github.resilience4j.circuitbreaker.CircuitBreakerConfig defaultConfig =
                io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.custom()
                        .failureRateThreshold(50)
                        .waitDurationInOpenState(Duration.ofSeconds(30))
                        .permittedNumberOfCallsInHalfOpenState(5)
                        .slidingWindowSize(10)
                        .slidingWindowType(
                                io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                        .minimumNumberOfCalls(5)
                        .build();

        return CircuitBreakerRegistry.of(defaultConfig);
    }

    @Bean
    public CircuitBreaker authServiceCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("auth-service");
    }

    @Bean
    public CircuitBreaker contentServiceCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("content-service");
    }

    @Bean
    public CircuitBreaker searchServiceCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("search-service");
    }

    @Bean
    public CircuitBreaker publishServiceCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("publish-service");
    }
}
