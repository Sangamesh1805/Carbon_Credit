package com.carboncredit.scheduler;

import com.carboncredit.config.SettlementProperties;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.service.SettlementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Scheduled task that executes monthly emission settlement shortly after UTC midnight
 * on the 1st of each month for the previous completed calendar month.
 *
 * Enforces:
 * - Settles only completed months (previous month), never the current incomplete month
 * - Idempotency ensures safety against server restarts and redundant runs
 * - Individual company failures are logged without aborting other companies
 */
@Component
public class MonthlySettlementScheduler {

    private static final Logger logger = LoggerFactory.getLogger(MonthlySettlementScheduler.class);

    private final SettlementService settlementService;
    private final CompanyRepository companyRepository;
    private final SettlementProperties settlementProperties;

    public MonthlySettlementScheduler(SettlementService settlementService,
                                      CompanyRepository companyRepository,
                                      SettlementProperties settlementProperties) {
        this.settlementService = settlementService;
        this.companyRepository = companyRepository;
        this.settlementProperties = settlementProperties;
    }

    /**
     * Scheduled entry point running on cron expression (default 00:05:00 on day 1 of month).
     */
    @Scheduled(cron = "${app.settlement.scheduler.cron:0 5 0 1 * ?}")
    public void runMonthlySettlement() {
        if (!settlementProperties.getScheduler().isEnabled()) {
            logger.debug("Monthly settlement scheduler is disabled. Skipping execution.");
            return;
        }

        // Always target the previous completed month in UTC
        ZonedDateTime nowUtc = ZonedDateTime.now(ZoneOffset.UTC);
        ZonedDateTime previousMonth = nowUtc.minusMonths(1);
        int targetYear = previousMonth.getYear();
        int targetMonth = previousMonth.getMonthValue();

        logger.info("Starting scheduled monthly emission settlement for completed period: {}/{}", targetYear, targetMonth);
        processSettlementForPeriod(targetYear, targetMonth);
    }

    /**
     * Executes settlement for all active companies for a given completed period.
     * Exposed to facilitate direct testing and operational triggers.
     */
    public int processSettlementForPeriod(int year, int month) {
        List<Company> activeCompanies = companyRepository.findByStatus(CompanyStatus.ACTIVE);
        logger.info("Found {} active companies to process for period {}/{}", activeCompanies.size(), year, month);

        int successCount = 0;
        for (Company company : activeCompanies) {
            try {
                settlementService.calculateSettlement(company.getId(), year, month);
                successCount++;
            } catch (Exception e) {
                logger.error("Failed to process monthly settlement for company [{}] (ID: {}) for period {}/{}: {}",
                        company.getName(), company.getId(), year, month, e.getMessage(), e);
            }
        }
        logger.info("Monthly settlement completed for period {}/{}: {}/{} companies processed successfully",
                year, month, successCount, activeCompanies.size());
        return successCount;
    }
}
