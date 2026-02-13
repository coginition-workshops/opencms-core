package org.opencms.microservices.content.dto;

import jakarta.validation.constraints.NotBlank;

public class CopyMoveRequest {

    @NotBlank
    private String destinationPath;

    private boolean overwrite;

    public String getDestinationPath() { return destinationPath; }
    public void setDestinationPath(String destinationPath) { this.destinationPath = destinationPath; }
    public boolean isOverwrite() { return overwrite; }
    public void setOverwrite(boolean overwrite) { this.overwrite = overwrite; }
}
