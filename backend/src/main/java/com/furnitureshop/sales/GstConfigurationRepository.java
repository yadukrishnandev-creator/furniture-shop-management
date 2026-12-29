package com.furnitureshop.sales;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface GstConfigurationRepository extends JpaRepository<GstConfiguration, Long> {

    @Query("""
            select configuration from GstConfiguration configuration
            where configuration.gstCode = :gstCode
              and configuration.active = true
              and configuration.effectiveFrom <= :onDate
              and (configuration.effectiveTo is null or configuration.effectiveTo > :onDate)
            """)
    List<GstConfiguration> findActiveForDate(
            @Param("gstCode") String gstCode,
            @Param("onDate") LocalDate onDate
    );
}
