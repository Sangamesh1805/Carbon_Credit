package com.carboncredit.service;

import com.carboncredit.dto.AdminEmissionLimitRequest;
import com.carboncredit.dto.AdminEmissionLimitResponse;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.PeriodType;
import com.carboncredit.exception.BadRequestException;
import com.carboncredit.exception.ConflictException;
import com.carboncredit.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminEmissionLimitServiceTest {

    @Autowired private AdminEmissionLimitService limitService;
    @Autowired private CompanyRepository companyRepository;

    private Company company;

    @BeforeEach
    void setUp() {
        company = new Company();
        company.setName("Steel Mill Ltd");
        company.setRegistrationNumber("REG-STEEL-001");
        company.setStatus(CompanyStatus.ACTIVE);
        company = companyRepository.saveAndFlush(company);
    }

    @Test
    @DisplayName("Creating initial limit succeeds")
    void testCreateInitialLimit_Success() {
        AdminEmissionLimitRequest req = new AdminEmissionLimitRequest();
        req.setLimitTonnes(new BigDecimal("250.00"));
        req.setPeriodType(PeriodType.MONTHLY);
        req.setEffectiveFrom(Instant.now().minus(30, ChronoUnit.DAYS));
        req.setEffectiveTo(Instant.now().plus(30, ChronoUnit.DAYS));

        AdminEmissionLimitResponse res = limitService.createLimit(company.getId(), req);
        assertNotNull(res.getId());
        assertEquals(new BigDecimal("250.00"), res.getLimitTonnes());
    }

    @Test
    @DisplayName("Creating overlapping limit is rejected with ConflictException")
    void testCreateOverlappingLimit_Rejected() {
        Instant now = Instant.now();

        // 1. Create first limit: [now, now + 60 days]
        AdminEmissionLimitRequest req1 = new AdminEmissionLimitRequest();
        req1.setLimitTonnes(new BigDecimal("100.00"));
        req1.setPeriodType(PeriodType.MONTHLY);
        req1.setEffectiveFrom(now);
        req1.setEffectiveTo(now.plus(60, ChronoUnit.DAYS));
        limitService.createLimit(company.getId(), req1);

        // 2. Attempt overlapping limit: [now + 30 days, now + 90 days]
        AdminEmissionLimitRequest req2 = new AdminEmissionLimitRequest();
        req2.setLimitTonnes(new BigDecimal("120.00"));
        req2.setPeriodType(PeriodType.MONTHLY);
        req2.setEffectiveFrom(now.plus(30, ChronoUnit.DAYS));
        req2.setEffectiveTo(now.plus(90, ChronoUnit.DAYS));

        assertThrows(ConflictException.class, () -> limitService.createLimit(company.getId(), req2));
    }

    @Test
    @DisplayName("Creating non-overlapping consecutive limit succeeds")
    void testCreateNonOverlappingLimit_Success() {
        Instant now = Instant.now();

        AdminEmissionLimitRequest req1 = new AdminEmissionLimitRequest();
        req1.setLimitTonnes(new BigDecimal("100.00"));
        req1.setPeriodType(PeriodType.MONTHLY);
        req1.setEffectiveFrom(now);
        req1.setEffectiveTo(now.plus(30, ChronoUnit.DAYS));
        limitService.createLimit(company.getId(), req1);

        AdminEmissionLimitRequest req2 = new AdminEmissionLimitRequest();
        req2.setLimitTonnes(new BigDecimal("120.00"));
        req2.setPeriodType(PeriodType.MONTHLY);
        req2.setEffectiveFrom(now.plus(31, ChronoUnit.DAYS));
        req2.setEffectiveTo(now.plus(60, ChronoUnit.DAYS));

        AdminEmissionLimitResponse res2 = limitService.createLimit(company.getId(), req2);
        assertNotNull(res2.getId());
    }

    @Test
    @DisplayName("Invalid date range (effectiveTo before effectiveFrom) throws BadRequestException")
    void testInvalidDates_BadRequest() {
        AdminEmissionLimitRequest req = new AdminEmissionLimitRequest();
        req.setLimitTonnes(new BigDecimal("100.00"));
        req.setEffectiveFrom(Instant.now());
        req.setEffectiveTo(Instant.now().minus(5, ChronoUnit.DAYS));

        assertThrows(BadRequestException.class, () -> limitService.createLimit(company.getId(), req));
    }
}
