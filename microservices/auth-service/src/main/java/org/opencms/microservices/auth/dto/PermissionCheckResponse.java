package org.opencms.microservices.auth.dto;

import java.util.Set;

public class PermissionCheckResponse {

    private String userId;
    private String resourcePath;
    private boolean permitted;
    private Set<String> grantedPermissions;
    private Set<String> deniedPermissions;

    public PermissionCheckResponse() {
    }

    public PermissionCheckResponse(String userId, String resourcePath, boolean permitted) {
        this.userId = userId;
        this.resourcePath = resourcePath;
        this.permitted = permitted;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getResourcePath() {
        return resourcePath;
    }

    public void setResourcePath(String resourcePath) {
        this.resourcePath = resourcePath;
    }

    public boolean isPermitted() {
        return permitted;
    }

    public void setPermitted(boolean permitted) {
        this.permitted = permitted;
    }

    public Set<String> getGrantedPermissions() {
        return grantedPermissions;
    }

    public void setGrantedPermissions(Set<String> grantedPermissions) {
        this.grantedPermissions = grantedPermissions;
    }

    public Set<String> getDeniedPermissions() {
        return deniedPermissions;
    }

    public void setDeniedPermissions(Set<String> deniedPermissions) {
        this.deniedPermissions = deniedPermissions;
    }
}
