package org.opencms.microservices.content.dto;

import java.util.Map;

public class UpdateResourceRequest {

    private byte[] content;
    private Map<String, String> properties;
    private Long dateReleased;
    private Long dateExpired;
    private Integer resourceFlags;

    public byte[] getContent() { return content; }
    public void setContent(byte[] content) { this.content = content; }
    public Map<String, String> getProperties() { return properties; }
    public void setProperties(Map<String, String> properties) { this.properties = properties; }
    public Long getDateReleased() { return dateReleased; }
    public void setDateReleased(Long dateReleased) { this.dateReleased = dateReleased; }
    public Long getDateExpired() { return dateExpired; }
    public void setDateExpired(Long dateExpired) { this.dateExpired = dateExpired; }
    public Integer getResourceFlags() { return resourceFlags; }
    public void setResourceFlags(Integer resourceFlags) { this.resourceFlags = resourceFlags; }
}
