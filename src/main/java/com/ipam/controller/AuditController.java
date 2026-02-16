package com.ipam.controller;

import com.ipam.model.AuditLog;
import com.ipam.repository.AuditLogRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Audit Trail", description = "Track all IP allocation/deallocation events")
public class AuditController {

    private final AuditLogRepository auditLogRepository;

    public AuditController(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping("/ips/{address}/history")
    @Operation(summary = "IP history", description = "Get full allocation history for a specific IP address")
    public ResponseEntity<List<AuditLog>> getIpHistory(@PathVariable String address) {
        return ResponseEntity.ok(auditLogRepository.findByIpAddressOrderByTimestampDesc(address));
    }

    @GetMapping("/history")
    @Operation(summary = "Query audit history", description = "Query history with filters: subnetId, actionType, username, date range")
    public ResponseEntity<Page<AuditLog>> getHistory(
            @RequestParam(required = false) Long subnetId,
            @RequestParam(required = false) String actionType,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 50) Pageable pageable) {
        return ResponseEntity.ok(
                auditLogRepository.findByFiltersAdvanced(subnetId, actionType, username, startDate, endDate, pageable));
    }

    @GetMapping("/history/export")
    @Operation(summary = "Export audit history", description = "Export all audit history as JSON")
    public ResponseEntity<List<AuditLog>> exportHistory() {
        return ResponseEntity.ok(auditLogRepository.findAllByOrderByTimestampDesc());
    }

    @GetMapping(value = "/history/export/csv", produces = "text/csv")
    @Operation(summary = "Export audit history as CSV", description = "Export all audit history as CSV")
    public ResponseEntity<String> exportHistoryCsv() {
        try (java.io.StringWriter writer = new java.io.StringWriter();
                org.apache.commons.csv.CSVPrinter printer = new org.apache.commons.csv.CSVPrinter(writer,
                        org.apache.commons.csv.CSVFormat.DEFAULT.builder()
                                .setHeader("timestamp", "action_type", "requester", "ip_address", "subnet_cidr",
                                        "subnet_id", "details")
                                .build())) {

            List<AuditLog> logs = auditLogRepository.findAllByOrderByTimestampDesc();
            for (AuditLog log : logs) {
                printer.printRecord(
                        log.getTimestamp(),
                        log.getActionType(),
                        log.getRequester(),
                        log.getIpAddress(),
                        log.getSubnetCidr(),
                        log.getSubnetId(),
                        log.getDetails());
            }
            // Printer flush is auto-handled by close/try-with-resources usually, but flush
            // explicitly to writer just in case before toString
            printer.flush();

            return ResponseEntity.ok()
                    .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=audit_logs.csv")
                    .contentType(org.springframework.http.MediaType.parseMediaType("text/csv"))
                    .body(writer.toString());
        } catch (Exception e) {
            throw new RuntimeException("Failed to export CSV: " + e.getMessage());
        }
    }
}
