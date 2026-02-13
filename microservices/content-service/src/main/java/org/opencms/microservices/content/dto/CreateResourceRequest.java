package org.opencms.microservices.content.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

public class CreateResourceRequest {

    @NotBlank
    private String path;

    @NotNull
    private Integer resourceType;

    private byte[] content;

    private Map<String, String> properties;

    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public Integer getResourceType() { return resourceType; }
    public void setResourceType(Integer resourceType) { this.resourceType = resourceType; }
    public byte[] getContent() { return content; }
    public void setContent(byte[] content) { this.content = content; }
    public Map<String, String> getProperties() { return properties; }
    public void setProperties(Map<String, String> properties) { this.properties = properties; }
}
