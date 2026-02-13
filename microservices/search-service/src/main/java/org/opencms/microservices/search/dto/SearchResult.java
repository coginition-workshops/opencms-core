package org.opencms.microservices.search.dto;

import java.util.List;
import java.util.Map;

public class SearchResult {

    private long totalHits;
    private int start;
    private int rows;
    private long queryTimeMs;
    private List<SearchResultItem> items;

    public long getTotalHits() {
        return totalHits;
    }

    public void setTotalHits(long totalHits) {
        this.totalHits = totalHits;
    }

    public int getStart() {
        return start;
    }

    public void setStart(int start) {
        this.start = start;
    }

    public int getRows() {
        return rows;
    }

    public void setRows(int rows) {
        this.rows = rows;
    }

    public long getQueryTimeMs() {
        return queryTimeMs;
    }

    public void setQueryTimeMs(long queryTimeMs) {
        this.queryTimeMs = queryTimeMs;
    }

    public List<SearchResultItem> getItems() {
        return items;
    }

    public void setItems(List<SearchResultItem> items) {
        this.items = items;
    }

    public static class SearchResultItem {
        private String id;
        private String path;
        private String title;
        private String resourceType;
        private Map<String, Object> fields;
        private Map<String, List<String>> highlights;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getPath() {
            return path;
        }

        public void setPath(String path) {
            this.path = path;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getResourceType() {
            return resourceType;
        }

        public void setResourceType(String resourceType) {
            this.resourceType = resourceType;
        }

        public Map<String, Object> getFields() {
            return fields;
        }

        public void setFields(Map<String, Object> fields) {
            this.fields = fields;
        }

        public Map<String, List<String>> getHighlights() {
            return highlights;
        }

        public void setHighlights(Map<String, List<String>> highlights) {
            this.highlights = highlights;
        }
    }
}
