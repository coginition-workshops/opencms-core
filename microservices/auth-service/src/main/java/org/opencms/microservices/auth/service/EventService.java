package org.opencms.microservices.auth.service;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class EventService {

    private static final String AUTH_EVENTS_TOPIC = "opencms.auth.events";
    private static final String SOURCE_SERVICE = "auth-service";

    private final KafkaTemplate<String, Map<String, Object>> kafkaTemplate;

    public EventService(KafkaTemplate<String, Map<String, Object>> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishUserLoggedIn(String userId, String userName) {
        publishEvent("USER_LOGGED_IN", userId, Map.of("userName", userName));
    }

    public void publishUserLoggedOut(String userId) {
        publishEvent("USER_LOGGED_OUT", userId, Map.of());
    }

    public void publishUserCreated(String userId, String userName) {
        publishEvent("USER_CREATED", userId, Map.of("userName", userName));
    }

    public void publishUserModified(String userId, String userName) {
        publishEvent("USER_MODIFIED", userId, Map.of("userName", userName));
    }

    public void publishUserDeleted(String userId, String userName) {
        publishEvent("USER_DELETED", userId, Map.of("userName", userName));
    }

    private void publishEvent(String eventType, String userId, Map<String, Object> extraData) {
        Map<String, Object> event = new HashMap<>();
        event.put("eventId", UUID.randomUUID().toString());
        event.put("type", eventType);
        event.put("sourceService", SOURCE_SERVICE);
        event.put("userId", userId);
        event.put("timestamp", Instant.now().toString());
        event.putAll(extraData);
        kafkaTemplate.send(AUTH_EVENTS_TOPIC, userId, event);
    }
}
