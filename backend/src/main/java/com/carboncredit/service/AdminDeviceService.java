package com.carboncredit.service;

import com.carboncredit.dto.AdminDeviceProvisionResponse;
import com.carboncredit.dto.AdminDeviceRequest;
import com.carboncredit.dto.AdminDeviceResponse;
import com.carboncredit.dto.AdminDeviceStatusRequest;
import com.carboncredit.entity.Company;
import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.enums.IoTDeviceStatus;
import com.carboncredit.exception.ConflictException;
import com.carboncredit.exception.ResourceNotFoundException;
import com.carboncredit.repository.CompanyRepository;
import com.carboncredit.repository.IoTDeviceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;

@Service
@Transactional
public class AdminDeviceService {

    private static final Logger log = LoggerFactory.getLogger(AdminDeviceService.class);

    private final IoTDeviceRepository deviceRepository;
    private final CompanyRepository companyRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    public AdminDeviceService(IoTDeviceRepository deviceRepository,
                              CompanyRepository companyRepository,
                              PasswordEncoder passwordEncoder) {
        this.deviceRepository = deviceRepository;
        this.companyRepository = companyRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public Page<AdminDeviceResponse> getDevices(Long companyId, IoTDeviceStatus status, Pageable pageable) {
        Page<IoTDevice> page;
        if (companyId != null && status != null) {
            page = deviceRepository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else if (companyId != null) {
            page = deviceRepository.findByCompanyId(companyId, pageable);
        } else if (status != null) {
            page = deviceRepository.findByStatus(status, pageable);
        } else {
            page = deviceRepository.findAll(pageable);
        }
        return page.map(AdminDeviceResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public AdminDeviceResponse getDeviceById(Long id) {
        IoTDevice device = deviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Device not found with id: " + id));
        return AdminDeviceResponse.fromEntity(device);
    }

    public AdminDeviceProvisionResponse provisionDevice(AdminDeviceRequest request) {
        if (deviceRepository.existsByDeviceId(request.getDeviceId().trim())) {
            throw new ConflictException("Device with deviceId already exists: " + request.getDeviceId());
        }

        Company company = companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + request.getCompanyId()));

        // Generate 32-byte secure random device secret
        byte[] secretBytes = new byte[32];
        secureRandom.nextBytes(secretBytes);
        String rawSecret = Base64.getUrlEncoder().withoutPadding().encodeToString(secretBytes);

        IoTDevice device = new IoTDevice();
        device.setDeviceId(request.getDeviceId().trim());
        device.setName(request.getName() != null && !request.getName().trim().isEmpty() ? request.getName().trim() : request.getDeviceId().trim());
        device.setCompany(company);
        device.setDeviceSecretHash(passwordEncoder.encode(rawSecret));
        device.setFlowRate(request.getFlowRate());
        device.setStatus(IoTDeviceStatus.ACTIVE);

        IoTDevice saved = deviceRepository.save(device);

        // Security: NEVER log rawSecret!
        log.info("Provisioned new IoT device id={} deviceId={} for company id={}",
                saved.getId(), saved.getDeviceId(), company.getId());

        AdminDeviceResponse deviceResponse = AdminDeviceResponse.fromEntity(saved);
        return new AdminDeviceProvisionResponse(deviceResponse, rawSecret);
    }

    public AdminDeviceResponse updateDeviceStatus(Long id, AdminDeviceStatusRequest request) {
        IoTDevice device = deviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Device not found with id: " + id));

        IoTDeviceStatus oldStatus = device.getStatus();
        device.setStatus(request.getStatus());
        IoTDevice saved = deviceRepository.save(device);
        log.info("Updated status for device id={} from {} to {}", id, oldStatus, request.getStatus());
        return AdminDeviceResponse.fromEntity(saved);
    }
}
