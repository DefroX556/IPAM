package com.ipam.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class SubnetRequest {

    @NotBlank(message = "CIDR notation is required")
    @Pattern(regexp = "^([0-9]{1,3}\\.){3}[0-9]{1,3}/([0-9]|[1-2][0-9]|3[0-2])$", message = "Invalid CIDR notation. Expected format: x.x.x.x/prefix (e.g., 192.168.1.0/24)")
    private String cidr;

    private String description;
    private String tags;

    public SubnetRequest() {
    }

    public SubnetRequest(String cidr, String description, String tags) {
        this.cidr = cidr;
        this.description = description;
        this.tags = tags;
    }

    public String getCidr() {
        return cidr;
    }

    public void setCidr(String cidr) {
        this.cidr = cidr;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }
}
