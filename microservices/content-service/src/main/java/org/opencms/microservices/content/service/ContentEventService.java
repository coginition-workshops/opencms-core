package org.opencms.microservices.content.service;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class ContentEventService {

    private static final String CONTENT_CHANGES_TOPIC = "opencms.content.changes";
    private static final String CONTENT_LOCKS_TOPIC = "opencms.content.locks";
    private static final String SOURCE_SERVICE = "content-service";

    private final KafkaTemplate<String, Map<String, Object>> kafkaTemplate;

    public ContentEventService(KafkaTemplate<String, Map<String, Object>> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishResourceCreated(String resourceId, String path, String userId) {
        publish(CONTENT_CHANGES_TOPIC, "RESOURCE_CREATED", resourceId, path, userId, Map.of());
    }

    public void publishResourceModified(String resourceId, String path, String userId) {
        publish(CONTENT_CHANGES_TOPIC, "RESOURCE_MODIFIED", resourceId, path, userId, Map.of());
    }

    public void publishResourceDeleted(String resourceId, String path, String userId) {
        publish(CONTENT_CHANGES_TOPIC, "RESOURCE_DELETED", resourceId, path, userId, Map.of());
    }

    public void publishResourceCopied(String resourceId, String sourcePath, String destPath, String userId) {
        publish(CONTENT_CHANGES_TOPIC, "RESOURCE_COPIED", resourceId, destPath, userId,
                Map.of("sourcePath", sourcePath));
    }

    public void publishResourceMoved(String resourceId, String oldPath, String newPath, String userId) {
        publish(CONTENT_CHANGES_TOPIC, "RESOURCE_MOVED", resourceId, newPath, userId,
                Map.of("oldPath", oldPath));
    }

    public void publishResourceLocked(String path, String userId) {
        publish(CONTENT_LOCKS_TOPIC, "RESOURCE_LOCKED", null, path, userId, Map.of());
    }

    public void publishResourceUnlocked(String path, String userId) {
        publish(CONTENT_LOCKS_TOPIC, "RESOURCE_UNLOCKED", null, path, userId, Map.of());
    }

    private void publish(String topic, String eventType, String resourceId, String path,
                          String userId, Map<String, Object> extra) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId", UUID.randomUUID().toString());
        event.put("type", eventType);
        event.put("sourceService", SOURCE_SERVICE);
        event.put("resourceId", resourceId);
        event.put("resourcePath", path);
        event.put("userId", userId);
        event.put("timestamp", Instant.now().toString());
        event.putAll(extra);
        kafkaTemplate.send(topic, path, event);
    }
}
