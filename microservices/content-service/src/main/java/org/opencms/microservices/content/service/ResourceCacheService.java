package org.opencms.microservices.content.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

@Service
public class ResourceCacheService {

    private static final Logger LOG = LoggerFactory.getLogger(ResourceCacheService.class);
    private static final String CACHE_PREFIX = "content:resource:";

    private final RedisTemplate<String, Object> redisTemplate;

    public ResourceCacheService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @KafkaListener(topics = "opencms.cache.invalidation", groupId = "content-service")
    public void onCacheInvalidation(Map<String, Object> event) {
        String pattern = (String) event.get("pattern");
        if (pattern != null) {
            LOG.info("Cache invalidation received for pattern: {}", pattern);
            Set<String> keys = redisTemplate.keys(CACHE_PREFIX + pattern + "*");
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
                LOG.info("Invalidated {} cache entries", keys.size());
            }
        }

        String resourcePath = (String) event.get("resourcePath");
        if (resourcePath != null) {
            redisTemplate.delete(CACHE_PREFIX + resourcePath);
            LOG.info("Invalidated cache for path: {}", resourcePath);
        }
    }
}
