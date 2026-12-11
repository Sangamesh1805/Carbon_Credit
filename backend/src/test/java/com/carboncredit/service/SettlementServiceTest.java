package com.carboncredit.service;

import com.carboncredit.config.SettlementProperties;
import com.carboncredit.entity.*;
import com.carboncredit.entity.enums.*;
import com.carboncredit.exception.EmissionLimitNotFoundException;
import com.carboncredit.exception.NoValidReadingsException;
import com.carboncredit.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SettlementServiceTest {

    @Autowired private SettlementService settlementService;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private IoTDeviceRepository ioTDeviceRepository;
    @Autowired private EmissionReadingRepository emissionReadingRepository;
    @Autowired private EmissionLimitRepository emissionLimitRepository;
    @Autowired private MonthlySettlementRepository monthlySettlementRepository;
    @Autowired private SettlementProperties settlementProperties;

    private Company companyA;
    private Company companyB;
    private IoTDevice deviceA1;
    private IoTDevice deviceA2;
    private IoTDevice deviceB;

    private static final int TEST_YEAR = 2026;
    private static final int TEST_MONTH = 9; // September 2026

    private Instant periodStart;
    private Instant periodEnd;

    @BeforeEach
    void setUp() {
        // [2026-09-01T00:00:00Z, 2026-10-01T00:00:00Z)
        YearMonth ym = YearMonth.of(TEST_YEAR, TEST_MONTH);
        periodStart = ym.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        periodEnd = ym.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        companyA = new Company();
        companyA.setName("Acme Solar");
        companyA.setRegistrationNumber("REG-ACME-01");
        companyA.setStatus(CompanyStatus.ACTIVE);
        companyA = companyRepository.saveAndFlush(companyA);

        companyB = new Company();
        companyB.setName("Beta Corp");
        companyB.setRegistrationNumber("REG-BETA-02");
        companyB.setStatus(CompanyStatus.ACTIVE);
        companyB = companyRepository.saveAndFlush(companyB);

        deviceA1 = new IoTDevice();
        deviceA1.setDeviceId("ESP32-A1");
        deviceA1.setName("Stack Sensor 1");
        deviceA1.setCompany(companyA);
        deviceA1.setFlowRate(new BigDecimal("10.000000"));
        deviceA1.setStatus(IoTDeviceStatus.ACTIVE);
        deviceA1 = ioTDeviceRepository.saveAndFlush(deviceA1);

        deviceA2 = new IoTDevice();
        deviceA2.setDeviceId("ESP32-A2");
        deviceA2.setName("Stack Sensor 2");
        deviceA2.setCompany(companyA);
        deviceA2.setFlowRate(new BigDecimal("15.000000"));
        deviceA2.setStatus(IoTDeviceStatus.ACTIVE);
        deviceA2 = ioTDeviceRepository.saveAndFlush(deviceA2);

        deviceB = new IoTDevice();
        deviceB.setDeviceId("ESP32-B1");
        deviceB.setName("Beta Sensor");
        deviceB.setCompany(companyB);
        deviceB.setFlowRate(new BigDecimal("20.000000"));
        deviceB.setStatus(IoTDeviceStatus.ACTIVE);
        deviceB = ioTDeviceRepository.saveAndFlush(deviceB);
    }

    private EmissionLimit createLimit(Company company, BigDecimal limitTonnes, Instant effectiveFrom, Instant effectiveTo) {
        EmissionLimit limit = new EmissionLimit();
        limit.setCompany(company);
        limit.setLimitTonnes(limitTonnes);
        limit.setPeriodType(PeriodType.MONTHLY);
        limit.setEffectiveFrom(effectiveFrom);
        limit.setEffectiveTo(effectiveTo);
        return emissionLimitRepository.saveAndFlush(limit);
    }

    private EmissionReading createReading(IoTDevice device, BigDecimal kgCo2, Instant timestamp, ValidationStatus status) {
        EmissionReading reading = new EmissionReading();
        reading.setDevice(device);
        reading.setCo2Ppm(new BigDecimal("500.0000"));
        reading.setFlowRate(device.getFlowRate());
        reading.setEstimatedKgCo2(kgCo2);
        reading.setTimestamp(timestamp);
        reading.setValidationStatus(status);
        return emissionReadingRepository.saveAndFlush(reading);
    }

    // -------------------------------------------------------------
    // Aggregation Tests (1 - 10)
    // -------------------------------------------------------------

    @Test
    @DisplayName("1. Aggregation includes ONLY VALID readings")
    void testOnlyValidReadingsIncluded() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);

        Instant t = periodStart.plus(1, ChronoUnit.HOURS);
        createReading(deviceA1, new BigDecimal("10000.000000"), t, ValidationStatus.VALID); // 10 tonnes

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(new BigDecimal("10.0000"), s.getVerifiedEmission());
    }

    @Test
    @DisplayName("2-4. Aggregation excludes INVALID, DUPLICATE, and SUSPICIOUS readings")
    void testExcludedValidationStatuses() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);

        Instant t = periodStart.plus(1, ChronoUnit.HOURS);
        createReading(deviceA1, new BigDecimal("10000.000000"), t, ValidationStatus.VALID); // 10 tonnes
        createReading(deviceA1, new BigDecimal("5000.000000"), t.plusSeconds(30), ValidationStatus.INVALID); // 5 tonnes excluded
        createReading(deviceA1, new BigDecimal("4000.000000"), t.plusSeconds(60), ValidationStatus.DUPLICATE); // 4 tonnes excluded
        createReading(deviceA1, new BigDecimal("3000.000000"), t.plusSeconds(90), ValidationStatus.SUSPICIOUS); // 3 tonnes excluded

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        // Only the 10 tonnes should be included
        assertEquals(new BigDecimal("10.0000"), s.getVerifiedEmission());
    }

    @Test
    @DisplayName("5. Readings outside period are excluded")
    void testReadingsOutsidePeriodExcluded() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);

        createReading(deviceA1, new BigDecimal("20000.000000"), periodStart.minusSeconds(10), ValidationStatus.VALID); // before period
        createReading(deviceA1, new BigDecimal("10000.000000"), periodStart.plus(5, ChronoUnit.DAYS), ValidationStatus.VALID); // inside
        createReading(deviceA1, new BigDecimal("30000.000000"), periodEnd.plusSeconds(10), ValidationStatus.VALID); // after period

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(new BigDecimal("10.0000"), s.getVerifiedEmission());
    }

    @Test
    @DisplayName("6 & 7. Period boundary: Start is inclusive, End is exclusive [periodStart, periodEnd)")
    void testPeriodBoundariesInclusiveExclusive() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);

        // Exactly at periodStart (inclusive)
        createReading(deviceA1, new BigDecimal("5000.000000"), periodStart, ValidationStatus.VALID);
        // Exactly at periodEnd (exclusive)
        createReading(deviceA1, new BigDecimal("8000.000000"), periodEnd, ValidationStatus.VALID);

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        // Only the 5000 kg (5 tonnes) from periodStart must be included; periodEnd must be excluded
        assertEquals(new BigDecimal("5.0000"), s.getVerifiedEmission());
    }

    @Test
    @DisplayName("8. Multiple devices belonging to same company aggregate correctly")
    void testMultipleDevicesAggregate() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);

        createReading(deviceA1, new BigDecimal("12000.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID); // 12 t
        createReading(deviceA2, new BigDecimal("18000.000000"), periodStart.plus(2, ChronoUnit.DAYS), ValidationStatus.VALID); // 18 t

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        // 12 + 18 = 30 tonnes
        assertEquals(new BigDecimal("30.0000"), s.getVerifiedEmission());
    }

    @Test
    @DisplayName("9. Readings belonging to another company are excluded")
    void testReadingsFromOtherCompanyExcluded() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        createLimit(companyB, new BigDecimal("100.0000"), periodStart, periodEnd);

        createReading(deviceA1, new BigDecimal("15000.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID); // 15 t (Company A)
        createReading(deviceB, new BigDecimal("50000.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID); // 50 t (Company B)

        MonthlySettlement sA = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(new BigDecimal("15.0000"), sA.getVerifiedEmission());

        MonthlySettlement sB = settlementService.calculateSettlement(companyB.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(new BigDecimal("50.0000"), sB.getVerifiedEmission());
    }

    @Test
    @DisplayName("10. Missing readings are gaps and not converted to zero or interpolated")
    void testMissingReadingsAreNotSyntheticZeroes() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);

        // Only two actual readings are recorded with huge gaps between them
        Instant t1 = periodStart.plus(1, ChronoUnit.DAYS);
        Instant t2 = periodStart.plus(10, ChronoUnit.DAYS);
        createReading(deviceA1, new BigDecimal("2500.000000"), t1, ValidationStatus.VALID); // 2.5 t
        createReading(deviceA1, new BigDecimal("3500.000000"), t2, ValidationStatus.VALID); // 3.5 t

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        // Only the actual 6.0000 tonnes are counted, no synthetic records
        assertEquals(new BigDecimal("6.0000"), s.getVerifiedEmission());
    }

    // -------------------------------------------------------------
    // Calculation & Rounding Tests (11 - 18)
    // -------------------------------------------------------------

    @Test
    @DisplayName("11. kg to tonnes conversion is correct (sum / 1000)")
    void testKgToTonnesConversion() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        createReading(deviceA1, new BigDecimal("82400.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID);

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(new BigDecimal("82.4000"), s.getVerifiedEmission());
    }

    @Test
    @DisplayName("12 & 15. Surplus calculation and floor credit rounding (limit 100, emission 82.4 -> surplus 17.6, creditsIssued 17)")
    void testSurplusCalculationAndFloorRounding() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        createReading(deviceA1, new BigDecimal("82400.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID);

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(new BigDecimal("17.6000"), s.getSurplus());
        assertEquals(new BigDecimal("0.0000"), s.getDeficit());
        assertEquals(17L, s.getCreditsIssued());
        assertEquals(0L, s.getCreditsRequired());
        assertEquals(SettlementStatus.SURPLUS, s.getStatus());
    }

    @Test
    @DisplayName("13 & 16. Deficit calculation and ceiling credit rounding (limit 100, emission 115.2 -> deficit 15.2, creditsRequired 16)")
    void testDeficitCalculationAndCeilRounding() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        createReading(deviceA1, new BigDecimal("115200.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID);

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(new BigDecimal("0.0000"), s.getSurplus());
        assertEquals(new BigDecimal("15.2000"), s.getDeficit());
        assertEquals(0L, s.getCreditsIssued());
        assertEquals(16L, s.getCreditsRequired()); // ceil(15.2) = 16
        assertEquals(SettlementStatus.CREDIT_REQUIRED, s.getStatus());
    }

    @Test
    @DisplayName("13 & 16b. Exact integer deficit (limit 100, emission 115.0 -> deficit 15.0, creditsRequired 15)")
    void testDeficitExactIntegerCeilRounding() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        createReading(deviceA1, new BigDecimal("115000.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID);

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(new BigDecimal("0.0000"), s.getSurplus());
        assertEquals(new BigDecimal("15.0000"), s.getDeficit());
        assertEquals(0L, s.getCreditsIssued());
        assertEquals(15L, s.getCreditsRequired()); // ceil(15.0) = 15
        assertEquals(SettlementStatus.CREDIT_REQUIRED, s.getStatus());
    }

    @Test
    @DisplayName("14 & 25. Exact-limit case produces zero surplus/deficit, zero credits, status CALCULATED")
    void testExactLimitSettlement() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        createReading(deviceA1, new BigDecimal("100000.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID);

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(new BigDecimal("0.0000"), s.getSurplus());
        assertEquals(new BigDecimal("0.0000"), s.getDeficit());
        assertEquals(0L, s.getCreditsIssued());
        assertEquals(0L, s.getCreditsRequired());
        assertEquals(0L, s.getCreditsRetired());
        assertEquals(SettlementStatus.CALCULATED, s.getStatus());
        assertNotNull(s.getSettledAt());
    }

    @Test
    @DisplayName("17 & 18. Whole CCT credits and BigDecimal precision scale 4 maintained")
    void testBigDecimalScaleAndWholeCredits() {
        createLimit(companyA, new BigDecimal("50.1234"), periodStart, periodEnd);
        createReading(deviceA1, new BigDecimal("20123.400000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID); // 20.1234 t

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(4, s.getEmissionLimit().scale());
        assertEquals(4, s.getVerifiedEmission().scale());
        assertEquals(4, s.getSurplus().scale());
        assertEquals(4, s.getDeficit().scale());
        assertEquals(new BigDecimal("30.0000"), s.getSurplus());
        assertEquals(30L, s.getCreditsIssued());
    }

    // -------------------------------------------------------------
    // Limit Selection Tests (19 - 22)
    // -------------------------------------------------------------

    @Test
    @DisplayName("19. Correct applicable monthly limit is selected when multiple exist across time")
    void testCorrectEffectiveLimitSelected() {
        // Limit 1: Jan - Aug 2026 (expired)
        createLimit(companyA, new BigDecimal("80.0000"),
                Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-08-31T23:59:59Z"));

        // Limit 2: Sep 2026 (applicable)
        createLimit(companyA, new BigDecimal("120.0000"),
                Instant.parse("2026-09-01T00:00:00Z"), Instant.parse("2026-09-30T23:59:59Z"));

        // Limit 3: Oct - Dec 2026 (future)
        createLimit(companyA, new BigDecimal("150.0000"),
                Instant.parse("2026-10-01T00:00:00Z"), Instant.parse("2026-12-31T23:59:59Z"));

        createReading(deviceA1, new BigDecimal("50000.000000"), periodStart.plus(5, ChronoUnit.DAYS), ValidationStatus.VALID);

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        // Must have selected the 120 tonnes limit for September
        assertEquals(new BigDecimal("120.0000"), s.getEmissionLimit());
        assertEquals(new BigDecimal("70.0000"), s.getSurplus());
    }

    @Test
    @DisplayName("20. Expired limit is NOT selected, resulting in controlled failure if no valid limit covers period")
    void testExpiredLimitNotSelected() {
        // Only an expired limit exists
        createLimit(companyA, new BigDecimal("80.0000"),
                Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-08-31T23:59:59Z"));

        createReading(deviceA1, new BigDecimal("50000.000000"), periodStart.plus(5, ChronoUnit.DAYS), ValidationStatus.VALID);

        assertThrows(EmissionLimitNotFoundException.class, () ->
                settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH));
    }

    @Test
    @DisplayName("21. Future limit is NOT selected, resulting in controlled failure if no valid limit covers period")
    void testFutureLimitNotSelected() {
        // Only a future limit exists
        createLimit(companyA, new BigDecimal("150.0000"),
                Instant.parse("2026-10-01T00:00:00Z"), Instant.parse("2026-12-31T23:59:59Z"));

        createReading(deviceA1, new BigDecimal("50000.000000"), periodStart.plus(5, ChronoUnit.DAYS), ValidationStatus.VALID);

        assertThrows(EmissionLimitNotFoundException.class, () ->
                settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH));
    }

    @Test
    @DisplayName("22. Missing applicable limit produces controlled failure")
    void testMissingLimitProducesControlledFailure() {
        // No limits created for companyA at all
        createReading(deviceA1, new BigDecimal("50000.000000"), periodStart.plus(5, ChronoUnit.DAYS), ValidationStatus.VALID);

        EmissionLimitNotFoundException ex = assertThrows(EmissionLimitNotFoundException.class, () ->
                settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH));
        assertTrue(ex.getMessage().contains("No applicable monthly emission limit found"));
    }

    // -------------------------------------------------------------
    // Status & Credits Retired Tests (23 - 26)
    // -------------------------------------------------------------

    @Test
    @DisplayName("26. creditsRetired starts at 0 for newly calculated settlement")
    void testCreditsRetiredStartsAtZero() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        createReading(deviceA1, new BigDecimal("50000.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID);

        MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(0L, s.getCreditsRetired());
    }

    // -------------------------------------------------------------
    // Idempotency Tests (27 - 29)
    // -------------------------------------------------------------

    @Test
    @DisplayName("27 & 28. Settlement is idempotent: repeated calls return existing settlement without duplicate rows")
    void testSettlementIdempotency() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        createReading(deviceA1, new BigDecimal("60000.000000"), periodStart.plus(1, ChronoUnit.DAYS), ValidationStatus.VALID);

        // First call
        MonthlySettlement first = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertNotNull(first.getId());
        assertEquals(new BigDecimal("40.0000"), first.getSurplus());

        // Add more readings afterwards to ensure second call does NOT recalculate or modify
        createReading(deviceA1, new BigDecimal("20000.000000"), periodStart.plus(2, ChronoUnit.DAYS), ValidationStatus.VALID);

        // Second call
        MonthlySettlement second = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertEquals(first.getId(), second.getId());
        assertEquals(first.getVerifiedEmission(), second.getVerifiedEmission());
        assertEquals(first.getSurplus(), second.getSurplus());

        // Ensure exactly 1 record exists in repository
        assertEquals(1, monthlySettlementRepository.findByCompanyId(companyA.getId(), null).getTotalElements());
    }

    // -------------------------------------------------------------
    // Zero-Reading / No-Data Policy Tests
    // -------------------------------------------------------------

    @Test
    @DisplayName("Zero readings with REJECT policy throws NoValidReadingsException")
    void testZeroReadingsRejectPolicy() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        settlementProperties.setNoDataPolicy(SettlementProperties.NoDataPolicy.REJECT);

        NoValidReadingsException ex = assertThrows(NoValidReadingsException.class, () ->
                settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH));
        assertTrue(ex.getMessage().contains("No valid emission readings found"));
    }

    @Test
    @DisplayName("Zero readings with ZERO policy settles with 0 verified emissions")
    void testZeroReadingsZeroPolicy() {
        createLimit(companyA, new BigDecimal("100.0000"), periodStart, periodEnd);
        settlementProperties.setNoDataPolicy(SettlementProperties.NoDataPolicy.ZERO);

        try {
            MonthlySettlement s = settlementService.calculateSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
            assertEquals(new BigDecimal("0.0000"), s.getVerifiedEmission());
            assertEquals(new BigDecimal("100.0000"), s.getSurplus());
            assertEquals(100L, s.getCreditsIssued());
        } finally {
            settlementProperties.setNoDataPolicy(SettlementProperties.NoDataPolicy.REJECT);
        }
    }

    // -------------------------------------------------------------
    // Demo Mode Tests (36 - 37)
    // -------------------------------------------------------------

    @Test
    @DisplayName("36 & 37. DEMO mode uses short window and identical SettlementService calculation logic")
    void testDemoSettlement() {
        Instant now = Instant.now();
        // Limit covering now
        createLimit(companyA, new BigDecimal("50.0000"), now.minus(1, ChronoUnit.HOURS), now.plus(1, ChronoUnit.HOURS));

        // Reading in last 2 minutes
        createReading(deviceA1, new BigDecimal("15000.000000"), now.minus(2, ChronoUnit.MINUTES), ValidationStatus.VALID); // 15 t
        // Reading older than 10 minutes (outside 5-min demo window)
        createReading(deviceA1, new BigDecimal("30000.000000"), now.minus(10, ChronoUnit.MINUTES), ValidationStatus.VALID);

        MonthlySettlement s = settlementService.calculateDemoSettlement(companyA.getId(), TEST_YEAR, TEST_MONTH);
        assertNotNull(s);
        // Only the 15 tonnes within the last 5 minutes are included
        assertEquals(new BigDecimal("15.0000"), s.getVerifiedEmission());
        assertEquals(new BigDecimal("35.0000"), s.getSurplus());
        assertEquals(35L, s.getCreditsIssued());
        assertEquals(SettlementStatus.SURPLUS, s.getStatus());
    }
}
