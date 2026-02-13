package org.opencms.microservices.publish.dto;

import java.util.List;

public class PublishJobDto {

    private String jobId;
    private String projectId;
    private String userId;
    private String jobState;
    private Long dateCreated;
    private Long dateStarted;
    private Long dateFinished;
    private Integer resourceCount;
    private String errorMessage;
    private List<PublishResourceDto> resources;

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }
    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getJobState() { return jobState; }
    public void setJobState(String jobState) { this.jobState = jobState; }
    public Long getDateCreated() { return dateCreated; }
    public void setDateCreated(Long dateCreated) { this.dateCreated = dateCreated; }
    public Long getDateStarted() { return dateStarted; }
    public void setDateStarted(Long dateStarted) { this.dateStarted = dateStarted; }
    public Long getDateFinished() { return dateFinished; }
    public void setDateFinished(Long dateFinished) { this.dateFinished = dateFinished; }
    public Integer getResourceCount() { return resourceCount; }
    public void setResourceCount(Integer resourceCount) { this.resourceCount = resourceCount; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public List<PublishResourceDto> getResources() { return resources; }
    public void setResources(List<PublishResourceDto> resources) { this.resources = resources; }
}
