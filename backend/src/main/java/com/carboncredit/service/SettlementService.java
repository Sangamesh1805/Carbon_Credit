package com.carboncredit.service;

import com.carboncredit.config.SettlementProperties;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.EmissionLimit;
import com.carboncredit.entity.MonthlySettlement;
import com.carboncredit.entity.enums.PeriodType;
import com.carboncredit.entity.enums.SettlementStatus;
import com.carboncredit.entity.enums.ValidationStatus;
import com.carboncredit.exception.EmissionLimitNotFoundException;
import com.carboncredit.exception.NoValidReadingsException;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.EmissionLimitRepository;
import com.carboncredit.repository.EmissionReadingRepository;
import com.carboncredit.repository.MonthlySettlementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Service responsible for the monthly emission settlement engine.
 *
 * Responsibilities:
 * - Determining UTC settlement period boundaries [periodStart, periodEnd)
 * - Selecting applicable monthly emission limit
 * - Aggregating valid emission readings
 * - Converting kg to tonnes (BigDecimal)
 * - Calculating surplus / deficit and whole CCT credits (floor for surplus, ceil for deficit)
 * - Assigning proper settlement status (SURPLUS, CREDIT_REQUIRED, CALCULATED)
 * - Enforcing idempotency (one settlement per company per month)
 * - Safe transactional execution
 */
@Service
public class SettlementService {

    private static final Logger logger = LoggerFactory.getLogger(SettlementService.class);

    private final MonthlySettlementRepository monthlySettlementRepository;
    private final EmissionLimitRepository emissionLimitRepository;
    private final EmissionReadingRepository emissionReadingRepository;
    private final CompanyRepository companyRepository;
    private final SettlementProperties settlementProperties;
    private final com.carboncredit.blockchain.BlockchainMintingService blockchainMintingService;

    @org.springframework.beans.factory.annotation.Autowired
    public SettlementService(MonthlySettlementRepository monthlySettlementRepository,
                             EmissionLimitRepository emissionLimitRepository,
                             EmissionReadingRepository emissionReadingRepository,
                             CompanyRepository companyRepository,
                             SettlementProperties settlementProperties,
                             @org.springframework.beans.factory.annotation.Autowired(required = false)
                             com.carboncredit.blockchain.BlockchainMintingService blockchainMintingService) {
        this.monthlySettlementRepository = monthlySettlementRepository;
        this.emissionLimitRepository = emissionLimitRepository;
        this.emissionReadingRepository = emissionReadingRepository;
        this.companyRepository = companyRepository;
        this.settlementProperties = settlementProperties;
        this.blockchainMintingService = blockchainMintingService;
    }

    public SettlementService(MonthlySettlementRepository monthlySettlementRepository,
                             EmissionLimitRepository emissionLimitRepository,
                             EmissionReadingRepository emissionReadingRepository,
                             CompanyRepository companyRepository,
                             SettlementProperties settlementProperties) {
        this(monthlySettlementRepository, emissionLimitRepository, emissionReadingRepository, companyRepository, settlementProperties, null);
    }

    /**
     * Calculates settlement for the given company and month using the configured settlement mode.
     */
    @Transactional
    public MonthlySettlement calculateSettlement(Long companyId, int year, int month) {
        boolean isDemo = settlementProperties.getMode() == SettlementProperties.Mode.DEMO;
        return calculateSettlement(companyId, year, month, isDemo);
    }

    /**
     * Calculates settlement with explicit flag for DEMO mode duration.
     * Guaranteed to use the exact same calculation logic and business rules.
     */
    @Transactional
    public MonthlySettlement calculateSettlement(Long companyId, int year, int month, boolean forceDemo) {
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("Month must be between 1 and 12, received: " + month);
        }

        // 1. Enforce idempotency: return existing completed settlement if already present
        Optional<MonthlySettlement> existing = monthlySettlementRepository.findByCompanyIdAndYearAndMonth(companyId, year, month);
        if (existing.isPresent()) {
            logger.info("Settlement already exists for company ID {} for period {}/{}. Returning existing settlement ID {}.",
                    companyId, year, month, existing.get().getId());
            return existing.get();
        }

