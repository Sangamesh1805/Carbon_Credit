package com.carboncredit.repository;

import com.carboncredit.entity.CreditTransaction;
import com.carboncredit.entity.enums.CreditTransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CreditTransactionRepository extends JpaRepository<CreditTransaction, Long> {

    Page<CreditTransaction> findByCompanyId(Long companyId, Pageable pageable);

    Page<CreditTransaction> findByCompanyIdOrCounterpartyCompanyId(Long companyId, Long counterpartyCompanyId, Pageable pageable);

    Page<CreditTransaction> findByTransactionType(CreditTransactionType transactionType, Pageable pageable);

    Page<CreditTransaction> findByCompanyIdAndTransactionType(Long companyId, CreditTransactionType transactionType, Pageable pageable);

    Optional<CreditTransaction> findBySettlementIdAndTransactionType(Long settlementId, CreditTransactionType transactionType);

    Optional<CreditTransaction> findByBlockchainTransactionId(Long blockchainTxId);

    @org.springframework.data.jpa.repository.Query("SELECT COALESCE(SUM(c.amount), 0) FROM CreditTransaction c WHERE c.transactionType = :type")
    java.math.BigDecimal sumAmountByTransactionType(@org.springframework.data.repository.query.Param("type") CreditTransactionType type);

    boolean existsBySettlementIdAndTransactionType(Long settlementId, CreditTransactionType transactionType);

    boolean existsByBlockchainTransactionId(Long blockchainTxId);
}
