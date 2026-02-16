package com.ipam.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CidrUtilTest {

    @Test
    void testValidCidr() {
        assertTrue(CidrUtil.isValidCidr("192.168.1.0/24"));
        assertTrue(CidrUtil.isValidCidr("10.0.0.0/8"));
        assertTrue(CidrUtil.isValidCidr("172.16.0.0/16"));
        assertTrue(CidrUtil.isValidCidr("192.168.1.0/32"));
    }

    @Test
    void testInvalidCidr() {
        assertFalse(CidrUtil.isValidCidr("192.168.1.1/24")); // Not a network address
        assertFalse(CidrUtil.isValidCidr("invalid"));
        assertFalse(CidrUtil.isValidCidr("256.0.0.0/8"));
        assertFalse(CidrUtil.isValidCidr("192.168.1.0/33"));
        assertFalse(CidrUtil.isValidCidr(null));
    }

    @Test
    void testNetworkAddress() {
        assertEquals("192.168.1.0", CidrUtil.getNetworkAddress("192.168.1.0/24"));
        assertEquals("10.0.0.0", CidrUtil.getNetworkAddress("10.0.0.0/8"));
    }

    @Test
    void testBroadcastAddress() {
        assertEquals("192.168.1.255", CidrUtil.getBroadcastAddress("192.168.1.0/24"));
        assertEquals("10.255.255.255", CidrUtil.getBroadcastAddress("10.0.0.0/8"));
    }

    @Test
    void testFirstUsableIp() {
        assertEquals("192.168.1.1", CidrUtil.getFirstUsableIp("192.168.1.0/24"));
        assertEquals("10.0.0.1", CidrUtil.getFirstUsableIp("10.0.0.0/8"));
    }

    @Test
    void testLastUsableIp() {
        assertEquals("192.168.1.254", CidrUtil.getLastUsableIp("192.168.1.0/24"));
        assertEquals("10.255.255.254", CidrUtil.getLastUsableIp("10.0.0.0/8"));
    }

    @Test
    void testTotalUsableIps() {
        assertEquals(254, CidrUtil.getTotalUsableIps("192.168.1.0/24"));
        assertEquals(65534, CidrUtil.getTotalUsableIps("172.16.0.0/16"));
        assertEquals(1, CidrUtil.getTotalUsableIps("10.0.0.0/32"));
        assertEquals(2, CidrUtil.getTotalUsableIps("10.0.0.0/31"));
    }

    @Test
    void testIpInSubnet() {
        assertTrue(CidrUtil.isIpInSubnet("192.168.1.100", "192.168.1.0/24"));
        assertTrue(CidrUtil.isIpInSubnet("192.168.1.1", "192.168.1.0/24"));
        assertFalse(CidrUtil.isIpInSubnet("192.168.2.1", "192.168.1.0/24"));
        assertFalse(CidrUtil.isIpInSubnet("10.0.0.1", "192.168.1.0/24"));
    }

    @Test
    void testSubnetOverlap() {
        // Same subnet
        assertTrue(CidrUtil.doSubnetsOverlap("192.168.1.0/24", "192.168.1.0/24"));
        // Overlapping subnets
        assertTrue(CidrUtil.doSubnetsOverlap("192.168.0.0/16", "192.168.1.0/24"));
        assertTrue(CidrUtil.doSubnetsOverlap("192.168.1.0/24", "192.168.0.0/16"));
        // Non-overlapping subnets
        assertFalse(CidrUtil.doSubnetsOverlap("192.168.1.0/24", "192.168.2.0/24"));
        assertFalse(CidrUtil.doSubnetsOverlap("10.0.0.0/8", "172.16.0.0/16"));
    }

    @Test
    void testIpToLongAndBack() {
        assertEquals("192.168.1.1", CidrUtil.longToIp(CidrUtil.ipToLong("192.168.1.1")));
        assertEquals("10.0.0.1", CidrUtil.longToIp(CidrUtil.ipToLong("10.0.0.1")));
        assertEquals("255.255.255.255", CidrUtil.longToIp(CidrUtil.ipToLong("255.255.255.255")));
        assertEquals("0.0.0.0", CidrUtil.longToIp(CidrUtil.ipToLong("0.0.0.0")));
    }

    @Test
    void testIsReservedIp() {
        assertTrue(CidrUtil.isReservedIp("192.168.1.0", "192.168.1.0/24")); // network
        assertTrue(CidrUtil.isReservedIp("192.168.1.255", "192.168.1.0/24")); // broadcast
        assertTrue(CidrUtil.isReservedIp("192.168.1.1", "192.168.1.0/24")); // gateway
        assertFalse(CidrUtil.isReservedIp("192.168.1.2", "192.168.1.0/24")); // regular
        assertFalse(CidrUtil.isReservedIp("192.168.1.100", "192.168.1.0/24")); // regular
    }

    @Test
    void testIsAllocatableIp() {
        assertFalse(CidrUtil.isAllocatableIp("192.168.1.0", "192.168.1.0/24")); // network
        assertFalse(CidrUtil.isAllocatableIp("192.168.1.255", "192.168.1.0/24")); // broadcast
        assertTrue(CidrUtil.isAllocatableIp("192.168.1.1", "192.168.1.0/24")); // gateway - allocatable
        assertTrue(CidrUtil.isAllocatableIp("192.168.1.100", "192.168.1.0/24")); // regular
        assertFalse(CidrUtil.isAllocatableIp("10.0.0.1", "192.168.1.0/24")); // wrong subnet
    }

    @Test
    void testSmallSubnets() {
        // /31 point-to-point link
        assertEquals(2, CidrUtil.getTotalUsableIps("192.168.1.0/31"));
        assertEquals("192.168.1.0", CidrUtil.getFirstUsableIp("192.168.1.0/31"));
        assertEquals("192.168.1.1", CidrUtil.getLastUsableIp("192.168.1.0/31"));

        // /32 host route
        assertEquals(1, CidrUtil.getTotalUsableIps("192.168.1.0/32"));
    }
}
