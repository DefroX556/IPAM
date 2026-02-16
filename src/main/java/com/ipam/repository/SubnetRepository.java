package com.ipam.repository;

import com.ipam.model.Subnet;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubnetRepository extends JpaRepository<Subnet, Long> {

        Optional<Subnet> findByCidr(String cidr);

        boolean existsByCidr(String cidr);

        @Query("SELECT s FROM Subnet s WHERE s.tags LIKE %:tag%")
        List<Subnet> findByTagsContaining(@Param("tag") String tag);

        @Query("SELECT s FROM Subnet s WHERE s.description LIKE %:keyword%")
        List<Subnet> findByDescriptionContaining(@Param("keyword") String keyword);

        @Query("SELECT s FROM Subnet s WHERE " +
                        "(:tag IS NULL OR s.tags LIKE %:tag%) AND " +
                        "(:description IS NULL OR s.description LIKE %:description%)")
        Page<Subnet> findByFilters(@Param("tag") String tag,
                        @Param("description") String description,
                        Pageable pageable);

        @Query("SELECT s FROM Subnet s " +
                        "LEFT JOIN IpAddress i ON i.subnet = s AND i.status = 'ALLOCATED' " +
                        "GROUP BY s " +
                        "HAVING " +
                        "(:minUtil IS NULL OR (COUNT(i) * 100.0 / s.totalIps) >= :minUtil) AND " +
                        "(:maxUtil IS NULL OR (COUNT(i) * 100.0 / s.totalIps) <= :maxUtil) AND " +
                        "(:tag IS NULL OR s.tags LIKE %:tag%) AND " +
                        "(:description IS NULL OR s.description LIKE %:description%)")
        Page<Subnet> findWithUtilizationFilter(
                        @Param("minUtil") Double minUtil,
                        @Param("maxUtil") Double maxUtil,
                        @Param("tag") String tag,
                        @Param("description") String description,
                        Pageable pageable);
}
