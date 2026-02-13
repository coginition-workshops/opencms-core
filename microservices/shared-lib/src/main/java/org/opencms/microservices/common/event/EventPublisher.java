package org.opencms.microservices.common.event;

import org.springframework.kafka.core.KafkaTemplate;

public class EventPublisher {

    private static final String TOPIC_PREFIX = "opencms.";

    private final KafkaTemplate<String, OpenCmsEvent> kafkaTemplate;

    public EventPublisher(KafkaTemplate<String, OpenCmsEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(OpenCmsEvent event) {
        String topic = resolveTopic(event.getType());
        String key = event.getResourcePath() != null ? event.getResourcePath() : event.getUserId();
        kafkaTemplate.send(topic, key, event);
    }

    private String resolveTopic(OpenCmsEvent.EventType type) {
        return switch (type) {
            case RESOURCE_CREATED, RESOURCE_MODIFIED, RESOURCE_DELETED,
                 RESOURCE_MOVED, RESOURCE_COPIED -> TOPIC_PREFIX + "content.changes";
            case RESOURCE_LOCKED, RESOURCE_UNLOCKED -> TOPIC_PREFIX + "content.locks";
            case PUBLISH_STARTED, PUBLISH_COMPLETED, PUBLISH_FAILED -> TOPIC_PREFIX + "publish.events";
            case USER_LOGGED_IN, USER_LOGGED_OUT, USER_CREATED,
                 USER_MODIFIED, USER_DELETED -> TOPIC_PREFIX + "auth.events";
            case PERMISSION_CHANGED -> TOPIC_PREFIX + "auth.permissions";
            case CACHE_INVALIDATION -> TOPIC_PREFIX + "cache.invalidation";
            case SITE_CREATED, SITE_MODIFIED, SITE_DELETED -> TOPIC_PREFIX + "site.events";
            case MODULE_INSTALLED, MODULE_DELETED -> TOPIC_PREFIX + "module.events";
            case INDEX_REBUILD_REQUESTED -> TOPIC_PREFIX + "search.commands";
        };
    }
}
