package org.opencms.microservices.search.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ContentChangeListener {

    private static final Logger LOG = LoggerFactory.getLogger(ContentChangeListener.class);

    private final SolrSearchService searchService;

    public ContentChangeListener(SolrSearchService searchService) {
        this.searchService = searchService;
    }

    @KafkaListener(topics = "opencms.content.changes", groupId = "search-service")
    public void onContentChange(Map<String, Object> event) {
        String eventType = (String) event.get("type");
        String resourcePath = (String) event.get("resourcePath");

        LOG.info("Received content change event: {} for path: {}", eventType, resourcePath);

        try {
            switch (eventType) {
                case "RESOURCE_CREATED", "RESOURCE_MODIFIED" -> handleResourceUpdate(event);
                case "RESOURCE_DELETED" -> handleResourceDelete(resourcePath);
                case "RESOURCE_MOVED" -> handleResourceMove(event);
                default -> LOG.debug("Ignoring event type: {}", eventType);
            }
        } catch (Exception e) {
            LOG.error("Failed to process content change event: {} for path: {}", eventType, resourcePath, e);
        }
    }

    @KafkaListener(topics = "opencms.publish.events", groupId = "search-service")
    public void onPublishEvent(Map<String, Object> event) {
        String eventType = (String) event.get("type");
        LOG.info("Received publish event: {}", eventType);

        if ("PUBLISH_COMPLETED".equals(eventType)) {
            @SuppressWarnings("unchecked")
            java.util.List<String> publishedPaths = (java.util.List<String>) event.get("publishedPaths");
            if (publishedPaths != null) {
                publishedPaths.forEach(path -> {
                    try {
                        Map<String, Object> doc = Map.of(
                                "id", path,
                                "path", path,
                                "published", true
                        );
                        searchService.updateIndex(null, doc);
                    } catch (Exception e) {
                        LOG.error("Failed to update index for published path: {}", path, e);
                    }
                });
            }
        }
    }

    @KafkaListener(topics = "opencms.search.commands", groupId = "search-service")
    public void onSearchCommand(Map<String, Object> event) {
        String eventType = (String) event.get("type");
        String indexName = (String) event.get("indexName");

        LOG.info("Received search command: {} for index: {}", eventType, indexName);

        if ("INDEX_REBUILD_REQUESTED".equals(eventType)) {
            try {
                searchService.rebuildIndex(indexName);
                LOG.info("Index rebuild completed for: {}", indexName);
            } catch (Exception e) {
                LOG.error("Failed to rebuild index: {}", indexName, e);
            }
        }
    }

    private void handleResourceUpdate(Map<String, Object> event) throws Exception {
        Map<String, Object> doc = new java.util.HashMap<>();
        doc.put("id", event.get("resourceId"));
        doc.put("path", event.get("resourcePath"));
        doc.put("type", event.get("resourceType"));
        doc.put("title", event.getOrDefault("title", ""));
        doc.put("content", event.getOrDefault("content", ""));
        doc.put("lastModified", event.get("timestamp"));
        searchService.updateIndex(null, doc);
    }

    private void handleResourceDelete(String resourcePath) throws Exception {
        searchService.deleteIndex(resourcePath);
    }

    private void handleResourceMove(Map<String, Object> event) throws Exception {
        String oldPath = (String) event.get("oldPath");
        String newPath = (String) event.get("resourcePath");
        if (oldPath != null) {
            handleResourceDelete(oldPath);
        }
        handleResourceUpdate(event);
    }
}
