package com.ipam.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;

@Service
public class DnsService {

    private static final Logger log = LoggerFactory.getLogger(DnsService.class);
    private final ConcurrentHashMap<String, String> dnsRecords = new ConcurrentHashMap<>();

    /**
     * Create an A record in the mock DNS system.
     */
    public void createARecord(String hostname, String ipAddress) {
        if (hostname == null || hostname.isBlank()) {
            return;
        }

        // Simulate DNS propagation delay
        log.info("DNS: Creating A record for {} -> {}", hostname, ipAddress);
        dnsRecords.put(hostname, ipAddress);

        // In a real system, this would call an external API (Route53, Bind, etc.)
    }

    /**
     * Delete an A record from the mock DNS system.
     */
    public void deleteARecord(String hostname, String ipAddress) {
        if (hostname == null || hostname.isBlank()) {
            return;
        }

        log.info("DNS: Deleting A record for {} -> {}", hostname, ipAddress);
        dnsRecords.remove(hostname);
    }

    /**
     * Check if a record exists (for verification).
     */
    public boolean hasRecord(String hostname) {
        return dnsRecords.containsKey(hostname);
    }
}
