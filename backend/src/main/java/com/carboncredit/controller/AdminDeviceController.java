package com.carboncredit.controller;

import com.carboncredit.dto.AdminDeviceProvisionResponse;
import com.carboncredit.dto.AdminDeviceRequest;
import com.carboncredit.dto.AdminDeviceResponse;
import com.carboncredit.dto.AdminDeviceStatusRequest;
import com.carboncredit.entity.enums.IoTDeviceStatus;
import com.carboncredit.service.AdminDeviceService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/devices")
@PreAuthorize("hasRole('ADMIN')")
public class AdminDeviceController {

    private final AdminDeviceService adminDeviceService;

    public AdminDeviceController(AdminDeviceService adminDeviceService) {
        this.adminDeviceService = adminDeviceService;
    }

    @GetMapping
    public ResponseEntity<Page<AdminDeviceResponse>> listDevices(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) IoTDeviceStatus status,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<AdminDeviceResponse> devices = adminDeviceService.getDevices(companyId, status, pageable);
        return ResponseEntity.ok(devices);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminDeviceResponse> getDevice(@PathVariable Long id) {
        AdminDeviceResponse device = adminDeviceService.getDeviceById(id);
        return ResponseEntity.ok(device);
    }

    @PostMapping
    public ResponseEntity<AdminDeviceProvisionResponse> provisionDevice(@Valid @RequestBody AdminDeviceRequest request) {
        AdminDeviceProvisionResponse response = adminDeviceService.provisionDevice(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<AdminDeviceResponse> updateDeviceStatus(
            @PathVariable Long id,
            @Valid @RequestBody AdminDeviceStatusRequest request) {
        AdminDeviceResponse response = adminDeviceService.updateDeviceStatus(id, request);
        return ResponseEntity.ok(response);
    }
}
