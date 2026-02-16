package com.ipam.service;

import com.ipam.dto.SubnetRequest;
import com.ipam.dto.SubnetResponse;
import com.ipam.exception.BadRequestException;
import com.ipam.exception.ConflictException;
import com.ipam.exception.ResourceNotFoundException;
import com.ipam.model.IpAddress;
import com.ipam.model.Subnet;
import com.ipam.repository.IpAddressRepository;
import com.ipam.repository.SubnetRepository;
import com.ipam.util.CidrUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SubnetService {

    private final SubnetRepository subnetRepository;
    private final IpAddressRepository ipAddressRepository;
    private final AuditService auditService;

    public SubnetService(SubnetRepository subnetRepository,
            IpAddressRepository ipAddressRepository,
            AuditService auditService) {
        this.subnetRepository = subnetRepository;
        this.ipAddressRepository = ipAddressRepository;
        this.auditService = auditService;
    }

    /**
     * Create a new subnet from CIDR notation.
     * Validates CIDR format and checks for overlaps with existing subnets.
     */
    @Transactional
    public Subnet createSubnet(SubnetRequest request) {
        String cidr = request.getCidr().trim();

        // Validate CIDR
        if (!CidrUtil.isValidCidr(cidr)) {
            throw new BadRequestException("Invalid CIDR notation: " + cidr +
                    ". The IP must be the network address for the given prefix. " +
                    "Example: 192.168.1.0/24");
        }

        // Check if subnet already exists
        if (subnetRepository.existsByCidr(cidr)) {
            throw new ConflictException("Subnet " + cidr + " already exists");
        }

        // Check for overlaps with existing subnets
        List<Subnet> allSubnets = subnetRepository.findAll();
        for (Subnet existing : allSubnets) {
            if (CidrUtil.doSubnetsOverlap(cidr, existing.getCidr())) {
                throw new ConflictException("Subnet " + cidr + " overlaps with existing subnet " + existing.getCidr());
            }
        }

        // Create subnet entity with calculated values
        Subnet subnet = new Subnet();
        subnet.setCidr(cidr);
        subnet.setNetworkAddress(CidrUtil.getNetworkAddress(cidr));
        subnet.setBroadcastAddress(CidrUtil.getBroadcastAddress(cidr));
        subnet.setFirstUsableIp(CidrUtil.getFirstUsableIp(cidr));
        subnet.setLastUsableIp(CidrUtil.getLastUsableIp(cidr));
        subnet.setTotalIps(CidrUtil.getTotalUsableIps(cidr));
        subnet.setDescription(request.getDescription());
        subnet.setTags(request.getTags());

        Subnet saved = subnetRepository.save(subnet);

        auditService.logSubnetAction("CREATE_SUBNET", cidr, saved.getId(),
                "Created subnet " + cidr + " with " + saved.getTotalIps() + " usable IPs");

        return saved;
    }

    /**
     * Get all subnets with pagination.
     */
    public Page<SubnetResponse> getAllSubnets(Pageable pageable) {
        return subnetRepository.findAll(pageable).map(this::toResponse);
    }

    /**
     * Get a single subnet by ID with utilization statistics.
     */
    public SubnetResponse getSubnetById(Long id) {
        Subnet subnet = subnetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subnet not found with id: " + id));
        return toResponse(subnet);
    }

    /**
     * Get the raw Subnet entity.
     */
    public Subnet getSubnetEntity(Long id) {
        return subnetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subnet not found with id: " + id));
    }

    /**
     * Update subnet metadata (description, tags).
     */
    @Transactional
    public Subnet updateSubnet(Long id, SubnetRequest request) {
        Subnet subnet = subnetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subnet not found with id: " + id));

        if (request.getDescription() != null) {
            subnet.setDescription(request.getDescription());
        }
        if (request.getTags() != null) {
            subnet.setTags(request.getTags());
        }

        Subnet updated = subnetRepository.save(subnet);

        auditService.logSubnetAction("UPDATE_SUBNET", subnet.getCidr(), id,
                "Updated subnet metadata");

        return updated;
    }

    /**
     * Delete a subnet. Only allowed if no IPs are currently allocated.
     */
    @Transactional
    public void deleteSubnet(Long id) {
        Subnet subnet = subnetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Subnet not found with id: " + id));

        int allocatedCount = ipAddressRepository.countBySubnetIdAndStatus(id, IpAddress.IpStatus.ALLOCATED);
        if (allocatedCount > 0) {
            throw new ConflictException("Cannot delete subnet " + subnet.getCidr() +
                    ": " + allocatedCount + " IP(s) are still allocated. Release all IPs first.");
        }

        // Delete any AVAILABLE IP records
        ipAddressRepository.deleteAllBySubnetId(id);

        String cidr = subnet.getCidr();
        subnetRepository.delete(subnet);

        auditService.logSubnetAction("DELETE_SUBNET", cidr, id, "Deleted subnet " + cidr);
    }

    /**
     * Search/filter subnets by tags and description with pagination.
     */
    /**
     * Search/filter subnets by tags, description, and utilization with pagination.
     */
    public Page<SubnetResponse> filterSubnets(String tag, String description, Double minUtil, Double maxUtil,
            Pageable pageable) {
        if (minUtil != null || maxUtil != null) {
            return subnetRepository.findWithUtilizationFilter(minUtil, maxUtil, tag, description, pageable)
                    .map(this::toResponse);
        }
        return subnetRepository.findByFilters(tag, description, pageable).map(this::toResponse);
    }

    /**
     * Find which subnet an IP address belongs to.
     */
    public SubnetResponse findSubnetForIp(String ipAddress) {
        if (!CidrUtil.isValidIpv4(ipAddress)) {
            throw new BadRequestException("Invalid IPv4 address: " + ipAddress);
        }

        List<Subnet> allSubnets = subnetRepository.findAll();
        for (Subnet subnet : allSubnets) {
            if (CidrUtil.isIpInSubnet(ipAddress, subnet.getCidr())) {
                return toResponse(subnet);
            }
        }

        throw new ResourceNotFoundException("No subnet found containing IP: " + ipAddress);
    }

    /**
     * Convert a Subnet entity to a SubnetResponse DTO with utilization stats.
     */
    private SubnetResponse toResponse(Subnet subnet) {
        SubnetResponse response = new SubnetResponse();
        response.setId(subnet.getId());
        response.setCidr(subnet.getCidr());
        response.setNetworkAddress(subnet.getNetworkAddress());
        response.setBroadcastAddress(subnet.getBroadcastAddress());
        response.setFirstUsableIp(subnet.getFirstUsableIp());
        response.setLastUsableIp(subnet.getLastUsableIp());
        response.setTotalIps(subnet.getTotalIps());
        response.setDescription(subnet.getDescription());
        response.setTags(subnet.getTags());
        response.setCreatedAt(subnet.getCreatedAt());
        response.setUpdatedAt(subnet.getUpdatedAt());

        // Calculate utilization
        int allocatedCount = ipAddressRepository.countBySubnetIdAndStatus(subnet.getId(), IpAddress.IpStatus.ALLOCATED);
        response.setUsedIps(allocatedCount);
        response.setAvailableIps(subnet.getTotalIps() - allocatedCount);
        if (subnet.getTotalIps() > 0) {
            response.setUtilizationPercentage(
                    Math.round((double) allocatedCount / subnet.getTotalIps() * 10000.0) / 100.0);
        } else {
            response.setUtilizationPercentage(0.0);
        }

        return response;
    }
}
