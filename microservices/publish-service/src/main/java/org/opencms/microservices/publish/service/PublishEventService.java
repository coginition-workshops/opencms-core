package org.opencms.microservices.publish.service;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PublishEventService {

    private static final String PUBLISH_EVENTS_TOPIC = "opencms.publish.events";
    private static final String SOURCE_SERVICE = "publish-service";

    private final KafkaTemplate<String, Map<String, Object>> kafkaTemplate;

    public PublishEventService(KafkaTemplate<String, Map<String, Object>> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishStarted(String jobId, String userId, List<String> resourcePaths) {
        Map<String, Object> event = createEvent("PUBLISH_STARTED", jobId, userId);
        event.put("resourcePaths", resourcePaths);
        event.put("resourceCount", resourcePaths.size());
        kafkaTemplate.send(PUBLISH_EVENTS_TOPIC, jobId, event);
    }

    public void publishCompleted(String jobId, String userId, List<String> publishedPaths) {
        Map<String, Object> event = createEvent("PUBLISH_COMPLETED", jobId, userId);
        event.put("publishedPaths", publishedPaths);
        event.put("resourceCount", publishedPaths.size());
        kafkaTemplate.send(PUBLISH_EVENTS_TOPIC, jobId, event);
    }

    public void publishFailed(String jobId, String userId, String errorMessage) {
        Map<String, Object> event = createEvent("PUBLISH_FAILED", jobId, userId);
        event.put("errorMessage", errorMessage);
        kafkaTemplate.send(PUBLISH_EVENTS_TOPIC, jobId, event);
    }

    private Map<String, Object> createEvent(String eventType, String jobId, String userId) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId", UUID.randomUUID().toString());
        event.put("type", eventType);
        event.put("sourceService", SOURCE_SERVICE);
        event.put("jobId", jobId);
        event.put("userId", userId);
        event.put("timestamp", Instant.now().toString());
        return event;
    }
}
