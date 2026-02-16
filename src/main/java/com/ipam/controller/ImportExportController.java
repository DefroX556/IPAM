package com.ipam.controller;

import com.ipam.dto.IpAllocationRequest;
import com.ipam.exception.BadRequestException;
import com.ipam.model.IpAddress;
import com.ipam.model.Subnet;
import com.ipam.model.WebhookConfig;
import com.ipam.repository.IpAddressRepository;
import com.ipam.repository.SubnetRepository;
import com.ipam.service.IpAddressService;
import com.ipam.service.SubnetService;
import com.ipam.service.WebhookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Tag(name = "Import/Export & Webhooks", description = "CSV import/export and webhook management")
public class ImportExportController {

    private final SubnetRepository subnetRepository;
    private final IpAddressRepository ipAddressRepository;
    private final IpAddressService ipAddressService;
    private final SubnetService subnetService;
    private final WebhookService webhookService;

    public ImportExportController(SubnetRepository subnetRepository,
            IpAddressRepository ipAddressRepository,
            IpAddressService ipAddressService,
            SubnetService subnetService,
            WebhookService webhookService) {
        this.subnetRepository = subnetRepository;
        this.ipAddressRepository = ipAddressRepository;
        this.ipAddressService = ipAddressService;
        this.subnetService = subnetService;
        this.webhookService = webhookService;
    }

    @PostMapping(value = "/import/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import IP inventory from CSV", description = "CSV format: ip_address,subnet_cidr,hostname,mac_address,device_type,owner")
    public ResponseEntity<Map<String, Object>> importCsv(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new BadRequestException("File is empty");
        }

        int imported = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();

        try (CSVParser parser = new CSVParser(
                new InputStreamReader(file.getInputStream()),
                CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build())) {

            for (CSVRecord record : parser) {
                try {
                    String subnetCidr = record.get("subnet_cidr");
                    Subnet subnet = subnetRepository.findByCidr(subnetCidr)
                            .orElseThrow(() -> new RuntimeException("Subnet not found: " + subnetCidr));

                    IpAllocationRequest request = new IpAllocationRequest();
                    request.setSpecificIp(record.get("ip_address"));
                    request.setHostname(record.get("hostname"));
                    request.setMacAddress(record.get("mac_address"));
                    request.setDeviceType(record.get("device_type"));
                    request.setOwner(record.get("owner"));

                    ipAddressService.allocateSpecific(subnet.getId(), request);
                    imported++;
                } catch (Exception e) {
                    failed++;
                    errors.add("Row " + record.getRecordNumber() + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            throw new BadRequestException("Failed to parse CSV: " + e.getMessage());
        }

        Map<String, Object> result = new HashMap<>();
        result.put("imported", imported);
        result.put("failed", failed);
        result.put("errors", errors);
        return ResponseEntity.ok(result);
    }

    @GetMapping(value = "/export/csv", produces = "text/csv")
    @Operation(summary = "Export IP inventory as CSV")
    public ResponseEntity<String> exportCsv() {
        try {
            StringWriter writer = new StringWriter();
            CSVPrinter printer = new CSVPrinter(writer,
                    CSVFormat.DEFAULT.builder()
                            .setHeader("ip_address", "subnet_cidr", "status", "hostname",
                                    "mac_address", "device_type", "owner", "allocated_at")
                            .build());

            List<IpAddress> allIps = ipAddressRepository.findAll();
            for (IpAddress ip : allIps) {
                printer.printRecord(
                        ip.getIpAddress(),
                        ip.getSubnet().getCidr(),
                        ip.getStatus(),
                        ip.getHostname(),
                        ip.getMacAddress(),
                        ip.getDeviceType(),
                        ip.getOwner(),
                        ip.getAllocatedAt());
            }

            printer.flush();

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=ip_inventory.csv")
                    .contentType(MediaType.parseMediaType("text/csv"))
                    .body(writer.toString());
        } catch (Exception e) {
            throw new RuntimeException("Failed to export CSV: " + e.getMessage());
        }
    }

    @GetMapping("/export/json")
    @Operation(summary = "Export IP inventory as JSON")
    public ResponseEntity<List<Map<String, Object>>> exportJson() {
        List<IpAddress> allIps = ipAddressRepository.findAll();
        List<Map<String, Object>> result = new ArrayList<>();

        for (IpAddress ip : allIps) {
            Map<String, Object> row = new HashMap<>();
            row.put("ip_address", ip.getIpAddress());
            row.put("subnet_cidr", ip.getSubnet().getCidr());
            row.put("status", ip.getStatus());
            row.put("hostname", ip.getHostname());
            row.put("mac_address", ip.getMacAddress());
            row.put("device_type", ip.getDeviceType());
            row.put("owner", ip.getOwner());
            row.put("allocated_at", ip.getAllocatedAt());
            result.add(row);
        }

        return ResponseEntity.ok(result);
    }

    // ======= Webhook Management =======

    @PostMapping("/webhooks")
    @Operation(summary = "Register webhook", description = "Register a webhook for IP events (IP_ALLOCATED, IP_DEALLOCATED, ALL)")
    public ResponseEntity<WebhookConfig> createWebhook(@RequestBody WebhookConfig config) {
        return ResponseEntity.ok(webhookService.createWebhook(config));
    }

    @GetMapping("/webhooks")
    @Operation(summary = "List webhooks")
    public ResponseEntity<List<WebhookConfig>> listWebhooks() {
        return ResponseEntity.ok(webhookService.getAllWebhooks());
    }

    @DeleteMapping("/webhooks/{id}")
    @Operation(summary = "Delete webhook")
    public ResponseEntity<Void> deleteWebhook(@PathVariable Long id) {
        webhookService.deleteWebhook(id);
        return ResponseEntity.noContent().build();
    }
}
