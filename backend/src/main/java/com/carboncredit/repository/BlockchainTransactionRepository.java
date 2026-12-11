package com.carboncredit.repository;

import com.carboncredit.entity.BlockchainTransaction;
import com.carboncredit.entity.enums.BlockchainTransactionStatus;
import com.carboncredit.entity.enums.BlockchainTransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BlockchainTransactionRepository extends JpaRepository<BlockchainTransaction, Long> {

    Optional<BlockchainTransaction> findByTxHash(String txHash);

    List<BlockchainTransaction> findByStatus(BlockchainTransactionStatus status);

    Page<BlockchainTransaction> findByStatus(BlockchainTransactionStatus status, Pageable pageable);

    Page<BlockchainTransaction> findByCompanyId(Long companyId, Pageable pageable);

    Page<BlockchainTransaction> findByCompanyIdAndStatus(Long companyId, BlockchainTransactionStatus status, Pageable pageable);

    List<BlockchainTransaction> findBySettlementId(Long settlementId);

    Optional<BlockchainTransaction> findBySettlementIdAndTransactionType(Long settlementId, BlockchainTransactionType transactionType);

    long countByStatus(BlockchainTransactionStatus status);

    boolean existsByTxHash(String txHash);
}
