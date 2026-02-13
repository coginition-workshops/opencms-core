package org.opencms.microservices.content.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_offline_contents")
public class CmsContentEntity {

    @Id
    @Column(name = "resource_id", length = 36)
    private String resourceId;

    @Lob
    @Column(name = "file_content")
    private byte[] fileContent;

    @Column(name = "publish_tag_from")
    private Integer publishTagFrom;

    @Column(name = "publish_tag_to")
    private Integer publishTagTo;

    @Column(name = "online_flag")
    private Integer onlineFlag;

    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public byte[] getFileContent() { return fileContent; }
    public void setFileContent(byte[] fileContent) { this.fileContent = fileContent; }
    public Integer getPublishTagFrom() { return publishTagFrom; }
    public void setPublishTagFrom(Integer publishTagFrom) { this.publishTagFrom = publishTagFrom; }
    public Integer getPublishTagTo() { return publishTagTo; }
    public void setPublishTagTo(Integer publishTagTo) { this.publishTagTo = publishTagTo; }
    public Integer getOnlineFlag() { return onlineFlag; }
    public void setOnlineFlag(Integer onlineFlag) { this.onlineFlag = onlineFlag; }
}
