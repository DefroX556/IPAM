package com.ipam.service;

import com.ipam.dto.IpAllocationRequest;
import com.ipam.exception.BadRequestException;
import com.ipam.exception.ConflictException;
import com.ipam.exception.ResourceNotFoundException;
import com.ipam.model.IpAddress;
import com.ipam.model.IpAddress.IpStatus;
import com.ipam.model.Subnet;
import com.ipam.repository.IpAddressRepository;
import com.ipam.util.CidrUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class IpAddressService {

    private final IpAddressRepository ipAddressRepository;
    private final SubnetService subnetService;
    private final AuditService auditService;
    private final WebhookService webhookService;
    private final DnsService dnsService;

    public IpAddressService(IpAddressRepository ipAddressRepository,
            SubnetService subnetService,
            AuditService auditService,
            WebhookService webhookService,
            DnsService dnsService) {
        this.ipAddressRepository = ipAddressRepository;
        this.subnetService = subnetService;
        this.auditService = auditService;
        this.webhookService = webhookService;
        this.dnsService = dnsService;
    }

    /**
     * Allocate the next available IP from a subnet.
     */
    @Transactional
    public IpAddress allocateNextAvailable(Long subnetId, IpAllocationRequest request) {
        Subnet subnet = subnetService.getSubnetEntity(subnetId);
        String cidr = subnet.getCidr();

        // Get all currently allocated/reserved IPs for this subnet
        Set<String> usedIps = ipAddressRepository.findBySubnetId(subnetId)
                .stream()
                .filter(ip -> ip.getStatus() != IpStatus.AVAILABLE)
                .map(IpAddress::getIpAddress)
                .collect(Collectors.toSet());

        // Find the next available IP
        String firstIp = CidrUtil.getFirstUsableIp(cidr);
        String lastIp = CidrUtil.getLastUsableIp(cidr);
        long firstLong = CidrUtil.ipToLong(firstIp);
        long lastLong = CidrUtil.ipToLong(lastIp);

        // Skip the gateway (first usable IP) for allocation
        int prefix = CidrUtil.getPrefix(cidr);
        if (prefix < 31) {
            firstLong++; // Skip gateway
        }

        for (long ipLong = firstLong; ipLong <= lastLong; ipLong++) {
            String candidateIp = CidrUtil.longToIp(ipLong);
            if (!usedIps.contains(candidateIp)) {
                return allocateIp(subnet, candidateIp, request);
            }
        }

        throw new ConflictException("No available IPs in subnet " + cidr + ". Subnet is fully allocated.");
    }

    /**
     * Allocate a specific IP address in a subnet.
     */
    @Transactional
    public IpAddress allocateSpecific(Long subnetId, IpAllocationRequest request) {
        if (request.getSpecificIp() == null || request.getSpecificIp().isBlank()) {
            throw new BadRequestException("specificIp is required for specific IP allocation");
        }

        Subnet subnet = subnetService.getSubnetEntity(subnetId);
        String ip = request.getSpecificIp().trim();
        String cidr = subnet.getCidr();

        // Validate the IP
        if (!CidrUtil.isValidIpv4(ip)) {
            throw new BadRequestException("Invalid IPv4 address: " + ip);
        }

        // Check if IP belongs to the subnet
        if (!CidrUtil.isIpInSubnet(ip, cidr)) {
            throw new BadRequestException("IP " + ip + " does not belong to subnet " + cidr);
        }

        // Check if it's a reserved address (network/broadcast)
        String networkAddr = CidrUtil.getNetworkAddress(cidr);
        String broadcastAddr = CidrUtil.getBroadcastAddress(cidr);
        if (ip.equals(networkAddr)) {
            throw new BadRequestException("Cannot allocate network address: " + ip);
        }
        if (ip.equals(broadcastAddr)) {
            throw new BadRequestException("Cannot allocate broadcast address: " + ip);
        }

        // Check if already allocated
        Optional<IpAddress> existing = ipAddressRepository.findBySubnetIdAndIpAddress(subnetId, ip);
        if (existing.isPresent() && existing.get().getStatus() == IpStatus.ALLOCATED) {
            throw new ConflictException("IP " + ip + " is already allocated in subnet " + cidr);
        }

        return allocateIp(subnet, ip, request);
    }

    /**
     * Bulk allocate multiple IPs from a subnet.
     */
    @Transactional
    public List<IpAddress> bulkAllocate(Long subnetId, IpAllocationRequest request) {
        int count = request.getCount() != null ? request.getCount() : 1;
        if (count < 1 || count > 256) {
            throw new BadRequestException("Count must be between 1 and 256");
        }

        List<IpAddress> allocated = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            IpAllocationRequest singleRequest = new IpAllocationRequest();
            singleRequest.setHostname(request.getHostname() != null ? request.getHostname() + "-" + (i + 1) : null);
            singleRequest.setMacAddress(null); // MAC should be unique per allocation
            singleRequest.setDeviceType(request.getDeviceType());
            singleRequest.setOwner(request.getOwner());
            allocated.add(allocateNextAvailable(subnetId, singleRequest));
        }

        return allocated;
    }

    /**
     * Release/deallocate an IP address.
     */
    @Transactional
    public IpAddress releaseIp(Long ipId) {
        IpAddress ipAddress = ipAddressRepository.findById(ipId)
                .orElseThrow(() -> new ResourceNotFoundException("IP address not found with id: " + ipId));

        if (ipAddress.getStatus() != IpStatus.ALLOCATED) {
            throw new BadRequestException("IP " + ipAddress.getIpAddress() + " is not currently allocated (status: "
                    + ipAddress.getStatus() + ")");
        }

        ipAddress.setStatus(IpStatus.AVAILABLE);
        ipAddress.setReleasedAt(LocalDateTime.now());
        String hostname = ipAddress.getHostname();
        ipAddress.setHostname(null);
        ipAddress.setMacAddress(null);
        ipAddress.setDeviceType(null);
        ipAddress.setOwner(null);

        IpAddress released = ipAddressRepository.save(ipAddress);

        auditService.logIpAction("DEALLOCATE", released.getIpAddress(),
                released.getSubnet().getCidr(), released.getSubnet().getId(),
                null, null, null);

        webhookService.fireWebhookAsync("IP_DEALLOCATED", released);

        if (hostname != null) {
            dnsService.deleteARecord(hostname, released.getIpAddress());
        }

        return released;
    }

    /**
     * List all IPs in a subnet with pagination.
     */
    public Page<IpAddress> getIpsBySubnet(Long subnetId, Pageable pageable) {
        subnetService.getSubnetEntity(subnetId); // Validate subnet exists
        return ipAddressRepository.findBySubnetId(subnetId, pageable);
    }

    /**
     * Search IPs across all subnets.
     */
    public Page<IpAddress> searchIps(String hostname, String macAddress, String deviceType, String owner,
            Pageable pageable) {
        return ipAddressRepository.searchIpAddresses(hostname, macAddress, deviceType, owner, pageable);
    }

    /**
     * Internal method to allocate an IP and create the record.
     */
    private IpAddress allocateIp(Subnet subnet, String ip, IpAllocationRequest request) {
        // Check if record already exists
        Optional<IpAddress> existing = ipAddressRepository.findBySubnetIdAndIpAddress(subnet.getId(), ip);

        IpAddress ipAddress;
        if (existing.isPresent()) {
            ipAddress = existing.get();
        } else {
            ipAddress = new IpAddress();
            ipAddress.setSubnet(subnet);
            ipAddress.setIpAddress(ip);
        }

        ipAddress.setStatus(IpStatus.ALLOCATED);
        ipAddress.setHostname(request.getHostname());
        ipAddress.setMacAddress(request.getMacAddress());
        ipAddress.setDeviceType(request.getDeviceType());
        ipAddress.setOwner(request.getOwner());
        ipAddress.setAllocatedAt(LocalDateTime.now());
        ipAddress.setReleasedAt(null);

        IpAddress saved = ipAddressRepository.save(ipAddress);

        auditService.logIpAction("ALLOCATE", ip, subnet.getCidr(), subnet.getId(),
                request.getHostname(), request.getMacAddress(), request.getDeviceType());

        webhookService.fireWebhookAsync("IP_ALLOCATED", saved);

        if (request.getHostname() != null) {
            dnsService.createARecord(request.getHostname(), ip);
        }

        return saved;
    }
}
