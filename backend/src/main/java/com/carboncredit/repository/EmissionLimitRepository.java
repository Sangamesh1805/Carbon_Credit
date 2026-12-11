package com.carboncredit.repository;

import com.carboncredit.entity.EmissionLimit;
import com.carboncredit.entity.enums.PeriodType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmissionLimitRepository extends JpaRepository<EmissionLimit, Long> {

    List<EmissionLimit> findByCompanyId(Long companyId);

    org.springframework.data.domain.Page<EmissionLimit> findByCompanyId(Long companyId, org.springframework.data.domain.Pageable pageable);

    @Query("SELECT el FROM EmissionLimit el WHERE el.company.id = :companyId " +
           "AND el.id <> :excludeId " +
           "AND (:effectiveTo IS NULL OR el.effectiveFrom <= :effectiveTo) " +
           "AND (el.effectiveTo IS NULL OR el.effectiveTo >= :effectiveFrom)")
    List<EmissionLimit> findOverlappingLimitsExcludingId(
            @Param("companyId") Long companyId,
            @Param("excludeId") Long excludeId,
            @Param("effectiveFrom") Instant effectiveFrom,
            @Param("effectiveTo") Instant effectiveTo);

    @Query("SELECT el FROM EmissionLimit el WHERE el.company.id = :companyId " +
           "AND el.effectiveFrom <= :targetTime " +
           "AND (el.effectiveTo IS NULL OR el.effectiveTo >= :targetTime)")
    Optional<EmissionLimit> findEffectiveLimit(
            @Param("companyId") Long companyId,
            @Param("targetTime") Instant targetTime);

    @Query("SELECT el FROM EmissionLimit el WHERE el.company.id = :companyId " +
           "AND (:effectiveTo IS NULL OR el.effectiveFrom <= :effectiveTo) " +
           "AND (el.effectiveTo IS NULL OR el.effectiveTo >= :effectiveFrom)")
    List<EmissionLimit> findOverlappingLimits(
            @Param("companyId") Long companyId,
            @Param("effectiveFrom") Instant effectiveFrom,
            @Param("effectiveTo") Instant effectiveTo);

    @Query("SELECT el FROM EmissionLimit el WHERE el.company.id = :companyId " +
           "AND el.periodType = :periodType " +
           "AND el.effectiveFrom <= :periodStart " +
           "AND (el.effectiveTo IS NULL OR el.effectiveTo >= :minEffectiveTo) " +
           "ORDER BY el.effectiveFrom DESC")
    List<EmissionLimit> findApplicableLimits(
            @Param("companyId") Long companyId,
            @Param("periodType") PeriodType periodType,
            @Param("periodStart") Instant periodStart,
            @Param("minEffectiveTo") Instant minEffectiveTo);
}
