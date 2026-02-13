package org.opencms.microservices.common.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public class OpenCmsEvent {

    public enum EventType {
        RESOURCE_CREATED,
        RESOURCE_MODIFIED,
        RESOURCE_DELETED,
        RESOURCE_MOVED,
        RESOURCE_COPIED,
        RESOURCE_LOCKED,
        RESOURCE_UNLOCKED,
        PUBLISH_STARTED,
        PUBLISH_COMPLETED,
        PUBLISH_FAILED,
        USER_LOGGED_IN,
        USER_LOGGED_OUT,
        USER_CREATED,
        USER_MODIFIED,
        USER_DELETED,
        PERMISSION_CHANGED,
        CACHE_INVALIDATION,
        SITE_CREATED,
        SITE_MODIFIED,
        SITE_DELETED,
        MODULE_INSTALLED,
        MODULE_DELETED,
        INDEX_REBUILD_REQUESTED
    }

    private String eventId;
    private EventType type;
    private String sourceService;
    private String userId;
    private String resourcePath;
    private String correlationId;
    private Instant timestamp;
    private Map<String, Object> payload;

    public OpenCmsEvent() {
        this.eventId = UUID.randomUUID().toString();
        this.timestamp = Instant.now();
    }

    public OpenCmsEvent(EventType type, String sourceService, String userId) {
        this();
        this.type = type;
        this.sourceService = sourceService;
        this.userId = userId;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public EventType getType() {
        return type;
    }

    public void setType(EventType type) {
        this.type = type;
    }

    public String getSourceService() {
        return sourceService;
    }

    public void setSourceService(String sourceService) {
        this.sourceService = sourceService;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getResourcePath() {
        return resourcePath;
    }

    public void setResourcePath(String resourcePath) {
        this.resourcePath = resourcePath;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public void setPayload(Map<String, Object> payload) {
        this.payload = payload;
    }
}
