package org.opencms.microservices.content.dto;

import java.util.Map;

public class ResourceDto {

    private String resourceId;
    private String structureId;
    private String path;
    private Integer resourceType;
    private Integer resourceState;
    private Integer resourceSize;
    private Long dateCreated;
    private Long dateLastModified;
    private Long dateReleased;
    private Long dateExpired;
    private String userCreated;
    private String userLastModified;
    private Integer version;
    private Map<String, String> properties;
    private boolean locked;
    private String lockedByUserId;

    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getStructureId() { return structureId; }
    public void setStructureId(String structureId) { this.structureId = structureId; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public Integer getResourceType() { return resourceType; }
    public void setResourceType(Integer resourceType) { this.resourceType = resourceType; }
    public Integer getResourceState() { return resourceState; }
    public void setResourceState(Integer resourceState) { this.resourceState = resourceState; }
    public Integer getResourceSize() { return resourceSize; }
    public void setResourceSize(Integer resourceSize) { this.resourceSize = resourceSize; }
    public Long getDateCreated() { return dateCreated; }
    public void setDateCreated(Long dateCreated) { this.dateCreated = dateCreated; }
    public Long getDateLastModified() { return dateLastModified; }
    public void setDateLastModified(Long dateLastModified) { this.dateLastModified = dateLastModified; }
    public Long getDateReleased() { return dateReleased; }
    public void setDateReleased(Long dateReleased) { this.dateReleased = dateReleased; }
    public Long getDateExpired() { return dateExpired; }
    public void setDateExpired(Long dateExpired) { this.dateExpired = dateExpired; }
    public String getUserCreated() { return userCreated; }
    public void setUserCreated(String userCreated) { this.userCreated = userCreated; }
    public String getUserLastModified() { return userLastModified; }
    public void setUserLastModified(String userLastModified) { this.userLastModified = userLastModified; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Map<String, String> getProperties() { return properties; }
    public void setProperties(Map<String, String> properties) { this.properties = properties; }
    public boolean isLocked() { return locked; }
    public void setLocked(boolean locked) { this.locked = locked; }
    public String getLockedByUserId() { return lockedByUserId; }
    public void setLockedByUserId(String lockedByUserId) { this.lockedByUserId = lockedByUserId; }
}
