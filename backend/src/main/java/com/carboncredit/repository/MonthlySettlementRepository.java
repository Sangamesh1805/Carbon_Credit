package com.carboncredit.repository;

import com.carboncredit.entity.MonthlySettlement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MonthlySettlementRepository
        extends JpaRepository<MonthlySettlement, Long>, JpaSpecificationExecutor<MonthlySettlement> {

    Optional<MonthlySettlement> findByCompanyIdAndYearAndMonth(Long companyId, int year, int month);

    @EntityGraph(attributePaths = "company")
    Page<MonthlySettlement> findByCompanyId(Long companyId, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "company")
    Page<MonthlySettlement> findAll(org.springframework.data.jpa.domain.Specification<MonthlySettlement> spec,
            Pageable pageable);

    Optional<MonthlySettlement> findByIdAndCompanyId(Long id, Long companyId);

    @org.springframework.data.jpa.repository.Query("SELECT s FROM MonthlySettlement s JOIN FETCH s.company WHERE s.id = :id")
    Optional<MonthlySettlement> findByIdWithCompany(@org.springframework.data.repository.query.Param("id") Long id);

    long countByStatus(com.carboncredit.entity.enums.SettlementStatus status);

    boolean existsByCompanyIdAndYearAndMonth(Long companyId, int year, int month);
}
