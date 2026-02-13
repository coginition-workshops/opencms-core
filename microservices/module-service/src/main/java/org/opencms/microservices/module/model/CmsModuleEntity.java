package org.opencms.microservices.module.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_modules")
public class CmsModuleEntity {

    @Id
    @Column(name = "module_id", length = 36)
    private String moduleId;

    @Column(name = "module_name", length = 255, nullable = false, unique = true)
    private String moduleName;

    @Column(name = "nice_name", length = 255)
    private String niceName;

    @Column(name = "version", length = 20)
    private String version;

    @Column(name = "description", length = 1024)
    private String description;

    @Column(name = "group_name", length = 255)
    private String groupName;

    @Column(name = "action_class", length = 255)
    private String actionClass;

    @Column(name = "author_name", length = 128)
    private String authorName;

    @Column(name = "author_email", length = 128)
    private String authorEmail;

    @Column(name = "date_installed")
    private Long dateInstalled;

    @Column(name = "date_created")
    private Long dateCreated;

    @Column(name = "is_active")
    private Boolean isActive;

    @Column(name = "parameters", columnDefinition = "TEXT")
    private String parameters;

    @Column(name = "dependencies", columnDefinition = "TEXT")
    private String dependencies;

    @Column(name = "export_points", columnDefinition = "TEXT")
    private String exportPoints;

    @Column(name = "resources", columnDefinition = "TEXT")
    private String resources;

    public String getModuleId() { return moduleId; }
    public void setModuleId(String moduleId) { this.moduleId = moduleId; }
    public String getModuleName() { return moduleName; }
    public void setModuleName(String moduleName) { this.moduleName = moduleName; }
    public String getNiceName() { return niceName; }
    public void setNiceName(String niceName) { this.niceName = niceName; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }
    public String getActionClass() { return actionClass; }
    public void setActionClass(String actionClass) { this.actionClass = actionClass; }
    public String getAuthorName() { return authorName; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }
    public String getAuthorEmail() { return authorEmail; }
    public void setAuthorEmail(String authorEmail) { this.authorEmail = authorEmail; }
    public Long getDateInstalled() { return dateInstalled; }
    public void setDateInstalled(Long dateInstalled) { this.dateInstalled = dateInstalled; }
    public Long getDateCreated() { return dateCreated; }
    public void setDateCreated(Long dateCreated) { this.dateCreated = dateCreated; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    public String getParameters() { return parameters; }
    public void setParameters(String parameters) { this.parameters = parameters; }
    public String getDependencies() { return dependencies; }
    public void setDependencies(String dependencies) { this.dependencies = dependencies; }
    public String getExportPoints() { return exportPoints; }
    public void setExportPoints(String exportPoints) { this.exportPoints = exportPoints; }
    public String getResources() { return resources; }
    public void setResources(String resources) { this.resources = resources; }
}