        // 2. Validate company exists
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        // 3. Determine UTC settlement period boundaries: [periodStart, periodEnd)
        Instant periodStart;
        Instant periodEnd;
        if (forceDemo) {
            periodEnd = Instant.now();
            periodStart = periodEnd.minus(Duration.ofMinutes(settlementProperties.getDemoDurationMinutes()));
            logger.info("Running DEMO settlement for company ID {} (period: [{} to {}))",
                    companyId, periodStart, periodEnd);
        } else {
            YearMonth yearMonth = YearMonth.of(year, month);
            periodStart = yearMonth.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
            periodEnd = yearMonth.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
            logger.info("Running NORMAL settlement for company ID {} for period {}/{} (UTC: [{} to {}))",
                    companyId, year, month, periodStart, periodEnd);
        }

        // 4. Find applicable monthly emission limit covering the period
        Instant minEffectiveTo = forceDemo ? periodStart : periodEnd.minus(1, ChronoUnit.DAYS);
        List<EmissionLimit> limits = emissionLimitRepository.findApplicableLimits(
                companyId, PeriodType.MONTHLY, periodStart, minEffectiveTo);

        if (limits.isEmpty()) {
            throw new EmissionLimitNotFoundException(
                    String.format("No applicable monthly emission limit found for company ID %d covering period [%s to %s)",
                            companyId, periodStart, periodEnd));
        }
        EmissionLimit applicableLimit = limits.get(0);
        BigDecimal emissionLimitTonnes = applicableLimit.getLimitTonnes().setScale(4, RoundingMode.HALF_UP);

        // 5. Aggregate VALID emission readings
        long validReadingCount = emissionReadingRepository.countReadingsByCompanyAndPeriod(
                companyId, ValidationStatus.VALID, periodStart, periodEnd);

