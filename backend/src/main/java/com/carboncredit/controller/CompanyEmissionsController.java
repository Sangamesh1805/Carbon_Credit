package com.carboncredit.controller;

import com.carboncredit.dto.CompanyEmissionReadingResponse;
import com.carboncredit.dto.CompanyEmissionSummaryResponse;
import com.carboncredit.entity.EmissionLimit;
import com.carboncredit.entity.EmissionReading;
import com.carboncredit.entity.enums.PeriodType;
import com.carboncredit.entity.enums.ValidationStatus;
import com.carboncredit.repository.EmissionLimitRepository;
import com.carboncredit.repository.EmissionReadingRepository;
import com.carboncredit.service.CurrentUserService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Controller for authenticated companies to view their emission data,
 * current month summary, and historical readings.
 * 
 * Strict company isolation: companyId is always extracted from the authenticated JWT.
 */
@RestController
@RequestMapping("/api/company/emissions")
@PreAuthorize("hasRole('COMPANY')")
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class CompanyEmissionsController {

    private final EmissionReadingRepository emissionReadingRepository;
    private final EmissionLimitRepository emissionLimitRepository;
    private final CurrentUserService currentUserService;

    public CompanyEmissionsController(EmissionReadingRepository emissionReadingRepository,
                                      EmissionLimitRepository emissionLimitRepository,
                                      CurrentUserService currentUserService) {
        this.emissionReadingRepository = emissionReadingRepository;
        this.emissionLimitRepository = emissionLimitRepository;
        this.currentUserService = currentUserService;
    }

    /**
     * Returns a summary of emissions for the current operational month (UTC),
     * including verified emissions, active emission limit, remaining allowance or deficit,
     * status breakdown, and the latest reading.
     */
    @GetMapping("/summary")
    public ResponseEntity<CompanyEmissionSummaryResponse> getSummary() {
        Long companyId = currentUserService.getCurrentCompanyId();
        YearMonth currentMonth = YearMonth.now(ZoneOffset.UTC);
        Instant periodStart = currentMonth.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant periodEnd = currentMonth.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        CompanyEmissionSummaryResponse summary = new CompanyEmissionSummaryResponse();
        summary.setYear(currentMonth.getYear());
        summary.setMonth(currentMonth.getMonthValue());

        // 1. Get applicable monthly emission limit
        Instant minEffectiveTo = periodEnd.minus(1, ChronoUnit.DAYS);
        List<EmissionLimit> limits = emissionLimitRepository.findApplicableLimits(
                companyId, PeriodType.MONTHLY, periodStart, minEffectiveTo);

        BigDecimal limitTonnes = BigDecimal.ZERO;
        if (!limits.isEmpty()) {
            limitTonnes = limits.get(0).getLimitTonnes().setScale(4, RoundingMode.HALF_UP);
            summary.setLimitTonnes(limitTonnes);
            summary.setHasLimit(true);
        } else {
            summary.setLimitTonnes(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            summary.setHasLimit(false);
        }

        // 2. Aggregate VALID emission readings
        long validCount = emissionReadingRepository.countReadingsByCompanyAndPeriod(
                companyId, ValidationStatus.VALID, periodStart, periodEnd);
        summary.setValidCount(validCount);

        BigDecimal totalKg = emissionReadingRepository.sumEstimatedKgCo2ByCompanyAndPeriod(
                companyId, ValidationStatus.VALID, periodStart, periodEnd);
        if (totalKg == null) {
            totalKg = BigDecimal.ZERO;
        }
        BigDecimal verifiedTonnes = totalKg.divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP);
        summary.setVerifiedTonnes(verifiedTonnes);

        // 3. Counts for other statuses in this month
        long invalidCount = emissionReadingRepository.countReadingsByCompanyAndPeriod(
                companyId, ValidationStatus.INVALID, periodStart, periodEnd);
        long duplicateCount = emissionReadingRepository.countReadingsByCompanyAndPeriod(
                companyId, ValidationStatus.DUPLICATE, periodStart, periodEnd);
        long suspiciousCount = emissionReadingRepository.countReadingsByCompanyAndPeriod(
                companyId, ValidationStatus.SUSPICIOUS, periodStart, periodEnd);

        summary.setInvalidCount(invalidCount);
        summary.setDuplicateCount(duplicateCount);
        summary.setSuspiciousCount(suspiciousCount);
        summary.setTotalReadingsThisMonth(validCount + invalidCount + duplicateCount + suspiciousCount);

        // 4. Calculate allowance / deficit
        if (summary.isHasLimit()) {
            if (verifiedTonnes.compareTo(limitTonnes) > 0) {
                summary.setDeficit(true);
                summary.setDeficitTonnes(verifiedTonnes.subtract(limitTonnes).setScale(4, RoundingMode.HALF_UP));
                summary.setRemainingAllowanceTonnes(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            } else {
                summary.setDeficit(false);
                summary.setDeficitTonnes(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
                summary.setRemainingAllowanceTonnes(limitTonnes.subtract(verifiedTonnes).setScale(4, RoundingMode.HALF_UP));
            }
        } else {
            summary.setDeficit(false);
            summary.setDeficitTonnes(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            summary.setRemainingAllowanceTonnes(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
        }

        // 5. Get latest reading across all company devices
        Optional<EmissionReading> latest = emissionReadingRepository.findTopByDevice_CompanyIdOrderByTimestampDesc(companyId);
        latest.ifPresent(er -> summary.setLatestReading(CompanyEmissionReadingResponse.fromEntity(er)));

        return ResponseEntity.ok(summary);
    }

    /**
     * Lists paginated emission readings for the authenticated company,
     * supporting filters by validationStatus, deviceId, and date range [startDate, endDate].
     */
    @GetMapping("/readings")
    public ResponseEntity<Page<CompanyEmissionReadingResponse>> getReadings(
            @RequestParam(required = false) ValidationStatus status,
            @RequestParam(required = false) Long deviceId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant endDate,
            @PageableDefault(size = 20, sort = "timestamp", direction = Sort.Direction.DESC) Pageable pageable) {

        Long companyId = currentUserService.getCurrentCompanyId();

        Specification<EmissionReading> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            // Mandatory company ownership
            predicates.add(cb.equal(root.get("device").get("company").get("id"), companyId));

            if (status != null) {
                predicates.add(cb.equal(root.get("validationStatus"), status));
            }
            if (deviceId != null) {
                predicates.add(cb.equal(root.get("device").get("id"), deviceId));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), endDate));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<EmissionReading> page = emissionReadingRepository.findAll(spec, pageable);
        return ResponseEntity.ok(page.map(CompanyEmissionReadingResponse::fromEntity));
    }
}
