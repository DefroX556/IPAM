package com.ipam.repository;

import com.ipam.model.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

        List<AuditLog> findByIpAddressOrderByTimestampDesc(String ipAddress);

        Page<AuditLog> findBySubnetIdOrderByTimestampDesc(Long subnetId, Pageable pageable);

        @Query("SELECT a FROM AuditLog a WHERE " +
                        "(:subnetId IS NULL OR a.subnetId = :subnetId) AND " +
                        "(:actionType IS NULL OR a.actionType = :actionType) AND " +
                        "(:username IS NULL OR a.requester LIKE %:username%) AND " +
                        "(cast(:startDate as timestamp) IS NULL OR a.timestamp >= :startDate) AND " +
                        "(cast(:endDate as timestamp) IS NULL OR a.timestamp <= :endDate)")
        Page<AuditLog> findByFiltersAdvanced(
                        @Param("subnetId") Long subnetId,
                        @Param("actionType") String actionType,
                        @Param("username") String username,
                        @Param("startDate") LocalDateTime startDate,
                        @Param("endDate") LocalDateTime endDate,
                        Pageable pageable);

        List<AuditLog> findAllByOrderByTimestampDesc();
}
