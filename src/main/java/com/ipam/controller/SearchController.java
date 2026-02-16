package com.ipam.controller;

import com.ipam.dto.SubnetResponse;
import com.ipam.model.IpAddress;
import com.ipam.service.IpAddressService;
import com.ipam.service.SubnetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/search")
@Tag(name = "Search & Filtering", description = "Search IPs and subnets with advanced filters")
public class SearchController {

    private final IpAddressService ipAddressService;
    private final SubnetService subnetService;

    public SearchController(IpAddressService ipAddressService, SubnetService subnetService) {
        this.ipAddressService = ipAddressService;
        this.subnetService = subnetService;
    }

    @GetMapping("/ips")
    @Operation(summary = "Search IP addresses", description = "Search IPs by hostname, MAC address, device type, or owner")
    public ResponseEntity<Page<IpAddress>> searchIps(
            @RequestParam(required = false) String hostname,
            @RequestParam(required = false) String macAddress,
            @RequestParam(required = false) String deviceType,
            @RequestParam(required = false) String owner,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(ipAddressService.searchIps(hostname, macAddress, deviceType, owner, pageable));
    }

    @GetMapping("/networks")
    @Operation(summary = "Filter subnets", description = "Filter subnets by tag, description, with pagination")
    public ResponseEntity<Page<SubnetResponse>> filterNetworks(
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) Double utilizationMin,
            @RequestParam(required = false) Double utilizationMax,
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity
                .ok(subnetService.filterSubnets(tag, description, utilizationMin, utilizationMax, pageable));
    }

    @GetMapping("/lookup")
    @Operation(summary = "IP lookup", description = "Find which subnet an IP address belongs to")
    public ResponseEntity<SubnetResponse> lookupIp(@RequestParam String ip) {
        return ResponseEntity.ok(subnetService.findSubnetForIp(ip));
    }
}
