package org.opencms.microservices.content.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_resource_locks")
public class CmsResourceLockEntity {

    @Id
    @Column(name = "resource_path", length = 1024)
    private String resourcePath;

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "project_id", length = 36)
    private String projectId;

    @Column(name = "lock_type")
    private Integer lockType;

    @Column(name = "lock_time")
    private Long lockTime;

    public String getResourcePath() { return resourcePath; }
    public void setResourcePath(String resourcePath) { this.resourcePath = resourcePath; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }
    public Integer getLockType() { return lockType; }
    public void setLockType(Integer lockType) { this.lockType = lockType; }
    public Long getLockTime() { return lockTime; }
    public void setLockTime(Long lockTime) { this.lockTime = lockTime; }
}
