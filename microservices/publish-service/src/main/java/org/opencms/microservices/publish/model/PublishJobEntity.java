package org.opencms.microservices.publish.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_publish_jobs")
public class PublishJobEntity {

    public enum JobState {
        QUEUED, RUNNING, FINISHED, ERROR, ABORTED
    }

    @Id
    @Column(name = "job_id", length = 36)
    private String jobId;

    @Column(name = "project_id", length = 36)
    private String projectId;

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "publish_tag")
    private Integer publishTag;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_state", nullable = false)
    private JobState jobState;

    @Column(name = "date_created")
    private Long dateCreated;

    @Column(name = "date_started")
    private Long dateStarted;

    @Column(name = "date_finished")
    private Long dateFinished;

    @Column(name = "resource_count")
    private Integer resourceCount;

    @Column(name = "error_message", length = 2048)
    private String errorMessage;

    @Column(name = "publish_report", columnDefinition = "TEXT")
    private String publishReport;

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }
    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public Integer getPublishTag() { return publishTag; }
    public void setPublishTag(Integer publishTag) { this.publishTag = publishTag; }
    public JobState getJobState() { return jobState; }
    public void setJobState(JobState jobState) { this.jobState = jobState; }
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
    public String getPublishReport() { return publishReport; }
    public void setPublishReport(String publishReport) { this.publishReport = publishReport; }
}
