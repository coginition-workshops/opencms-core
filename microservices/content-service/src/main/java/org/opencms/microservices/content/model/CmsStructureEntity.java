package org.opencms.microservices.content.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_offline_structure")
public class CmsStructureEntity {

    @Id
    @Column(name = "structure_id", length = 36)
    private String structureId;

    @Column(name = "resource_id", length = 36)
    private String resourceId;

    @Column(name = "resource_path", length = 1024)
    private String resourcePath;

    @Column(name = "structure_state")
    private Integer structureState;

    @Column(name = "date_released")
    private Long dateReleased;

    @Column(name = "date_expired")
    private Long dateExpired;

    @Column(name = "parent_id", length = 36)
    private String parentId;

    @Column(name = "structure_version")
    private Integer structureVersion;

    public String getStructureId() { return structureId; }
    public void setStructureId(String structureId) { this.structureId = structureId; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getResourcePath() { return resourcePath; }
    public void setResourcePath(String resourcePath) { this.resourcePath = resourcePath; }
    public Integer getStructureState() { return structureState; }
    public void setStructureState(Integer structureState) { this.structureState = structureState; }
    public Long getDateReleased() { return dateReleased; }
    public void setDateReleased(Long dateReleased) { this.dateReleased = dateReleased; }
    public Long getDateExpired() { return dateExpired; }
    public void setDateExpired(Long dateExpired) { this.dateExpired = dateExpired; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public Integer getStructureVersion() { return structureVersion; }
    public void setStructureVersion(Integer structureVersion) { this.structureVersion = structureVersion; }
}
