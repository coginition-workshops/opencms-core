package org.opencms.microservices.ade.dto;

import java.util.List;
import java.util.Map;

public class SitemapEntryDto {

    private String id;
    private String path;
    private String title;
    private String resourceType;
    private boolean isFolder;
    private List<SitemapEntryDto> children;
    private Map<String, String> properties;
    private String navigationPosition;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }
    public boolean isFolder() { return isFolder; }
    public void setFolder(boolean folder) { isFolder = folder; }
    public List<SitemapEntryDto> getChildren() { return children; }
    public void setChildren(List<SitemapEntryDto> children) { this.children = children; }
    public Map<String, String> getProperties() { return properties; }
    public void setProperties(Map<String, String> properties) { this.properties = properties; }
    public String getNavigationPosition() { return navigationPosition; }
    public void setNavigationPosition(String navigationPosition) { this.navigationPosition = navigationPosition; }
}