        BigDecimal verifiedEmissionTonnes;
        if (validReadingCount == 0) {
            if (settlementProperties.getNoDataPolicy() == SettlementProperties.NoDataPolicy.REJECT) {
                throw new NoValidReadingsException(
                        String.format("Settlement cannot be completed: No valid emission readings found for company ID %d in settlement period [%s to %s). Missing monitoring data cannot be treated as zero emissions.",
                                companyId, periodStart, periodEnd));
            } else {
                verifiedEmissionTonnes = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
            }
        } else {
            BigDecimal totalKg = emissionReadingRepository.sumEstimatedKgCo2ByCompanyAndPeriod(
                    companyId, ValidationStatus.VALID, periodStart, periodEnd);
            if (totalKg == null) {
                totalKg = BigDecimal.ZERO;
            }
            // verifiedEmissionTonnes = SUM(valid estimatedKgCo2) / 1000
            verifiedEmissionTonnes = totalKg.divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP);
        }

        // 6. Surplus / Deficit calculation
        // surplus = max(limit - emission, 0)
        // deficit = max(emission - limit, 0)
        BigDecimal surplus;
        BigDecimal deficit;
        SettlementStatus status;
        Long creditsIssued = 0L;
        Long creditsRequired = 0L;
        Long creditsRetired = 0L;

        if (emissionLimitTonnes.compareTo(verifiedEmissionTonnes) > 0) {
            surplus = emissionLimitTonnes.subtract(verifiedEmissionTonnes).setScale(4, RoundingMode.HALF_UP);
            deficit = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
            // Surplus credit rounding: floor(surplus)
            creditsIssued = surplus.setScale(0, RoundingMode.FLOOR).longValueExact();
            status = SettlementStatus.SURPLUS;
        } else if (verifiedEmissionTonnes.compareTo(emissionLimitTonnes) > 0) {
            surplus = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
            deficit = verifiedEmissionTonnes.subtract(emissionLimitTonnes).setScale(4, RoundingMode.HALF_UP);
            // Deficit credit rounding: ceil(deficit)
            creditsRequired = deficit.setScale(0, RoundingMode.CEILING).longValueExact();
            status = SettlementStatus.CREDIT_REQUIRED;
        } else {
            // Exact limit match
            surplus = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
            deficit = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
            status = SettlementStatus.CALCULATED;
        }

        // 7. Populate settlement record
        MonthlySettlement settlement = new MonthlySettlement();
        settlement.setCompany(company);
        settlement.setYear(year);
        settlement.setMonth(month);
        settlement.setEmissionLimit(emissionLimitTonnes);
        settlement.setVerifiedEmission(verifiedEmissionTonnes);
        settlement.setSurplus(surplus);
        settlement.setDeficit(deficit);
        settlement.setCreditsIssued(creditsIssued);
        settlement.setCreditsRequired(creditsRequired);
        settlement.setCreditsRetired(creditsRetired);
        settlement.setStatus(status);
        settlement.setSettledAt(Instant.now());

        // 8. Persist and return with concurrency safety
        MonthlySettlement saved;
        try {
            saved = monthlySettlementRepository.saveAndFlush(settlement);
            logger.info("Settlement completed for company ID {} period {}/{}: status={}, verifiedTonnes={}, surplus={}, deficit={}, creditsIssued={}, creditsRequired={}",
                    companyId, year, month, status, verifiedEmissionTonnes, surplus, deficit, creditsIssued, creditsRequired);
        } catch (DataIntegrityViolationException ex) {
            logger.warn("Concurrent settlement attempt detected for company ID {} period {}/{}. Returning existing record.",
                    companyId, year, month);
            return monthlySettlementRepository.findByCompanyIdAndYearAndMonth(companyId, year, month)
                    .orElseThrow(() -> ex);
        }

        // 9. Blockchain CCT minting hook for surplus settlements (Phase 7)
        if (saved.getStatus() == SettlementStatus.SURPLUS && saved.getCreditsIssued() > 0 && blockchainMintingService != null) {
            String wallet = company.getWalletAddress();
            if (wallet != null && !wallet.trim().isEmpty()) {
                logger.info("Company ID {} has configured wallet {}. Requesting blockchain mint for surplus settlement ID {}...",
                        companyId, wallet, saved.getId());
                try {
                    blockchainMintingService.mintCreditsForSettlement(saved.getId());
                    // Reload to reflect updated status (ISSUED, ISSUANCE_PENDING, etc.)
                    saved = monthlySettlementRepository.findById(saved.getId()).orElse(saved);
                } catch (Exception e) {
                    logger.error("Error during blockchain mint request for settlement ID {}: {}", saved.getId(), e.getMessage());
                }
            } else {
                logger.info("Company ID {} has no verified wallet address. Settlement ID {} remains in SURPLUS state awaiting wallet registration.",
                        companyId, saved.getId());
            }
        }

        return saved;
    }

    /**
     * Triggers a DEMO settlement using the configured demo window.
     */
    @Transactional
    public MonthlySettlement calculateDemoSettlement(Long companyId, int year, int month) {
        return calculateSettlement(companyId, year, month, true);
    }

    /**
     * Admin view: retrieves a settlement by ID.
     */
    @Transactional(readOnly = true)
    public MonthlySettlement getSettlementById(Long id) {
        return monthlySettlementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Settlement not found with ID: " + id));
    }

    /**
     * Company view: retrieves a company's own settlement by ID, verifying ownership.
     */
    @Transactional(readOnly = true)
    public MonthlySettlement getCompanySettlementById(Long id, Long companyId) {
        MonthlySettlement settlement = monthlySettlementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Settlement not found with ID: " + id));

        if (!settlement.getCompany().getId().equals(companyId)) {
            throw new AccessDeniedException("Access denied: You can only view settlements belonging to your company");
        }
        return settlement;
    }

    /**
     * Admin view: lists settlements with flexible filters and pagination.
     */
    @Transactional(readOnly = true)
    public Page<MonthlySettlement> getSettlementsForAdmin(Long companyId, Integer year, Integer month,
                                                         SettlementStatus status, Pageable pageable) {
        Specification<MonthlySettlement> spec = (root, query, cb) -> {
            var predicates = cb.conjunction();
            if (companyId != null) {
                predicates = cb.and(predicates, cb.equal(root.get("company").get("id"), companyId));
            }
            if (year != null) {
                predicates = cb.and(predicates, cb.equal(root.get("year"), year));
            }
            if (month != null) {
                predicates = cb.and(predicates, cb.equal(root.get("month"), month));
            }
            if (status != null) {
                predicates = cb.and(predicates, cb.equal(root.get("status"), status));
            }
            return predicates;
        };

        return monthlySettlementRepository.findAll(spec, pageable);
    }

    /**
     * Company view: lists settlements strictly for the authenticated company.
     */
    @Transactional(readOnly = true)
    public Page<MonthlySettlement> getSettlementsForCompany(Long companyId, Pageable pageable) {
        return monthlySettlementRepository.findByCompanyId(companyId, pageable);
    }
}
