package org.opencms.microservices.module.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;

public class InstallModuleRequest {

    @NotBlank
    private String moduleName;

    @NotBlank
    private String version;

    private String niceName;
    private String description;
    private String groupName;
    private String actionClass;
    private String authorName;
    private String authorEmail;
    private Map<String, String> parameters;
    private List<String> dependencies;
    private List<String> resources;

    public String getModuleName() { return moduleName; }
    public void setModuleName(String moduleName) { this.moduleName = moduleName; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getNiceName() { return niceName; }
    public void setNiceName(String niceName) { this.niceName = niceName; }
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
    public Map<String, String> getParameters() { return parameters; }
    public void setParameters(Map<String, String> parameters) { this.parameters = parameters; }
    public List<String> getDependencies() { return dependencies; }
    public void setDependencies(List<String> dependencies) { this.dependencies = dependencies; }
    public List<String> getResources() { return resources; }
    public void setResources(List<String> resources) { this.resources = resources; }
}
