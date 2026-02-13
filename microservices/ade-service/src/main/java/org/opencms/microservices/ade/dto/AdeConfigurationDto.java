package org.opencms.microservices.ade.dto;

import java.util.List;
import java.util.Map;

public class AdeConfigurationDto {

    private String sitemapPath;
    private List<ResourceTypeConfig> resourceTypes;
    private List<FormatterConfig> formatters;
    private List<ModelPageConfig> modelPages;
    private Map<String, Object> properties;

    public String getSitemapPath() { return sitemapPath; }
    public void setSitemapPath(String sitemapPath) { this.sitemapPath = sitemapPath; }
    public List<ResourceTypeConfig> getResourceTypes() { return resourceTypes; }
    public void setResourceTypes(List<ResourceTypeConfig> resourceTypes) { this.resourceTypes = resourceTypes; }
    public List<FormatterConfig> getFormatters() { return formatters; }
    public void setFormatters(List<FormatterConfig> formatters) { this.formatters = formatters; }
    public List<ModelPageConfig> getModelPages() { return modelPages; }
    public void setModelPages(List<ModelPageConfig> modelPages) { this.modelPages = modelPages; }
    public Map<String, Object> getProperties() { return properties; }
    public void setProperties(Map<String, Object> properties) { this.properties = properties; }

    public static class ResourceTypeConfig {
        private String typeName;
        private String displayName;
        private boolean enabled;
        private String folder;

        public String getTypeName() { return typeName; }
        public void setTypeName(String typeName) { this.typeName = typeName; }
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public String getFolder() { return folder; }
        public void setFolder(String folder) { this.folder = folder; }
    }

    public static class FormatterConfig {
        private String id;
        private String jspPath;
        private String containerType;
        private int minWidth;
        private int maxWidth;

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getJspPath() { return jspPath; }
        public void setJspPath(String jspPath) { this.jspPath = jspPath; }
        public String getContainerType() { return containerType; }
        public void setContainerType(String containerType) { this.containerType = containerType; }
        public int getMinWidth() { return minWidth; }
        public void setMinWidth(int minWidth) { this.minWidth = minWidth; }
        public int getMaxWidth() { return maxWidth; }
        public void setMaxWidth(int maxWidth) { this.maxWidth = maxWidth; }
    }

    public static class ModelPageConfig {
        private String path;
        private String title;
        private String description;
        private boolean isDefault;

        public String getPath() { return path; }
        public void setPath(String path) { this.path = path; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public boolean isDefault() { return isDefault; }
        public void setDefault(boolean aDefault) { isDefault = aDefault; }
    }
}
