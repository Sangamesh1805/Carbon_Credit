package com.carboncredit.service;

import com.carboncredit.dto.AdminCompanyRequest;
import com.carboncredit.dto.AdminCompanyResponse;
import com.carboncredit.dto.AdminCompanyStatusRequest;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.enums.CompanyStatus;
import com.carboncredit.exception.ConflictException;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CompanyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AdminCompanyService {

    private static final Logger log = LoggerFactory.getLogger(AdminCompanyService.class);

    private final CompanyRepository companyRepository;

    public AdminCompanyService(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    @Transactional(readOnly = true)
    public Page<AdminCompanyResponse> getCompanies(CompanyStatus status, String search, Pageable pageable) {
        Page<Company> page;
        if (status != null) {
            page = companyRepository.findByStatus(status, pageable);
        } else if (search != null && !search.trim().isEmpty()) {
            page = companyRepository.findByNameContainingIgnoreCase(search.trim(), pageable);
        } else {
            page = companyRepository.findAll(pageable);
        }
        return page.map(AdminCompanyResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public AdminCompanyResponse getCompanyById(Long id) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + id));
        return AdminCompanyResponse.fromEntity(company);
    }

    public AdminCompanyResponse createCompany(AdminCompanyRequest request) {
        if (companyRepository.existsByRegistrationNumber(request.getRegistrationNumber())) {
            throw new ConflictException("Company with registration number already exists: " + request.getRegistrationNumber());
        }

        Company company = new Company();
        company.setName(request.getName());
        company.setRegistrationNumber(request.getRegistrationNumber());
        company.setIndustryType(request.getIndustryType());
        company.setContactEmail(request.getContactEmail());
        company.setStatus(request.getStatus() != null ? request.getStatus() : CompanyStatus.PENDING);

        Company saved = companyRepository.save(company);
        log.info("Created company id={} name={} regNo={}", saved.getId(), saved.getName(), saved.getRegistrationNumber());
        return AdminCompanyResponse.fromEntity(saved);
    }

    public AdminCompanyResponse updateCompany(Long id, AdminCompanyRequest request) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + id));

        if (!company.getRegistrationNumber().equalsIgnoreCase(request.getRegistrationNumber())
                && companyRepository.existsByRegistrationNumber(request.getRegistrationNumber())) {
            throw new ConflictException("Company with registration number already exists: " + request.getRegistrationNumber());
        }

        company.setName(request.getName());
        company.setRegistrationNumber(request.getRegistrationNumber());
        company.setIndustryType(request.getIndustryType());
        company.setContactEmail(request.getContactEmail());
        if (request.getStatus() != null) {
            company.setStatus(request.getStatus());
        }

        Company updated = companyRepository.save(company);
        log.info("Updated company id={} name={}", updated.getId(), updated.getName());
        return AdminCompanyResponse.fromEntity(updated);
    }

    public AdminCompanyResponse updateCompanyStatus(Long id, AdminCompanyStatusRequest request) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + id));

        CompanyStatus oldStatus = company.getStatus();
        company.setStatus(request.getStatus());
        Company updated = companyRepository.save(company);
        log.info("Changed status of company id={} from {} to {}", id, oldStatus, request.getStatus());
        return AdminCompanyResponse.fromEntity(updated);
    }
}
