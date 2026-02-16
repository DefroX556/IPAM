package com.ipam.repository;

import com.ipam.model.IpAddress;
import com.ipam.model.IpAddress.IpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IpAddressRepository extends JpaRepository<IpAddress, Long> {

        List<IpAddress> findBySubnetId(Long subnetId);

        Page<IpAddress> findBySubnetId(Long subnetId, Pageable pageable);

        Optional<IpAddress> findBySubnetIdAndIpAddress(Long subnetId, String ipAddress);

        int countBySubnetIdAndStatus(Long subnetId, IpStatus status);

        boolean existsBySubnetId(Long subnetId);

        @Query("SELECT ip FROM IpAddress ip WHERE ip.subnet.id = :subnetId AND ip.status = 'ALLOCATED'")
        List<IpAddress> findAllocatedBySubnetId(@Param("subnetId") Long subnetId);

        @Query(value = "SELECT * FROM ip_addresses WHERE " +
                        "(CAST(:hostname AS TEXT) IS NULL OR hostname ILIKE '%' || CAST(:hostname AS TEXT) || '%') AND "
                        +
                        "(CAST(:macAddress AS TEXT) IS NULL OR mac_address ILIKE '%' || CAST(:macAddress AS TEXT) || '%') AND "
                        +
                        "(CAST(:deviceType AS TEXT) IS NULL OR device_type ILIKE '%' || CAST(:deviceType AS TEXT) || '%') AND "
                        +
                        "(CAST(:owner AS TEXT) IS NULL OR owner ILIKE '%' || CAST(:owner AS TEXT) || '%')", countQuery = "SELECT COUNT(*) FROM ip_addresses WHERE "
                                        +
                                        "(CAST(:hostname AS TEXT) IS NULL OR hostname ILIKE '%' || CAST(:hostname AS TEXT) || '%') AND "
                                        +
                                        "(CAST(:macAddress AS TEXT) IS NULL OR mac_address ILIKE '%' || CAST(:macAddress AS TEXT) || '%') AND "
                                        +
                                        "(CAST(:deviceType AS TEXT) IS NULL OR device_type ILIKE '%' || CAST(:deviceType AS TEXT) || '%') AND "
                                        +
                                        "(CAST(:owner AS TEXT) IS NULL OR owner ILIKE '%' || CAST(:owner AS TEXT) || '%')", nativeQuery = true)
        Page<IpAddress> searchIpAddresses(
                        @Param("hostname") String hostname,
                        @Param("macAddress") String macAddress,
                        @Param("deviceType") String deviceType,
                        @Param("owner") String owner,
                        Pageable pageable);

        void deleteAllBySubnetId(Long subnetId);
}
