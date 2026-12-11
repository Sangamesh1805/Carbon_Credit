package com.carboncredit.repository;

import com.carboncredit.entity.MarketplaceListing;
import com.carboncredit.entity.enums.MarketplaceListingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MarketplaceListingRepository extends JpaRepository<MarketplaceListing, Long> {

    Optional<MarketplaceListing> findByBlockchainListingId(Long blockchainListingId);

    Page<MarketplaceListing> findByCompanyId(Long companyId, Pageable pageable);

    Page<MarketplaceListing> findByCompanyIdAndStatus(Long companyId, MarketplaceListingStatus status, Pageable pageable);

    Page<MarketplaceListing> findByStatus(MarketplaceListingStatus status, Pageable pageable);

    Page<MarketplaceListing> findByActiveTrue(Pageable pageable);

    Page<MarketplaceListing> findByActiveTrueAndCompanyIdNot(Long companyId, Pageable pageable);

    Page<MarketplaceListing> findByCompanyIdNot(Long companyId, Pageable pageable);
}
