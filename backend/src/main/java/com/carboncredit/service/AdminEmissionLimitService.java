package com.carboncredit.service;

import com.carboncredit.dto.AdminEmissionLimitRequest;
import com.carboncredit.dto.AdminEmissionLimitResponse;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.EmissionLimit;
import com.carboncredit.entity.enums.PeriodType;
import com.carboncredit.exception.BadRequestException;
import com.carboncredit.exception.ConflictException;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.EmissionLimitRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class AdminEmissionLimitService {

    private static final Logger log = LoggerFactory.getLogger(AdminEmissionLimitService.class);

    private final EmissionLimitRepository emissionLimitRepository;
    private final CompanyRepository companyRepository;

    public AdminEmissionLimitService(EmissionLimitRepository emissionLimitRepository,
                                     CompanyRepository companyRepository) {
        this.emissionLimitRepository = emissionLimitRepository;
        this.companyRepository = companyRepository;
    }

    @Transactional(readOnly = true)
    public Page<AdminEmissionLimitResponse> getLimitsByCompany(Long companyId, Pageable pageable) {
        if (!companyRepository.existsById(companyId)) {
            throw new ResourceNotFoundException("Company not found with id: " + companyId);
        }
        return emissionLimitRepository.findByCompanyId(companyId, pageable)
                .map(AdminEmissionLimitResponse::fromEntity);
    }

    public AdminEmissionLimitResponse createLimit(Long companyId, AdminEmissionLimitRequest request) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));

        validateDates(request);

        // Check for overlapping limits for the same company
        List<EmissionLimit> overlaps = emissionLimitRepository.findOverlappingLimits(
                companyId, request.getEffectiveFrom(), request.getEffectiveTo());

        if (!overlaps.isEmpty()) {
            throw new ConflictException("Emission limit overlaps with existing limit (id=" +
                    overlaps.get(0).getId() + ") for company id=" + companyId);
        }

        EmissionLimit limit = new EmissionLimit();
        limit.setCompany(company);
        limit.setLimitTonnes(request.getLimitTonnes());
        limit.setPeriodType(request.getPeriodType() != null ? request.getPeriodType() : PeriodType.MONTHLY);
        limit.setEffectiveFrom(request.getEffectiveFrom());
        limit.setEffectiveTo(request.getEffectiveTo());

        EmissionLimit saved = emissionLimitRepository.save(limit);
        log.info("Created emission limit id={} companyId={} limitTonnes={}",
                saved.getId(), companyId, saved.getLimitTonnes());
        return AdminEmissionLimitResponse.fromEntity(saved);
    }

    public AdminEmissionLimitResponse updateLimit(Long companyId, Long limitId, AdminEmissionLimitRequest request) {
        EmissionLimit limit = emissionLimitRepository.findById(limitId)
                .orElseThrow(() -> new ResourceNotFoundException("Emission limit not found with id: " + limitId));

        if (!limit.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Emission limit " + limitId + " does not belong to company " + companyId);
        }

        validateDates(request);

        // Check overlapping excluding current limit
        List<EmissionLimit> overlaps = emissionLimitRepository.findOverlappingLimitsExcludingId(
                companyId, limitId, request.getEffectiveFrom(), request.getEffectiveTo());

        if (!overlaps.isEmpty()) {
            throw new ConflictException("Updated emission limit overlaps with existing limit (id=" +
                    overlaps.get(0).getId() + ") for company id=" + companyId);
        }

        limit.setLimitTonnes(request.getLimitTonnes());
        if (request.getPeriodType() != null) {
            limit.setPeriodType(request.getPeriodType());
        }
        limit.setEffectiveFrom(request.getEffectiveFrom());
        limit.setEffectiveTo(request.getEffectiveTo());

        EmissionLimit saved = emissionLimitRepository.save(limit);
        log.info("Updated emission limit id={} companyId={} limitTonnes={}",
                saved.getId(), companyId, saved.getLimitTonnes());
        return AdminEmissionLimitResponse.fromEntity(saved);
    }

    private void validateDates(AdminEmissionLimitRequest request) {
        if (request.getEffectiveTo() != null && request.getEffectiveTo().isBefore(request.getEffectiveFrom())) {
            throw new BadRequestException("effectiveTo cannot be before effectiveFrom");
        }
    }
}
