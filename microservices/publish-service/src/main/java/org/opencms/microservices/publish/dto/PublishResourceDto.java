package org.opencms.microservices.publish.dto;

public class PublishResourceDto {

    private String resourceId;
    private String resourcePath;
    private Integer resourceState;
    private Integer publishState;

    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getResourcePath() { return resourcePath; }
    public void setResourcePath(String resourcePath) { this.resourcePath = resourcePath; }
    public Integer getResourceState() { return resourceState; }
    public void setResourceState(Integer resourceState) { this.resourceState = resourceState; }
    public Integer getPublishState() { return publishState; }
    public void setPublishState(Integer publishState) { this.publishState = publishState; }
}
