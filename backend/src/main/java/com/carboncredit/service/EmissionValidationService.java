package com.carboncredit.service;

import com.carboncredit.config.IoTValidationProperties;
import com.carboncredit.dto.IoTReadingRequest;
import com.carboncredit.entity.EmissionReading;
import com.carboncredit.entity.enums.ValidationStatus;
import com.carboncredit.exception.InvalidReadingException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Validates incoming IoT sensor readings.
 *
 * Checks:
 * 1. Timestamp validation (non-null, not in future beyond skew, not excessively
 * old, chronological order).
 * 2. CO2 range validation against configurable prototype bounds.
 * 3. Deterministic suspicious anomaly detection (sudden jumps, severe abnormal
 * interval).
 */
@Service
public class EmissionValidationService {

    private final IoTValidationProperties properties;

    public record ValidationResult(ValidationStatus status, String reason) {
        public boolean isValid() {
            return status == ValidationStatus.VALID;
        }
    }

    public EmissionValidationService(IoTValidationProperties properties) {
        this.properties = properties;
    }

    /*
     * Validates the reading request against timestamp rules, CO2 ranges, and
     * previous reading history.
     *
     * @param request the incoming reading request
     * 
     * @param lastValidReading the previous accepted valid reading for this device
     * (if any)
     * 
     * @return ValidationResult containing status (VALID, INVALID, SUSPICIOUS) and
     * optional reason
     * 
     * @throws InvalidReadingException if request is structurally malformed
     * (null/future timestamp beyond skew)
     */
    public ValidationResult validate(IoTReadingRequest request, Optional<EmissionReading> lastValidReading) {
        Instant timestamp = request.getTimestamp();
        if (timestamp == null) {
            throw new InvalidReadingException("Timestamp is required");
        }

        Instant now = Instant.now();
        Instant maxFutureAllowed = now.plusSeconds(properties.getClockSkewToleranceSeconds());
        if (timestamp.isAfter(maxFutureAllowed)) {
            throw new InvalidReadingException("Timestamp is in the future beyond acceptable clock-skew tolerance ("
                    + properties.getClockSkewToleranceSeconds() + "s): " + timestamp);
        }

        Instant minPastAllowed = now.minusSeconds(properties.getMaxAgeSeconds());
        if (timestamp.isBefore(minPastAllowed)) {
            throw new InvalidReadingException("Timestamp is excessively old beyond maximum age ("
                    + properties.getMaxAgeSeconds() + "s): " + timestamp);
        }

        BigDecimal co2Ppm = request.getCo2Ppm();
        if (co2Ppm == null) {
            // co2Ppm is mandatory. Raw ADC and voltage are stored as audit telemetry only.
            // The firmware must compute and transmit an explicit co2Ppm value.
            // Deriving CO2 from raw hardware telemetry on the backend is intentionally
            // prohibited: an uncalibrated derivation must NEVER enter authoritative
            // emission mass calculations or monthly carbon-credit settlements.
            throw new InvalidReadingException("co2Ppm is required");
        }

        // Hardware sensor value validation (if raw ADC or voltage provided)
        if (request.getRawAdc() != null && (request.getRawAdc() < 0 || request.getRawAdc() > 4095)) {
            return new ValidationResult(
                    ValidationStatus.INVALID,
                    "Raw ADC count [" + request.getRawAdc() + "] is outside valid 12-bit ADC range [0, 4095]"
            );
        }
        if (request.getVoltageMv() != null && (request.getVoltageMv() < 0 || request.getVoltageMv() > 5500)) {
            return new ValidationResult(
                    ValidationStatus.INVALID,
                    "Measured voltage [" + request.getVoltageMv() + " mV] is outside physical range [0, 5500 mV]"
            );
        }

        // Chronological check against last accepted reading
        if (lastValidReading.isPresent()) {
            Instant prevTimestamp = lastValidReading.get().getTimestamp();
            if (timestamp.isBefore(prevTimestamp)) {
                return new ValidationResult(
                        ValidationStatus.INVALID,
                        "Timestamp violates chronological expectations: " + timestamp + " is before last valid reading at " + prevTimestamp
                );
            }
        }

        // CO2 bounds check
        if (co2Ppm.compareTo(properties.getCo2MinPpm()) < 0 || co2Ppm.compareTo(properties.getCo2MaxPpm()) > 0) {
            return new ValidationResult(
                    ValidationStatus.INVALID,
                    "CO2 ppm [" + co2Ppm + "] is outside acceptable range ["
                            + properties.getCo2MinPpm() + ", " + properties.getCo2MaxPpm() + "]"
            );
        }

        // Suspicious anomaly checks (deterministic only, no AI/ML)
        if (lastValidReading.isPresent()) {
            EmissionReading prev = lastValidReading.get();

            // Check sudden unrealistic jump in CO2 ppm
            BigDecimal deltaPpm = co2Ppm.subtract(prev.getCo2Ppm()).abs();
            if (deltaPpm.compareTo(properties.getMaxCo2JumpPpm()) > 0) {
                return new ValidationResult(
                        ValidationStatus.SUSPICIOUS,
                        "Sudden unrealistic jump in CO2 ppm: delta=" + deltaPpm
                                + " exceeds max jump threshold=" + properties.getMaxCo2JumpPpm()
                );
            }

            // Check abnormal interval
            long intervalSeconds = Duration.between(prev.getTimestamp(), timestamp).getSeconds();
            if (intervalSeconds < properties.getMinIntervalSeconds()) {
                return new ValidationResult(
                        ValidationStatus.SUSPICIOUS,
                        "Clearly abnormal interval (burst/flood): " + intervalSeconds
                                + "s < min=" + properties.getMinIntervalSeconds() + "s"
                );
            }
            if (intervalSeconds > properties.getMaxIntervalSeconds()) {
                return new ValidationResult(
                        ValidationStatus.SUSPICIOUS,
                        "Clearly abnormal interval (excessive gap): " + intervalSeconds
                                + "s > max=" + properties.getMaxIntervalSeconds() + "s"
                );
            }
        }

        return new ValidationResult(ValidationStatus.VALID, null);
    }
}
