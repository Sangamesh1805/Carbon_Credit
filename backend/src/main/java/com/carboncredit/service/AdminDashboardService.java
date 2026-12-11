package com.carboncredit.service;

import com.carboncredit.dto.AdminDashboardResponse;
import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.entity.enums.CreditTransactionType;
import com.carboncredit.entity.enums.IoTDeviceStatus;
import com.carboncredit.entity.enums.SettlementStatus;
import com.carboncredit.entity.enums.ValidationStatus;
import com.carboncredit.repository.BlockchainTransactionRepository;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.CreditTransactionRepository;
import com.carboncredit.repository.EmissionReadingRepository;
import com.carboncredit.repository.IoTDeviceRepository;
import com.carboncredit.repository.MonthlySettlementRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@Transactional(readOnly = true)
public class AdminDashboardService {

    private final CompanyRepository companyRepository;
    private final IoTDeviceRepository deviceRepository;
    private final EmissionReadingRepository emissionReadingRepository;
    private final MonthlySettlementRepository settlementRepository;
    private final CreditTransactionRepository creditTransactionRepository;
    private final BlockchainTransactionRepository blockchainTransactionRepository;

    public AdminDashboardService(CompanyRepository companyRepository,
                                 IoTDeviceRepository deviceRepository,
                                 EmissionReadingRepository emissionReadingRepository,
                                 MonthlySettlementRepository settlementRepository,
                                 CreditTransactionRepository creditTransactionRepository,
                                 BlockchainTransactionRepository blockchainTransactionRepository) {
        this.companyRepository = companyRepository;
        this.deviceRepository = deviceRepository;
        this.emissionReadingRepository = emissionReadingRepository;
        this.settlementRepository = settlementRepository;
        this.creditTransactionRepository = creditTransactionRepository;
        this.blockchainTransactionRepository = blockchainTransactionRepository;
    }

    public AdminDashboardResponse getDashboardStats() {
        AdminDashboardResponse response = new AdminDashboardResponse();

        // 1. Company stats
        AdminDashboardResponse.CompanyStats companyStats = new AdminDashboardResponse.CompanyStats();
        companyStats.setTotal(companyRepository.count());
        companyStats.setActive(companyRepository.findByStatus(CompanyStatus.ACTIVE).size());
        companyStats.setPending(companyRepository.findByStatus(CompanyStatus.PENDING).size());
        companyStats.setSuspended(companyRepository.findByStatus(CompanyStatus.SUSPENDED).size());
        companyStats.setInactive(companyRepository.findByStatus(CompanyStatus.DEACTIVATED).size());
        response.setCompanies(companyStats);

        // 2. Device stats
        AdminDashboardResponse.DeviceStats deviceStats = new AdminDashboardResponse.DeviceStats();
        deviceStats.setTotal(deviceRepository.count());
        deviceStats.setActive(deviceRepository.countByStatus(IoTDeviceStatus.ACTIVE));
        deviceStats.setInactive(deviceRepository.countByStatus(IoTDeviceStatus.INACTIVE)
                + deviceRepository.countByStatus(IoTDeviceStatus.DECOMMISSIONED));
        // Calculate health metrics across active devices
        long online = 0;
        long stale = 0;
        long offline = 0;
        java.time.Instant now = java.time.Instant.now();
        java.time.Instant fiveMinAgo = now.minus(5, java.time.temporal.ChronoUnit.MINUTES);
        java.time.Instant thirtyMinAgo = now.minus(30, java.time.temporal.ChronoUnit.MINUTES);
        for (var device : deviceRepository.findAll()) {
            if (device.getLastSeenAt() == null || device.getLastSeenAt().isBefore(thirtyMinAgo)) {
                offline++;
            } else if (device.getLastSeenAt().isBefore(fiveMinAgo)) {
                stale++;
            } else {
                online++;
            }
        }
        deviceStats.setOnline(online);
        deviceStats.setStale(stale);
        deviceStats.setOffline(offline);
        response.setDevices(deviceStats);

        // 3. Emission stats
        AdminDashboardResponse.EmissionStats emissionStats = new AdminDashboardResponse.EmissionStats();
        BigDecimal totalKg = emissionReadingRepository.sumEstimatedKgCo2ByValidationStatus(ValidationStatus.VALID);
        if (totalKg == null) {
            totalKg = BigDecimal.ZERO;
        }
        BigDecimal totalTonnes = totalKg.divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP);
        emissionStats.setRecentEmissionTonnes(totalTonnes);
        long validReadings = emissionReadingRepository.countByValidationStatus(ValidationStatus.VALID);
        long invalidReadings = emissionReadingRepository.countByValidationStatus(ValidationStatus.INVALID);
        long duplicateReadings = emissionReadingRepository.countByValidationStatus(ValidationStatus.DUPLICATE);
        long suspiciousReadings = emissionReadingRepository.countByValidationStatus(ValidationStatus.SUSPICIOUS);
        emissionStats.setValidReadings(validReadings);
        emissionStats.setInvalidReadings(invalidReadings);
        emissionStats.setDuplicateReadings(duplicateReadings);
        emissionStats.setSuspiciousReadings(suspiciousReadings);
        emissionStats.setTotalReadings(validReadings + invalidReadings + duplicateReadings + suspiciousReadings);
        response.setEmissions(emissionStats);

