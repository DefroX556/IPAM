package com.ipam.service;

import com.ipam.model.AuditLog;
import com.ipam.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void log(String actionType, String ipAddress, String subnetCidr, Long subnetId,
            String requester, String details, String hostname, String macAddress, String deviceType) {
        AuditLog log = new AuditLog();
        log.setActionType(actionType);
        log.setIpAddress(ipAddress);
        log.setSubnetCidr(subnetCidr);
        log.setSubnetId(subnetId);
        log.setRequester(requester);
        log.setDetails(details);
        log.setHostname(hostname);
        log.setMacAddress(macAddress);
        log.setDeviceType(deviceType);
        auditLogRepository.save(log);
    }

    public void logSubnetAction(String actionType, String subnetCidr, Long subnetId, String details) {
        log(actionType, null, subnetCidr, subnetId, "system", details, null, null, null);
    }

    public void logIpAction(String actionType, String ipAddress, String subnetCidr, Long subnetId,
            String hostname, String macAddress, String deviceType) {
        log(actionType, ipAddress, subnetCidr, subnetId, "system",
                actionType + " IP " + ipAddress + " in subnet " + subnetCidr,
                hostname, macAddress, deviceType);
    }
}
