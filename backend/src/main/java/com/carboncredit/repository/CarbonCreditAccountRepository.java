package com.carboncredit.repository;

import com.carboncredit.entity.CarbonCreditAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CarbonCreditAccountRepository extends JpaRepository<CarbonCreditAccount, Long> {

    Optional<CarbonCreditAccount> findByCompanyId(Long companyId);

    boolean existsByCompanyId(Long companyId);
}
