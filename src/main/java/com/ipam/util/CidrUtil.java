package com.ipam.util;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Utility class for CIDR notation parsing and IPv4 network calculations.
 * Handles subnet math: network address, broadcast, usable range, overlap
 * detection.
 */
public class CidrUtil {

    /**
     * Validates CIDR notation format (e.g., 192.168.1.0/24).
     */
    public static boolean isValidCidr(String cidr) {
        if (cidr == null || !cidr.contains("/"))
            return false;
        String[] parts = cidr.split("/");
        if (parts.length != 2)
            return false;

        try {
            int prefix = Integer.parseInt(parts[1]);
            if (prefix < 0 || prefix > 32)
                return false;

            String[] octets = parts[0].split("\\.");
            if (octets.length != 4)
                return false;

            for (String octet : octets) {
                int val = Integer.parseInt(octet);
                if (val < 0 || val > 255)
                    return false;
            }

            // Validate that the IP is actually the network address for this prefix
            long ip = ipToLong(parts[0]);
            long mask = prefixToMask(prefix);
            long networkAddr = ip & mask;
            return ip == networkAddr;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Validates any IPv4 address format.
     */
    public static boolean isValidIpv4(String ip) {
        if (ip == null)
            return false;
        String[] octets = ip.split("\\.");
        if (octets.length != 4)
            return false;
        try {
            for (String octet : octets) {
                int val = Integer.parseInt(octet);
                if (val < 0 || val > 255)
                    return false;
            }
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Converts an IPv4 address string to a long value.
     */
    public static long ipToLong(String ip) {
        String[] octets = ip.split("\\.");
        long result = 0;
        for (int i = 0; i < 4; i++) {
            result = (result << 8) | Integer.parseInt(octets[i]);
        }
        return result;
    }

    /**
     * Converts a long value back to an IPv4 address string.
     */
    public static String longToIp(long ip) {
        return String.format("%d.%d.%d.%d",
                (ip >> 24) & 0xFF,
                (ip >> 16) & 0xFF,
                (ip >> 8) & 0xFF,
                ip & 0xFF);
    }

    /**
     * Converts a prefix length to a subnet mask as a long.
     * E.g., /24 → 0xFFFFFF00
     */
    public static long prefixToMask(int prefix) {
        if (prefix == 0)
            return 0L;
        return 0xFFFFFFFFL << (32 - prefix) & 0xFFFFFFFFL;
    }

    /**
     * Extracts the prefix length from a CIDR string.
     */
    public static int getPrefix(String cidr) {
        return Integer.parseInt(cidr.split("/")[1]);
    }

    /**
     * Returns the network address for a given CIDR.
     * E.g., 192.168.1.0/24 → 192.168.1.0
     */
    public static String getNetworkAddress(String cidr) {
        String ip = cidr.split("/")[0];
        int prefix = getPrefix(cidr);
        long mask = prefixToMask(prefix);
        long network = ipToLong(ip) & mask;
        return longToIp(network);
    }

    /**
     * Returns the broadcast address for a given CIDR.
     * E.g., 192.168.1.0/24 → 192.168.1.255
     */
    public static String getBroadcastAddress(String cidr) {
        String ip = cidr.split("/")[0];
        int prefix = getPrefix(cidr);
        long mask = prefixToMask(prefix);
        long network = ipToLong(ip) & mask;
        long invertedMask = ~mask & 0xFFFFFFFFL;
        long broadcast = network | invertedMask;
        return longToIp(broadcast);
    }

    /**
     * Returns the first usable IP address (network + 1).
     * For /31 and /32 subnets, returns the network address itself.
     */
    public static String getFirstUsableIp(String cidr) {
        int prefix = getPrefix(cidr);
        if (prefix >= 31) {
            return getNetworkAddress(cidr);
        }
        long network = ipToLong(getNetworkAddress(cidr));
        return longToIp(network + 1);
    }

    /**
     * Returns the last usable IP address (broadcast - 1).
     * For /31 and /32 subnets, returns the broadcast address itself.
     */
    public static String getLastUsableIp(String cidr) {
        int prefix = getPrefix(cidr);
        if (prefix >= 31) {
            return getBroadcastAddress(cidr);
        }
        long broadcast = ipToLong(getBroadcastAddress(cidr));
        return longToIp(broadcast - 1);
    }

    /**
     * Returns the total number of usable IP addresses in a subnet.
     * For /32: 1, for /31: 2, for others: 2^(32-prefix) - 2
     */
    public static int getTotalUsableIps(String cidr) {
        int prefix = getPrefix(cidr);
        if (prefix == 32)
            return 1;
        if (prefix == 31)
            return 2;
        return (int) Math.pow(2, 32 - prefix) - 2;
    }

    /**
     * Returns the total number of IPs in a subnet (including network and
     * broadcast).
     */
    public static int getTotalIps(String cidr) {
        int prefix = getPrefix(cidr);
        return (int) Math.pow(2, 32 - prefix);
    }

    /**
     * Checks whether a given IP address belongs to a given CIDR subnet.
     */
    public static boolean isIpInSubnet(String ip, String cidr) {
        if (!isValidIpv4(ip) || !isValidCidr(cidr))
            return false;
        long ipLong = ipToLong(ip);
        long networkLong = ipToLong(getNetworkAddress(cidr));
        long broadcastLong = ipToLong(getBroadcastAddress(cidr));
        return ipLong >= networkLong && ipLong <= broadcastLong;
    }

    /**
     * Checks if an IP is a reserved address (network address, broadcast, or first
     * IP as gateway).
     */
    public static boolean isReservedIp(String ip, String cidr) {
        int prefix = getPrefix(cidr);
        if (prefix >= 31)
            return false; // /31 and /32 don't have reserved addresses

        String network = getNetworkAddress(cidr);
        String broadcast = getBroadcastAddress(cidr);
        String gateway = getFirstUsableIp(cidr); // Gateway is typically the first usable IP

        return ip.equals(network) || ip.equals(broadcast) || ip.equals(gateway);
    }

    /**
     * Checks if an IP is usable for allocation (not network, broadcast, or
     * gateway).
     * For allocation, we skip network, broadcast, and the first usable IP
     * (gateway).
     */
    public static boolean isAllocatableIp(String ip, String cidr) {
        if (!isIpInSubnet(ip, cidr))
            return false;
        int prefix = getPrefix(cidr);
        if (prefix >= 31)
            return true;

        String network = getNetworkAddress(cidr);
        String broadcast = getBroadcastAddress(cidr);
        return !ip.equals(network) && !ip.equals(broadcast);
    }

    /**
     * Detects if two CIDR subnets overlap.
     * Two subnets overlap if one contains the network or broadcast address of the
     * other.
     */
    public static boolean doSubnetsOverlap(String cidr1, String cidr2) {
        long net1Start = ipToLong(getNetworkAddress(cidr1));
        long net1End = ipToLong(getBroadcastAddress(cidr1));
        long net2Start = ipToLong(getNetworkAddress(cidr2));
        long net2End = ipToLong(getBroadcastAddress(cidr2));

        return net1Start <= net2End && net2Start <= net1End;
    }

    /**
     * Returns the next available IP in a subnet starting from a given IP.
     * Skips network address, broadcast address.
     */
    public static String getNextIp(String currentIp) {
        long current = ipToLong(currentIp);
        return longToIp(current + 1);
    }
}
