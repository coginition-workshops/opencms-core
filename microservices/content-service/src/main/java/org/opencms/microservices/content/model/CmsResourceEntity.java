package org.opencms.microservices.content.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_offline_resources")
public class CmsResourceEntity {

    @Id
    @Column(name = "resource_id", length = 36)
    private String resourceId;

    @Column(name = "resource_type")
    private Integer resourceType;

    @Column(name = "resource_flags")
    private Integer resourceFlags;

    @Column(name = "date_created")
    private Long dateCreated;

    @Column(name = "date_lastmodified")
    private Long dateLastModified;

    @Column(name = "resource_state")
    private Integer resourceState;

    @Column(name = "resource_size")
    private Integer resourceSize;

    @Column(name = "user_created", length = 36)
    private String userCreated;

    @Column(name = "user_lastmodified", length = 36)
    private String userLastModified;

    @Column(name = "sibling_count")
    private Integer siblingCount;

    @Column(name = "date_content")
    private Long dateContent;

    @Column(name = "resource_version")
    private Integer resourceVersion;

    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public Integer getResourceType() { return resourceType; }
    public void setResourceType(Integer resourceType) { this.resourceType = resourceType; }
    public Integer getResourceFlags() { return resourceFlags; }
    public void setResourceFlags(Integer resourceFlags) { this.resourceFlags = resourceFlags; }
    public Long getDateCreated() { return dateCreated; }
    public void setDateCreated(Long dateCreated) { this.dateCreated = dateCreated; }
    public Long getDateLastModified() { return dateLastModified; }
    public void setDateLastModified(Long dateLastModified) { this.dateLastModified = dateLastModified; }
    public Integer getResourceState() { return resourceState; }
    public void setResourceState(Integer resourceState) { this.resourceState = resourceState; }
    public Integer getResourceSize() { return resourceSize; }
    public void setResourceSize(Integer resourceSize) { this.resourceSize = resourceSize; }
    public String getUserCreated() { return userCreated; }
    public void setUserCreated(String userCreated) { this.userCreated = userCreated; }
    public String getUserLastModified() { return userLastModified; }
    public void setUserLastModified(String userLastModified) { this.userLastModified = userLastModified; }
    public Integer getSiblingCount() { return siblingCount; }
    public void setSiblingCount(Integer siblingCount) { this.siblingCount = siblingCount; }
    public Long getDateContent() { return dateContent; }
    public void setDateContent(Long dateContent) { this.dateContent = dateContent; }
    public Integer getResourceVersion() { return resourceVersion; }
    public void setResourceVersion(Integer resourceVersion) { this.resourceVersion = resourceVersion; }
}
