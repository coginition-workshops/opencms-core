package org.opencms.microservices.site.dto;

public class SiteAliasDto {

    private String aliasId;
    private String aliasUrl;
    private String redirectMode;

    public String getAliasId() { return aliasId; }
    public void setAliasId(String aliasId) { this.aliasId = aliasId; }
    public String getAliasUrl() { return aliasUrl; }
    public void setAliasUrl(String aliasUrl) { this.aliasUrl = aliasUrl; }
    public String getRedirectMode() { return redirectMode; }
    public void setRedirectMode(String redirectMode) { this.redirectMode = redirectMode; }
}