        // 4. Settlement stats
        AdminDashboardResponse.SettlementStats settlementStats = new AdminDashboardResponse.SettlementStats();
        settlementStats.setTotal(settlementRepository.count());
        settlementStats.setSurplus(settlementRepository.countByStatus(SettlementStatus.SURPLUS));
        settlementStats.setDeficit(settlementRepository.countByStatus(SettlementStatus.CREDIT_REQUIRED));
        settlementStats.setPending(settlementRepository.countByStatus(SettlementStatus.PENDING)
                + settlementRepository.countByStatus(SettlementStatus.CALCULATED));
        settlementStats.setIssuancePending(settlementRepository.countByStatus(SettlementStatus.ISSUANCE_PENDING));
        settlementStats.setIssued(settlementRepository.countByStatus(SettlementStatus.ISSUED));
        settlementStats.setIssuanceFailed(settlementRepository.countByStatus(SettlementStatus.ISSUANCE_FAILED));
        settlementStats.setPartiallyResolved(settlementRepository.countByStatus(SettlementStatus.PARTIALLY_RESOLVED));
        settlementStats.setResolved(settlementRepository.countByStatus(SettlementStatus.RESOLVED));
        response.setSettlements(settlementStats);

        // 5. Credit stats
        AdminDashboardResponse.CreditStats creditStats = new AdminDashboardResponse.CreditStats();
        BigDecimal totalIssued = creditTransactionRepository.sumAmountByTransactionType(CreditTransactionType.ISSUANCE);
        BigDecimal totalRetired = creditTransactionRepository.sumAmountByTransactionType(CreditTransactionType.RETIREMENT);
        BigDecimal totalPurchased = creditTransactionRepository.sumAmountByTransactionType(CreditTransactionType.PURCHASE);
        BigDecimal totalSold = creditTransactionRepository.sumAmountByTransactionType(CreditTransactionType.SALE);
        BigDecimal totalTransferred = creditTransactionRepository.sumAmountByTransactionType(CreditTransactionType.TRANSFER);
        creditStats.setTotalIssued(totalIssued != null ? totalIssued.longValue() : 0L);
        creditStats.setTotalRetired(totalRetired != null ? totalRetired.longValue() : 0L);
        creditStats.setTotalPurchased(totalPurchased != null ? totalPurchased.longValue() : 0L);
        creditStats.setTotalSold(totalSold != null ? totalSold.longValue() : 0L);
        creditStats.setTotalTransferred(totalTransferred != null ? totalTransferred.longValue() : 0L);
        response.setCredits(creditStats);

        // 6. Blockchain stats
        AdminDashboardResponse.BlockchainStats blockchainStats = new AdminDashboardResponse.BlockchainStats();
        blockchainStats.setPending(blockchainTransactionRepository.countByStatus(BlockchainTransactionStatus.PENDING));
        blockchainStats.setConfirmed(blockchainTransactionRepository.countByStatus(BlockchainTransactionStatus.CONFIRMED));
        blockchainStats.setFailed(blockchainTransactionRepository.countByStatus(BlockchainTransactionStatus.FAILED));
        response.setBlockchain(blockchainStats);

        return response;
    }
}
