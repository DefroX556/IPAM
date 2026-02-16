package com.ipam.service;

import com.ipam.dto.IpAllocationRequest;
import com.ipam.exception.BadRequestException;
import com.ipam.exception.ConflictException;
import com.ipam.exception.ResourceNotFoundException;
import com.ipam.model.IpAddress;
import com.ipam.model.IpAddress.IpStatus;
import com.ipam.model.Subnet;
import com.ipam.repository.IpAddressRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IpAddressServiceTest {

    @Mock
    private IpAddressRepository ipAddressRepository;

    @Mock
    private SubnetService subnetService;

    @Mock
    private AuditService auditService;

    @Mock
    private WebhookService webhookService;

    @Mock
    private DnsService dnsService;

    @InjectMocks
    private IpAddressService ipAddressService;

    private Subnet testSubnet;

    @BeforeEach
    void setUp() {
        testSubnet = new Subnet();
        testSubnet.setId(1L);
        testSubnet.setCidr("192.168.1.0/24");
        testSubnet.setNetworkAddress("192.168.1.0");
        testSubnet.setBroadcastAddress("192.168.1.255");
        testSubnet.setFirstUsableIp("192.168.1.1");
        testSubnet.setLastUsableIp("192.168.1.254");
        testSubnet.setTotalIps(254);
    }

    @Test
    void testAllocateNextAvailable_Success() {
        when(subnetService.getSubnetEntity(1L)).thenReturn(testSubnet);
        when(ipAddressRepository.findBySubnetId(1L)).thenReturn(Collections.emptyList());
        when(ipAddressRepository.findBySubnetIdAndIpAddress(eq(1L), anyString())).thenReturn(Optional.empty());
        when(ipAddressRepository.save(any(IpAddress.class))).thenAnswer(invocation -> {
            IpAddress ip = invocation.getArgument(0);
            ip.setId(1L);
            return ip;
        });

        IpAllocationRequest request = new IpAllocationRequest();
        request.setHostname("web-server-1");
        request.setOwner("devops");

        IpAddress result = ipAddressService.allocateNextAvailable(1L, request);

        assertNotNull(result);
        assertEquals("192.168.1.2", result.getIpAddress()); // Skips .1 (gateway)
        assertEquals(IpStatus.ALLOCATED, result.getStatus());
        assertEquals("web-server-1", result.getHostname());
    }

    @Test
    void testAllocateSpecific_Success() {
        when(subnetService.getSubnetEntity(1L)).thenReturn(testSubnet);
        when(ipAddressRepository.findBySubnetIdAndIpAddress(1L, "192.168.1.50")).thenReturn(Optional.empty());
        when(ipAddressRepository.save(any(IpAddress.class))).thenAnswer(invocation -> {
            IpAddress ip = invocation.getArgument(0);
            ip.setId(1L);
            return ip;
        });

        IpAllocationRequest request = new IpAllocationRequest();
        request.setSpecificIp("192.168.1.50");
        request.setHostname("db-server");

        IpAddress result = ipAddressService.allocateSpecific(1L, request);

        assertNotNull(result);
        assertEquals("192.168.1.50", result.getIpAddress());
    }

    @Test
    void testAllocateSpecific_IpNotInSubnet() {
        when(subnetService.getSubnetEntity(1L)).thenReturn(testSubnet);

        IpAllocationRequest request = new IpAllocationRequest();
        request.setSpecificIp("10.0.0.1");

        assertThrows(BadRequestException.class,
                () -> ipAddressService.allocateSpecific(1L, request));
    }

    @Test
    void testAllocateSpecific_NetworkAddress() {
        when(subnetService.getSubnetEntity(1L)).thenReturn(testSubnet);

        IpAllocationRequest request = new IpAllocationRequest();
        request.setSpecificIp("192.168.1.0");

        assertThrows(BadRequestException.class,
                () -> ipAddressService.allocateSpecific(1L, request));
    }

    @Test
    void testAllocateSpecific_AlreadyAllocated() {
        when(subnetService.getSubnetEntity(1L)).thenReturn(testSubnet);

        IpAddress existing = new IpAddress();
        existing.setIpAddress("192.168.1.50");
        existing.setStatus(IpStatus.ALLOCATED);

        when(ipAddressRepository.findBySubnetIdAndIpAddress(1L, "192.168.1.50"))
                .thenReturn(Optional.of(existing));

        IpAllocationRequest request = new IpAllocationRequest();
        request.setSpecificIp("192.168.1.50");

        assertThrows(ConflictException.class,
                () -> ipAddressService.allocateSpecific(1L, request));
    }

    @Test
    void testReleaseIp_Success() {
        IpAddress allocated = new IpAddress();
        allocated.setId(1L);
        allocated.setIpAddress("192.168.1.50");
        allocated.setStatus(IpStatus.ALLOCATED);
        allocated.setSubnet(testSubnet);

        when(ipAddressRepository.findById(1L)).thenReturn(Optional.of(allocated));
        when(ipAddressRepository.save(any(IpAddress.class))).thenAnswer(invocation -> invocation.getArgument(0));

        IpAddress result = ipAddressService.releaseIp(1L);

        assertEquals(IpStatus.AVAILABLE, result.getStatus());
        assertNotNull(result.getReleasedAt());
    }

    @Test
    void testReleaseIp_NotAllocated() {
        IpAddress available = new IpAddress();
        available.setId(1L);
        available.setStatus(IpStatus.AVAILABLE);

        when(ipAddressRepository.findById(1L)).thenReturn(Optional.of(available));

        assertThrows(BadRequestException.class, () -> ipAddressService.releaseIp(1L));
    }

    @Test
    void testReleaseIp_NotFound() {
        when(ipAddressRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> ipAddressService.releaseIp(999L));
    }

    @Test
    void testBulkAllocate_InvalidCount() {
        IpAllocationRequest request = new IpAllocationRequest();
        request.setCount(0);

        assertThrows(BadRequestException.class,
                () -> ipAddressService.bulkAllocate(1L, request));
    }
}
