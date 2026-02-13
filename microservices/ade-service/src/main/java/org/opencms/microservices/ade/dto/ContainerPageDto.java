package org.opencms.microservices.ade.dto;

import java.util.List;
import java.util.Map;

public class ContainerPageDto {

    private String pageId;
    private String path;
    private String title;
    private List<ContainerDto> containers;
    private Map<String, Object> settings;

    public String getPageId() { return pageId; }
    public void setPageId(String pageId) { this.pageId = pageId; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public List<ContainerDto> getContainers() { return containers; }
    public void setContainers(List<ContainerDto> containers) { this.containers = containers; }
    public Map<String, Object> getSettings() { return settings; }
    public void setSettings(Map<String, Object> settings) { this.settings = settings; }

    public static class ContainerDto {
        private String name;
        private String type;
        private int maxElements;
        private List<ContainerElementDto> elements;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public int getMaxElements() { return maxElements; }
        public void setMaxElements(int maxElements) { this.maxElements = maxElements; }
        public List<ContainerElementDto> getElements() { return elements; }
        public void setElements(List<ContainerElementDto> elements) { this.elements = elements; }
    }

    public static class ContainerElementDto {
        private String clientId;
        private String resourcePath;
        private String resourceType;
        private String formatterId;
        private Map<String, String> settings;

        public String getClientId() { return clientId; }
        public void setClientId(String clientId) { this.clientId = clientId; }
        public String getResourcePath() { return resourcePath; }
        public void setResourcePath(String resourcePath) { this.resourcePath = resourcePath; }
        public String getResourceType() { return resourceType; }
        public void setResourceType(String resourceType) { this.resourceType = resourceType; }
        public String getFormatterId() { return formatterId; }
        public void setFormatterId(String formatterId) { this.formatterId = formatterId; }
        public Map<String, String> getSettings() { return settings; }
        public void setSettings(Map<String, String> settings) { this.settings = settings; }
    }
}
