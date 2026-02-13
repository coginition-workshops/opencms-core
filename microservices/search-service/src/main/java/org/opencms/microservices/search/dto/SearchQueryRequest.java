package org.opencms.microservices.search.dto;

import java.util.List;
import java.util.Map;

public class SearchQueryRequest {

    private String query;
    private String indexName;
    private List<String> fields;
    private Map<String, String> filters;
    private String sortField;
    private String sortOrder;
    private int start;
    private int rows;
    private boolean highlighting;

    public SearchQueryRequest() {
        this.start = 0;
        this.rows = 10;
        this.sortOrder = "desc";
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public String getIndexName() {
        return indexName;
    }

    public void setIndexName(String indexName) {
        this.indexName = indexName;
    }

    public List<String> getFields() {
        return fields;
    }

    public void setFields(List<String> fields) {
        this.fields = fields;
    }

    public Map<String, String> getFilters() {
        return filters;
    }

    public void setFilters(Map<String, String> filters) {
        this.filters = filters;
    }

    public String getSortField() {
        return sortField;
    }

    public void setSortField(String sortField) {
        this.sortField = sortField;
    }

    public String getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(String sortOrder) {
        this.sortOrder = sortOrder;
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

    public boolean isHighlighting() {
        return highlighting;
    }

    public void setHighlighting(boolean highlighting) {
        this.highlighting = highlighting;
    }
}
