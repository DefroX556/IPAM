package com.ipam.controller;

import com.ipam.dto.SubnetRequest;
import com.ipam.dto.SubnetResponse;
import com.ipam.model.Subnet;
import com.ipam.service.SubnetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/subnets")
@Tag(name = "Subnet Management", description = "CRUD operations for network subnets")
public class SubnetController {

    private final SubnetService subnetService;

    public SubnetController(SubnetService subnetService) {
        this.subnetService = subnetService;
    }

    @PostMapping
    @Operation(summary = "Create a new subnet", description = "Create a subnet with CIDR notation (e.g., 192.168.1.0/24)")
    public ResponseEntity<Subnet> createSubnet(@Valid @RequestBody SubnetRequest request) {
        Subnet subnet = subnetService.createSubnet(request);
        return new ResponseEntity<>(subnet, HttpStatus.CREATED);
    }

    @GetMapping
    @Operation(summary = "List all subnets", description = "Get all subnets with pagination and utilization stats")
    public ResponseEntity<Page<SubnetResponse>> getAllSubnets(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(subnetService.getAllSubnets(pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get subnet details", description = "Get a single subnet with utilization statistics")
    public ResponseEntity<SubnetResponse> getSubnetById(@PathVariable Long id) {
        return ResponseEntity.ok(subnetService.getSubnetById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update subnet metadata", description = "Update description and tags of a subnet")
    public ResponseEntity<Subnet> updateSubnet(@PathVariable Long id, @RequestBody SubnetRequest request) {
        return ResponseEntity.ok(subnetService.updateSubnet(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete subnet", description = "Delete a subnet (only if no IPs are allocated)")
    public ResponseEntity<Void> deleteSubnet(@PathVariable Long id) {
        subnetService.deleteSubnet(id);
        return ResponseEntity.noContent().build();
    }
}
