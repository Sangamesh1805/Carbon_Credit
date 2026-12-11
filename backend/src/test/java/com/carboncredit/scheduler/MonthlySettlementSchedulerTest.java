package com.carboncredit.scheduler;

import com.carboncredit.config.SettlementProperties;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.EmissionLimit;
import com.carboncredit.entity.EmissionReading;
import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.IoTDeviceStatus;
import com.carboncredit.entity.enums.PeriodType;
import com.carboncredit.entity.enums.ValidationStatus;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.EmissionLimitRepository;
import com.carboncredit.repository.EmissionReadingRepository;
import com.carboncredit.repository.IoTDeviceRepository;
import com.carboncredit.repository.MonthlySettlementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MonthlySettlementSchedulerTest {

    @Autowired private MonthlySettlementScheduler scheduler;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private IoTDeviceRepository ioTDeviceRepository;
    @Autowired private EmissionReadingRepository emissionReadingRepository;
    @Autowired private EmissionLimitRepository emissionLimitRepository;
    @Autowired private MonthlySettlementRepository monthlySettlementRepository;
    @Autowired private SettlementProperties settlementProperties;

    private Company activeCompany;
    private Company pendingCompany;
    private IoTDevice device;

    @BeforeEach
    void setUp() {
        activeCompany = new Company();
        activeCompany.setName("Active Corp");
        activeCompany.setRegistrationNumber("REG-ACT-01");
        activeCompany.setStatus(CompanyStatus.ACTIVE);
        activeCompany = companyRepository.saveAndFlush(activeCompany);

        pendingCompany = new Company();
        pendingCompany.setName("Pending Corp");
        pendingCompany.setRegistrationNumber("REG-PEN-02");
        pendingCompany.setStatus(CompanyStatus.PENDING);
        pendingCompany = companyRepository.saveAndFlush(pendingCompany);

        device = new IoTDevice();
        device.setDeviceId("ESP32-SCHED");
        device.setName("Scheduler Stack");
        device.setCompany(activeCompany);
        device.setFlowRate(new BigDecimal("10.000000"));
        device.setStatus(IoTDeviceStatus.ACTIVE);
        device = ioTDeviceRepository.saveAndFlush(device);
    }

    @Test
    @DisplayName("34 & 35. Scheduler targets previous completed UTC month and never current incomplete month")
    void testSchedulerTargetsPreviousCompletedMonth() {
        ZonedDateTime nowUtc = ZonedDateTime.now(ZoneOffset.UTC);
        ZonedDateTime prevMonth = nowUtc.minusMonths(1);
        int prevYear = prevMonth.getYear();
        int prevMonthValue = prevMonth.getMonthValue();

        int currentYear = nowUtc.getYear();
        int currentMonthValue = nowUtc.getMonthValue();

        // Setup limit & readings for the previous completed month
        YearMonth ymPrev = YearMonth.of(prevYear, prevMonthValue);
        Instant prevStart = ymPrev.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant prevEnd = ymPrev.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        EmissionLimit limit = new EmissionLimit();
        limit.setCompany(activeCompany);
        limit.setLimitTonnes(new BigDecimal("100.0000"));
        limit.setPeriodType(PeriodType.MONTHLY);
        limit.setEffectiveFrom(prevStart);
        limit.setEffectiveTo(prevEnd);
        emissionLimitRepository.saveAndFlush(limit);

        EmissionReading reading = new EmissionReading();
        reading.setDevice(device);
        reading.setCo2Ppm(new BigDecimal("500.0000"));
        reading.setFlowRate(device.getFlowRate());
        reading.setEstimatedKgCo2(new BigDecimal("50000.000000"));
        reading.setTimestamp(prevStart.plus(5, ChronoUnit.DAYS));
        reading.setValidationStatus(ValidationStatus.VALID);
        emissionReadingRepository.saveAndFlush(reading);

        // Temporarily enable scheduler and execute runMonthlySettlement()
        settlementProperties.getScheduler().setEnabled(true);
        try {
            scheduler.runMonthlySettlement();

            // Verify that settlement exists for previous completed month
            assertTrue(monthlySettlementRepository.existsByCompanyIdAndYearAndMonth(
                    activeCompany.getId(), prevYear, prevMonthValue),
                    "Settlement should exist for previous completed month");

            // Verify that current incomplete month was NOT settled
            assertFalse(monthlySettlementRepository.existsByCompanyIdAndYearAndMonth(
                    activeCompany.getId(), currentYear, currentMonthValue),
                    "Current incomplete month must NEVER be settled by default scheduler run");

            // Pending company should not have a settlement
            assertFalse(monthlySettlementRepository.existsByCompanyIdAndYearAndMonth(
                    pendingCompany.getId(), prevYear, prevMonthValue),
                    "Non-active company must not be settled");
        } finally {
            settlementProperties.getScheduler().setEnabled(false);
        }
    }

    @Test
    @DisplayName("29. Scheduler restart/repeated execution is idempotent and does not create duplicate records")
    void testSchedulerRestartIsIdempotent() {
        int year = 2026;
        int month = 8;
        YearMonth ym = YearMonth.of(year, month);
        Instant start = ym.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = ym.plusMonths(1).atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        EmissionLimit limit = new EmissionLimit();
        limit.setCompany(activeCompany);
        limit.setLimitTonnes(new BigDecimal("100.0000"));
        limit.setPeriodType(PeriodType.MONTHLY);
        limit.setEffectiveFrom(start);
        limit.setEffectiveTo(end);
        emissionLimitRepository.saveAndFlush(limit);

        EmissionReading reading = new EmissionReading();
        reading.setDevice(device);
        reading.setCo2Ppm(new BigDecimal("500.0000"));
        reading.setFlowRate(device.getFlowRate());
        reading.setEstimatedKgCo2(new BigDecimal("40000.000000"));
        reading.setTimestamp(start.plus(5, ChronoUnit.DAYS));
        reading.setValidationStatus(ValidationStatus.VALID);
        emissionReadingRepository.saveAndFlush(reading);

        // First execution
        int processed1 = scheduler.processSettlementForPeriod(year, month);
        assertEquals(1, processed1);

        // Second execution (simulating scheduler restart or re-run)
        int processed2 = scheduler.processSettlementForPeriod(year, month);
        assertEquals(1, processed2);

        // Verify only 1 settlement record exists
        assertEquals(1, monthlySettlementRepository.findByCompanyId(activeCompany.getId(), null).getTotalElements());
    }
}
