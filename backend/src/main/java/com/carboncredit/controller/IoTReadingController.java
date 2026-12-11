package com.carboncredit.controller;

import com.carboncredit.dto.IoTReadingRequest;
import com.carboncredit.dto.IoTReadingResponse;
import com.carboncredit.exception.IoTAuthenticationException;
import com.carboncredit.service.IoTReadingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller for IoT sensor reading ingestion.
 *
 * Endpoint: POST /api/iot/readings
 *
 * Authenticates using device credentials (deviceId + deviceSecret).
 * Does NOT use or trust human JWTs.
 * Does NOT allow client-supplied flowRate, companyId, or calculated emissions.
 */
@RestController
@RequestMapping("/api/iot")
public class IoTReadingController {

    private final IoTReadingService ioTReadingService;

    public IoTReadingController(IoTReadingService ioTReadingService) {
        this.ioTReadingService = ioTReadingService;
    }

    @PostMapping("/readings")
    public ResponseEntity<IoTReadingResponse> ingestReading(@RequestBody(required = false) IoTReadingRequest request) {
        if (request == null) {
            throw new IoTAuthenticationException("Invalid device credentials");
        }
        IoTReadingResponse response = ioTReadingService.processReading(request);
        return ResponseEntity.ok(response);
    }
}
