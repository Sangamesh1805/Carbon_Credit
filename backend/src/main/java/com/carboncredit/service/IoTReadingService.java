package com.carboncredit.service;

import com.carboncredit.dto.IoTReadingRequest;
import com.carboncredit.dto.IoTReadingResponse;
import com.carboncredit.entity.EmissionReading;
import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.enums.ValidationStatus;
import com.carboncredit.repository.EmissionReadingRepository;
import com.carboncredit.repository.IoTDeviceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Optional;

/**
 * Transactional orchestrator for IoT sensor reading ingestion.
 *
 * Execution order:
 * 1. Authenticate device (deviceId + deviceSecret against BCrypt hash).
 * 2. Duplicate / replay check (deviceId + timestamp).
 * 3. Fetch previous accepted valid reading.
 * 4. Validate reading (timestamp rules, CO2 range, suspicious deterministic checks).
 * 5. Calculate emissions using authoritative backend flowRate and locked formula.
 * 6. Persist EmissionReading.
 * 7. Update IoTDevice.lastSeenAt only for accepted VALID readings.
 */
@Service
public class IoTReadingService {

    private static final Logger logger = LoggerFactory.getLogger(IoTReadingService.class);

    private final IoTDeviceAuthenticationService authenticationService;
    private final EmissionValidationService validationService;
    private final EmissionCalculationService calculationService;
    private final EmissionReadingRepository emissionReadingRepository;
    private final IoTDeviceRepository ioTDeviceRepository;

    public IoTReadingService(IoTDeviceAuthenticationService authenticationService,
                             EmissionValidationService validationService,
                             EmissionCalculationService calculationService,
                             EmissionReadingRepository emissionReadingRepository,
                             IoTDeviceRepository ioTDeviceRepository) {
        this.authenticationService = authenticationService;
        this.validationService = validationService;
        this.calculationService = calculationService;
        this.emissionReadingRepository = emissionReadingRepository;
        this.ioTDeviceRepository = ioTDeviceRepository;
    }

    /**
     * Ingests and processes a sensor reading from an IoT device.
     *
     * @param request the reading request payload
     * @return safe response with processing outcome
     */
    @Transactional
    public IoTReadingResponse processReading(IoTReadingRequest request) {
        // 1. Authenticate device (never trusts client companyId or flowRate)
        IoTDevice device = authenticationService.authenticate(request.getDeviceId(), request.getDeviceSecret());

        // Normalize timestamp to microseconds to match database column precision (MySQL/H2)
        if (request.getTimestamp() != null) {
            request.setTimestamp(request.getTimestamp().truncatedTo(java.time.temporal.ChronoUnit.MICROS));
        }

        // 2. Duplicate / replay check
        Optional<EmissionReading> duplicateOpt = emissionReadingRepository
                .findByDevice_IdAndTimestamp(device.getId(), request.getTimestamp());
        if (duplicateOpt.isPresent()) {
            logger.info("Duplicate reading detected for device [{}] at [{}] — skipping re-persistence",
                    device.getDeviceId(), request.getTimestamp());
            return new IoTReadingResponse(
                    duplicateOpt.get().getId(),
                    device.getDeviceId(),
                    request.getTimestamp(),
                    ValidationStatus.DUPLICATE,
                    BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP),
                    "Duplicate reading detected for device and timestamp",
                    request.getRawAdc(),
                    request.getVoltageMv()
            );
        }

        // 3. Fetch previous reading for interval and chronological validation
        Optional<EmissionReading> lastReading = emissionReadingRepository
                .findTopByDevice_IdOrderByTimestampDesc(device.getId());

        // 4. Validate reading against previous reading
        EmissionValidationService.ValidationResult validationResult =
                validationService.validate(request, lastReading);

        // 5. Calculate emissions
        BigDecimal estimatedKgCo2;
        if (validationResult.isValid()) {
            if (lastReading.isEmpty() || Duration.between(lastReading.get().getTimestamp(), request.getTimestamp()).getSeconds() > 300) {
                // First reading for this device or restart baseline — no historical duration invented
                estimatedKgCo2 = BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
            } else {
                long durationSeconds = Duration.between(
                        lastReading.get().getTimestamp(),
                        request.getTimestamp()
                ).getSeconds();
                // Flow rate is obtained authoritatively from the backend entity
                estimatedKgCo2 = calculationService.calculateEmission(
                        device.getFlowRate(),
                        durationSeconds,
                        request.getCo2Ppm()
                );
            }
        } else {
            // INVALID or SUSPICIOUS readings do not contribute to emissions
            estimatedKgCo2 = BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP);
        }

        // 6. Persist EmissionReading
        EmissionReading reading = new EmissionReading();
        reading.setDevice(device);
        reading.setCo2Ppm(request.getCo2Ppm().setScale(4, RoundingMode.HALF_UP));
        reading.setRawAdc(request.getRawAdc());
        reading.setVoltageMv(request.getVoltageMv());
        reading.setFlowRate(device.getFlowRate()); // Authoritative flow rate
        reading.setEstimatedKgCo2(estimatedKgCo2);
        reading.setTimestamp(request.getTimestamp());
        reading.setValidationStatus(validationResult.status());
        reading.setValidationReason(validationResult.reason());

        try {
            reading = emissionReadingRepository.save(reading);
        } catch (DataIntegrityViolationException ex) {
            // Concurrency catch for duplicate deviceId + timestamp
            logger.warn("Database unique constraint caught duplicate reading for device [{}] at [{}]",
                    device.getDeviceId(), request.getTimestamp());
            return new IoTReadingResponse(
                    null,
                    device.getDeviceId(),
                    request.getTimestamp(),
                    ValidationStatus.DUPLICATE,
                    BigDecimal.ZERO.setScale(6, RoundingMode.HALF_UP),
                    "Duplicate reading detected by constraint",
                    request.getRawAdc(),
                    request.getVoltageMv()
            );
        }

        // 7. Update IoTDevice.lastSeenAt only for accepted VALID readings
        if (validationResult.isValid()) {
            device.setLastSeenAt(request.getTimestamp());
            ioTDeviceRepository.save(device);
        }

        return new IoTReadingResponse(
                reading.getId(),
                device.getDeviceId(),
                reading.getTimestamp(),
                reading.getValidationStatus(),
                reading.getEstimatedKgCo2(),
                reading.getValidationReason(),
                reading.getRawAdc(),
                reading.getVoltageMv()
        );
    }
}
