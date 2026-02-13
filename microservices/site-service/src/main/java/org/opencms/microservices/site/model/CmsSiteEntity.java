package org.opencms.microservices.site.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_sites")
public class CmsSiteEntity {

    @Id
    @Column(name = "site_id", length = 36)
    private String siteId;

    @Column(name = "site_root", length = 255, nullable = false, unique = true)
    private String siteRoot;

    @Column(name = "title", length = 255)
    private String title;

    @Column(name = "server_url", length = 255)
    private String serverUrl;

    @Column(name = "secure_url", length = 255)
    private String secureUrl;

    @Column(name = "ssl_mode", length = 20)
    private String sslMode;

    @Column(name = "position")
    private Integer position;

    @Column(name = "error_page", length = 512)
    private String errorPage;

    @Column(name = "is_webserver")
    private Boolean isWebserver;

    @Column(name = "date_created")
    private Long dateCreated;

    @Column(name = "parameters", columnDefinition = "TEXT")
    private String parameters;

    public String getSiteId() { return siteId; }
    public void setSiteId(String siteId) { this.siteId = siteId; }
    public String getSiteRoot() { return siteRoot; }
    public void setSiteRoot(String siteRoot) { this.siteRoot = siteRoot; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getServerUrl() { return serverUrl; }
    public void setServerUrl(String serverUrl) { this.serverUrl = serverUrl; }
    public String getSecureUrl() { return secureUrl; }
    public void setSecureUrl(String secureUrl) { this.secureUrl = secureUrl; }
    public String getSslMode() { return sslMode; }
    public void setSslMode(String sslMode) { this.sslMode = sslMode; }
    public Integer getPosition() { return position; }
    public void setPosition(Integer position) { this.position = position; }
    public String getErrorPage() { return errorPage; }
    public void setErrorPage(String errorPage) { this.errorPage = errorPage; }
    public Boolean getIsWebserver() { return isWebserver; }
    public void setIsWebserver(Boolean isWebserver) { this.isWebserver = isWebserver; }
    public Long getDateCreated() { return dateCreated; }
    public void setDateCreated(Long dateCreated) { this.dateCreated = dateCreated; }
    public String getParameters() { return parameters; }
    public void setParameters(String parameters) { this.parameters = parameters; }
}
