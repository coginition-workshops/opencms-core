package org.opencms.microservices.publish.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "cms_publish_resources")
@IdClass(PublishResourceEntity.PublishResourceKey.class)
public class PublishResourceEntity {

    @Id
    @Column(name = "job_id", length = 36)
    private String jobId;

    @Id
    @Column(name = "resource_id", length = 36)
    private String resourceId;

    @Column(name = "resource_path", length = 1024)
    private String resourcePath;

    @Column(name = "resource_state")
    private Integer resourceState;

    @Column(name = "publish_state")
    private Integer publishState;

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getResourcePath() { return resourcePath; }
    public void setResourcePath(String resourcePath) { this.resourcePath = resourcePath; }
    public Integer getResourceState() { return resourceState; }
    public void setResourceState(Integer resourceState) { this.resourceState = resourceState; }
    public Integer getPublishState() { return publishState; }
    public void setPublishState(Integer publishState) { this.publishState = publishState; }

    public static class PublishResourceKey implements Serializable {
        private String jobId;
        private String resourceId;

        public PublishResourceKey() {}

        public PublishResourceKey(String jobId, String resourceId) {
            this.jobId = jobId;
            this.resourceId = resourceId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            PublishResourceKey that = (PublishResourceKey) o;
            return Objects.equals(jobId, that.jobId) && Objects.equals(resourceId, that.resourceId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(jobId, resourceId);
        }
    }
}
