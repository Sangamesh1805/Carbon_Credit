package com.carboncredit.repository;

import com.carboncredit.entity.Company;
import com.carboncredit.entity.enums.CompanyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyRepository extends JpaRepository<Company, Long> {

    Optional<Company> findByRegistrationNumber(String registrationNumber);

    Optional<Company> findByWalletAddress(String walletAddress);

    List<Company> findByStatus(CompanyStatus status);

    org.springframework.data.domain.Page<Company> findByStatus(CompanyStatus status, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<Company> findByNameContainingIgnoreCase(String name, org.springframework.data.domain.Pageable pageable);

    boolean existsByRegistrationNumber(String registrationNumber);

    boolean existsByWalletAddress(String walletAddress);
}
