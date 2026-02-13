package org.opencms.microservices.site.dto;

import java.util.List;

public class SiteDto {

    private String siteId;
    private String siteRoot;
    private String title;
    private String serverUrl;
    private String secureUrl;
    private String sslMode;
    private Integer position;
    private String errorPage;
    private Boolean isWebserver;
    private Long dateCreated;
    private List<SiteAliasDto> aliases;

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
    public List<SiteAliasDto> getAliases() { return aliases; }
    public void setAliases(List<SiteAliasDto> aliases) { this.aliases = aliases; }
}
