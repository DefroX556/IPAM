package com.ipam.service;

import com.ipam.dto.SubnetRequest;
import com.ipam.exception.BadRequestException;
import com.ipam.exception.ConflictException;
import com.ipam.exception.ResourceNotFoundException;
import com.ipam.model.Subnet;
import com.ipam.repository.IpAddressRepository;
import com.ipam.repository.SubnetRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubnetServiceTest {

    @Mock
    private SubnetRepository subnetRepository;

    @Mock
    private IpAddressRepository ipAddressRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private SubnetService subnetService;

    @Test
    void testCreateSubnet_Success() {
        SubnetRequest request = new SubnetRequest("192.168.1.0/24", "Test subnet", "prod");

        when(subnetRepository.existsByCidr("192.168.1.0/24")).thenReturn(false);
        when(subnetRepository.findAll()).thenReturn(Collections.emptyList());
        when(subnetRepository.save(any(Subnet.class))).thenAnswer(invocation -> {
            Subnet s = invocation.getArgument(0);
            s.setId(1L);
            return s;
        });

        Subnet result = subnetService.createSubnet(request);

        assertNotNull(result);
        assertEquals("192.168.1.0/24", result.getCidr());
        assertEquals("192.168.1.0", result.getNetworkAddress());
        assertEquals("192.168.1.255", result.getBroadcastAddress());
        assertEquals(254, result.getTotalIps());
        verify(auditService).logSubnetAction(eq("CREATE_SUBNET"), eq("192.168.1.0/24"), eq(1L), anyString());
    }

    @Test
    void testCreateSubnet_InvalidCidr() {
        SubnetRequest request = new SubnetRequest("192.168.1.1/24", "Bad", null);

        assertThrows(BadRequestException.class, () -> subnetService.createSubnet(request));
    }

    @Test
    void testCreateSubnet_DuplicateCidr() {
        SubnetRequest request = new SubnetRequest("192.168.1.0/24", "Dup", null);
        when(subnetRepository.existsByCidr("192.168.1.0/24")).thenReturn(true);

        assertThrows(ConflictException.class, () -> subnetService.createSubnet(request));
    }

    @Test
    void testCreateSubnet_OverlappingCidr() {
        SubnetRequest request = new SubnetRequest("192.168.0.0/16", "Big", null);

        Subnet existing = new Subnet();
        existing.setCidr("192.168.1.0/24");

        when(subnetRepository.existsByCidr("192.168.0.0/16")).thenReturn(false);
        when(subnetRepository.findAll()).thenReturn(Collections.singletonList(existing));

        assertThrows(ConflictException.class, () -> subnetService.createSubnet(request));
    }

    @Test
    void testGetSubnetById_NotFound() {
        when(subnetRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> subnetService.getSubnetById(999L));
    }

    @Test
    void testDeleteSubnet_WithAllocatedIps() {
        Subnet subnet = new Subnet();
        subnet.setId(1L);
        subnet.setCidr("192.168.1.0/24");

        when(subnetRepository.findById(1L)).thenReturn(Optional.of(subnet));
        when(ipAddressRepository.countBySubnetIdAndStatus(eq(1L), any())).thenReturn(5);

        assertThrows(ConflictException.class, () -> subnetService.deleteSubnet(1L));
    }
}
