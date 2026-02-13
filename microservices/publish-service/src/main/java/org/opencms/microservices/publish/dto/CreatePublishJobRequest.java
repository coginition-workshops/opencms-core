package org.opencms.microservices.publish.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public class CreatePublishJobRequest {

    private String projectId;

    @NotEmpty
    private List<String> resourcePaths;

    private boolean publishSubResources;

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }
    public List<String> getResourcePaths() { return resourcePaths; }
    public void setResourcePaths(List<String> resourcePaths) { this.resourcePaths = resourcePaths; }
    public boolean isPublishSubResources() { return publishSubResources; }
    public void setPublishSubResources(boolean publishSubResources) { this.publishSubResources = publishSubResources; }
}
