package org.opencms.microservices.common.exception;

public class ResourceLockedException extends RuntimeException {

    private final String resourcePath;
    private final String lockedByUserId;

    public ResourceLockedException(String resourcePath, String lockedByUserId) {
        super("Resource is locked: " + resourcePath + " by user: " + lockedByUserId);
        this.resourcePath = resourcePath;
        this.lockedByUserId = lockedByUserId;
    }

    public String getResourcePath() {
        return resourcePath;
    }

    public String getLockedByUserId() {
        return lockedByUserId;
    }
}
