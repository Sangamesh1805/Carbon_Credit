package com.carboncredit.repository;

import com.carboncredit.entity.EmissionReading;
import com.carboncredit.entity.enums.ValidationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

@Repository
public interface EmissionReadingRepository extends JpaRepository<EmissionReading, Long>, JpaSpecificationExecutor<EmissionReading> {

    Optional<EmissionReading> findByDevice_IdAndTimestamp(Long deviceId, Instant timestamp);

    Optional<EmissionReading> findByDevice_DeviceIdAndTimestamp(String deviceId, Instant timestamp);

    Optional<EmissionReading> findTopByDevice_IdAndValidationStatusOrderByTimestampDesc(Long deviceId, ValidationStatus validationStatus);

    Page<EmissionReading> findByDevice_Id(Long deviceId, Pageable pageable);

    Page<EmissionReading> findByDevice_DeviceId(String deviceId, Pageable pageable);

    Page<EmissionReading> findByDevice_CompanyId(Long companyId, Pageable pageable);

    @Query("SELECT SUM(er.estimatedKgCo2) FROM EmissionReading er " +
           "WHERE er.device.company.id = :companyId " +
           "AND er.validationStatus = :status " +
           "AND er.timestamp >= :periodStart " +
           "AND er.timestamp < :periodEnd")
    BigDecimal sumEstimatedKgCo2ByCompanyAndPeriod(
            @Param("companyId") Long companyId,
            @Param("status") ValidationStatus status,
            @Param("periodStart") Instant periodStart,
            @Param("periodEnd") Instant periodEnd);

    long countByValidationStatus(ValidationStatus status);

    long countByDevice_CompanyIdAndValidationStatus(Long companyId, ValidationStatus status);

    Optional<EmissionReading> findTopByDevice_CompanyIdOrderByTimestampDesc(Long companyId);

    Optional<EmissionReading> findTopByDevice_IdOrderByTimestampDesc(Long deviceId);

    Page<EmissionReading> findByDevice_CompanyIdAndValidationStatus(Long companyId, ValidationStatus validationStatus, Pageable pageable);

    Page<EmissionReading> findByDevice_CompanyIdAndTimestampBetween(Long companyId, Instant start, Instant end, Pageable pageable);

    Page<EmissionReading> findByDevice_CompanyIdAndValidationStatusAndTimestampBetween(Long companyId, ValidationStatus validationStatus, Instant start, Instant end, Pageable pageable);

    Page<EmissionReading> findByDevice_IdAndValidationStatus(Long deviceId, ValidationStatus validationStatus, Pageable pageable);

    @Query("SELECT COALESCE(SUM(er.estimatedKgCo2), 0) FROM EmissionReading er WHERE er.validationStatus = :status")
    BigDecimal sumEstimatedKgCo2ByValidationStatus(@Param("status") ValidationStatus status);

    @Query("SELECT COUNT(er) FROM EmissionReading er " +
           "WHERE er.device.company.id = :companyId " +
           "AND er.validationStatus = :status " +
           "AND er.timestamp >= :periodStart " +
           "AND er.timestamp < :periodEnd")
    long countReadingsByCompanyAndPeriod(
            @Param("companyId") Long companyId,
            @Param("status") ValidationStatus status,
            @Param("periodStart") Instant periodStart,
            @Param("periodEnd") Instant periodEnd);
}
