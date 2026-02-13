package org.opencms.microservices.site.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cms_site_aliases")
public class CmsSiteAliasEntity {

    @Id
    @Column(name = "alias_id", length = 36)
    private String aliasId;

    @Column(name = "site_id", length = 36, nullable = false)
    private String siteId;

    @Column(name = "alias_url", length = 255, nullable = false)
    private String aliasUrl;

    @Column(name = "redirect_mode", length = 20)
    private String redirectMode;

    public String getAliasId() { return aliasId; }
    public void setAliasId(String aliasId) { this.aliasId = aliasId; }
    public String getSiteId() { return siteId; }
    public void setSiteId(String siteId) { this.siteId = siteId; }
    public String getAliasUrl() { return aliasUrl; }
    public void setAliasUrl(String aliasUrl) { this.aliasUrl = aliasUrl; }
    public String getRedirectMode() { return redirectMode; }
    public void setRedirectMode(String redirectMode) { this.redirectMode = redirectMode; }
}
