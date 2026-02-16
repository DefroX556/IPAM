package com.ipam.controller;

import com.ipam.dto.IpAllocationRequest;
import com.ipam.model.IpAddress;
import com.ipam.service.IpAddressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "IP Address Management", description = "IP allocation, deallocation, and tracking")
public class IpAddressController {

    private final IpAddressService ipAddressService;

    public IpAddressController(IpAddressService ipAddressService) {
        this.ipAddressService = ipAddressService;
    }

    @PostMapping("/subnets/{subnetId}/ips/allocate")
    @Operation(summary = "Allocate next available IP", description = "Automatically allocates the next available IP from the subnet")
    public ResponseEntity<IpAddress> allocateNextAvailable(
            @PathVariable Long subnetId,
            @RequestBody IpAllocationRequest request) {
        IpAddress allocated = ipAddressService.allocateNextAvailable(subnetId, request);
        return new ResponseEntity<>(allocated, HttpStatus.CREATED);
    }

    @PostMapping("/subnets/{subnetId}/ips/allocate-specific")
    @Operation(summary = "Allocate a specific IP", description = "Allocate a specific IP address if it's available")
    public ResponseEntity<IpAddress> allocateSpecific(
            @PathVariable Long subnetId,
            @RequestBody IpAllocationRequest request) {
        IpAddress allocated = ipAddressService.allocateSpecific(subnetId, request);
        return new ResponseEntity<>(allocated, HttpStatus.CREATED);
    }

    @PostMapping("/subnets/{subnetId}/ips/bulk-allocate")
    @Operation(summary = "Bulk allocate IPs", description = "Allocate multiple IPs at once (max 256)")
    public ResponseEntity<List<IpAddress>> bulkAllocate(
            @PathVariable Long subnetId,
            @RequestBody IpAllocationRequest request) {
        List<IpAddress> allocated = ipAddressService.bulkAllocate(subnetId, request);
        return new ResponseEntity<>(allocated, HttpStatus.CREATED);
    }

    @DeleteMapping("/ips/{ipId}/release")
    @Operation(summary = "Release/deallocate IP", description = "Release an allocated IP address back to the pool")
    public ResponseEntity<IpAddress> releaseIp(@PathVariable Long ipId) {
        return ResponseEntity.ok(ipAddressService.releaseIp(ipId));
    }

    @GetMapping("/subnets/{subnetId}/ips")
    @Operation(summary = "List IPs in subnet", description = "List all IP addresses in a subnet with their status")
    public ResponseEntity<Page<IpAddress>> getIpsBySubnet(
            @PathVariable Long subnetId,
            @PageableDefault(size = 50) Pageable pageable) {
        return ResponseEntity.ok(ipAddressService.getIpsBySubnet(subnetId, pageable));
    }
}
