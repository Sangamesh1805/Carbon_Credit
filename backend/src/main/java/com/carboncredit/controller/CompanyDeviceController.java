package com.carboncredit.controller;

import com.carboncredit.dto.CompanyDeviceResponse;
import com.carboncredit.dto.CompanyEmissionReadingResponse;
import com.carboncredit.entity.IoTDevice;
import com.carboncredit.repository.EmissionReadingRepository;
import com.carboncredit.repository.IoTDeviceRepository;
import com.carboncredit.service.CurrentUserService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Read-only controller for company users to inspect their registered IoT devices.
 * Strict company isolation: companyId is derived from the authenticated JWT.
 * Never exposes device authentication secrets or raw credentials.
 */
@RestController
@RequestMapping("/api/company/devices")
@PreAuthorize("hasRole('COMPANY')")
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class CompanyDeviceController {

    private final IoTDeviceRepository ioTDeviceRepository;
    private final EmissionReadingRepository emissionReadingRepository;
    private final CurrentUserService currentUserService;

    public CompanyDeviceController(IoTDeviceRepository ioTDeviceRepository,
                                   EmissionReadingRepository emissionReadingRepository,
                                   CurrentUserService currentUserService) {
        this.ioTDeviceRepository = ioTDeviceRepository;
        this.emissionReadingRepository = emissionReadingRepository;
        this.currentUserService = currentUserService;
    }

    /**
     * Lists all IoT devices registered to the authenticated company with their
     * calculated health status and latest reading.
     */
    @GetMapping
    public ResponseEntity<List<CompanyDeviceResponse>> getCompanyDevices() {
        Long companyId = currentUserService.getCurrentCompanyId();
        List<IoTDevice> devices = ioTDeviceRepository.findByCompanyId(companyId);

        List<CompanyDeviceResponse> responses = devices.stream().map(device -> {
            CompanyDeviceResponse resp = CompanyDeviceResponse.fromEntity(device);
            emissionReadingRepository.findTopByDevice_IdOrderByTimestampDesc(device.getId())
                    .ifPresent(latest -> resp.setLatestReading(CompanyEmissionReadingResponse.fromEntity(latest)));
            return resp;
        }).collect(Collectors.toList());

        return ResponseEntity.ok(responses);
    }
}
