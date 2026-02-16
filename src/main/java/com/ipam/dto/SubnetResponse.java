package com.ipam.dto;

import java.time.LocalDateTime;

public class SubnetResponse {
    private Long id;
    private String cidr;
    private String networkAddress;
    private String broadcastAddress;
    private String firstUsableIp;
    private String lastUsableIp;
    private Integer totalIps;
    private Integer usedIps;
    private Integer availableIps;
    private Double utilizationPercentage;
    private String description;
    private String tags;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public SubnetResponse() {
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCidr() {
        return cidr;
    }

    public void setCidr(String cidr) {
        this.cidr = cidr;
    }

    public String getNetworkAddress() {
        return networkAddress;
    }

    public void setNetworkAddress(String networkAddress) {
        this.networkAddress = networkAddress;
    }

    public String getBroadcastAddress() {
        return broadcastAddress;
    }

    public void setBroadcastAddress(String broadcastAddress) {
        this.broadcastAddress = broadcastAddress;
    }

    public String getFirstUsableIp() {
        return firstUsableIp;
    }

    public void setFirstUsableIp(String firstUsableIp) {
        this.firstUsableIp = firstUsableIp;
    }

    public String getLastUsableIp() {
        return lastUsableIp;
    }

    public void setLastUsableIp(String lastUsableIp) {
        this.lastUsableIp = lastUsableIp;
    }

    public Integer getTotalIps() {
        return totalIps;
    }

    public void setTotalIps(Integer totalIps) {
        this.totalIps = totalIps;
    }

    public Integer getUsedIps() {
        return usedIps;
    }

    public void setUsedIps(Integer usedIps) {
        this.usedIps = usedIps;
    }

    public Integer getAvailableIps() {
        return availableIps;
    }

    public void setAvailableIps(Integer availableIps) {
        this.availableIps = availableIps;
    }

    public Double getUtilizationPercentage() {
        return utilizationPercentage;
    }

    public void setUtilizationPercentage(Double utilizationPercentage) {
        this.utilizationPercentage = utilizationPercentage;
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

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
