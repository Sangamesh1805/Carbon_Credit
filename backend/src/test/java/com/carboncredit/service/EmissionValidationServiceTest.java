package com.carboncredit.service;

import com.carboncredit.config.IoTValidationProperties;
import com.carboncredit.dto.IoTReadingRequest;
import com.carboncredit.entity.EmissionReading;
import com.carboncredit.entity.enums.ValidationStatus;
import com.carboncredit.exception.InvalidReadingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmissionValidationServiceTest {

    private EmissionValidationService validationService;
    private IoTValidationProperties properties;

    @BeforeEach
    void setUp() {
        properties = new IoTValidationProperties();
        properties.setCo2MinPpm(new BigDecimal("300.0"));
        properties.setCo2MaxPpm(new BigDecimal("10000.0"));
        properties.setMaxCo2JumpPpm(new BigDecimal("1000.0"));
        properties.setClockSkewToleranceSeconds(60L);
        properties.setMaxAgeSeconds(86400L);
        properties.setMinIntervalSeconds(5L);
        properties.setMaxIntervalSeconds(300L);

        validationService = new EmissionValidationService(properties);
    }

    @Test
    @DisplayName("19. Valid CO2 value within range returns VALID")
    void validate_validReading_returnsValid() {
        IoTReadingRequest request = new IoTReadingRequest(
                "ESP32-001", "secret", new BigDecimal("450.25"), Instant.now().minusSeconds(10)
        );

        EmissionValidationService.ValidationResult result = validationService.validate(request, Optional.empty());

        assertThat(result.status()).isEqualTo(ValidationStatus.VALID);
        assertThat(result.reason()).isNull();
        assertThat(result.isValid()).isTrue();
    }

    @Test
    @DisplayName("20. Out-of-range CO2 returns INVALID (low and high)")
    void validate_outOfRangeCo2_returnsInvalid() {
        // Below minimum (300.0)
        IoTReadingRequest tooLow = new IoTReadingRequest(
                "ESP32-001", "secret", new BigDecimal("150.00"), Instant.now().minusSeconds(10)
        );
        EmissionValidationService.ValidationResult lowResult = validationService.validate(tooLow, Optional.empty());
        assertThat(lowResult.status()).isEqualTo(ValidationStatus.INVALID);
        assertThat(lowResult.reason()).contains("outside acceptable range");

        // Above maximum (10000.0)
        IoTReadingRequest tooHigh = new IoTReadingRequest(
                "ESP32-001", "secret", new BigDecimal("15000.00"), Instant.now().minusSeconds(10)
        );
        EmissionValidationService.ValidationResult highResult = validationService.validate(tooHigh, Optional.empty());
        assertThat(highResult.status()).isEqualTo(ValidationStatus.INVALID);
        assertThat(highResult.reason()).contains("outside acceptable range");
    }

    @Test
    @DisplayName("21. Malformed timestamp (null) throws InvalidReadingException (400)")
    void validate_nullTimestamp_throwsInvalidReadingException() {
        IoTReadingRequest request = new IoTReadingRequest(
                "ESP32-001", "secret", new BigDecimal("450.00"), null
        );

        assertThatThrownBy(() -> validationService.validate(request, Optional.empty()))
                .isInstanceOf(InvalidReadingException.class)
                .hasMessageContaining("Timestamp is required");
    }

    @Test
    @DisplayName("22. Future timestamp beyond clock-skew tolerance throws InvalidReadingException (400)")
    void validate_futureTimestampBeyondSkew_throwsInvalidReadingException() {
        // Skew tolerance is 60s, pass 120s in future
        Instant farFuture = Instant.now().plusSeconds(120);
        IoTReadingRequest request = new IoTReadingRequest(
                "ESP32-001", "secret", new BigDecimal("450.00"), farFuture
        );

        assertThatThrownBy(() -> validationService.validate(request, Optional.empty()))
                .isInstanceOf(InvalidReadingException.class)
                .hasMessageContaining("in the future beyond acceptable clock-skew tolerance");
    }

    @Test
    @DisplayName("22b. Excessively old timestamp throws InvalidReadingException (400)")
    void validate_excessivelyOldTimestamp_throwsInvalidReadingException() {
        // Max age is 86400s (24h), pass 48h in past
        Instant veryOld = Instant.now().minusSeconds(172800);
        IoTReadingRequest request = new IoTReadingRequest(
                "ESP32-001", "secret", new BigDecimal("450.00"), veryOld
        );

        assertThatThrownBy(() -> validationService.validate(request, Optional.empty()))
                .isInstanceOf(InvalidReadingException.class)
                .hasMessageContaining("excessively old");
    }

    @Test
    @DisplayName("23. Severe timestamp anomaly (earlier than last valid reading) returns INVALID")
    void validate_earlierThanPreviousReading_returnsInvalid() {
        Instant t1 = Instant.now().minusSeconds(60);
        Instant tEarlier = Instant.now().minusSeconds(120);

        EmissionReading prev = new EmissionReading();
        prev.setTimestamp(t1);
        prev.setCo2Ppm(new BigDecimal("450.00"));

        IoTReadingRequest request = new IoTReadingRequest(
                "ESP32-001", "secret", new BigDecimal("450.00"), tEarlier
        );

        EmissionValidationService.ValidationResult result = validationService.validate(request, Optional.of(prev));

        assertThat(result.status()).isEqualTo(ValidationStatus.INVALID);
        assertThat(result.reason()).contains("chronological expectations");
    }

    @Test
    @DisplayName("24. Suspicious deterministic anomaly: sudden unrealistic jump returns SUSPICIOUS")
    void validate_suddenJump_returnsSuspicious() {
        Instant t1 = Instant.now().minusSeconds(30);
        Instant t2 = Instant.now();

        EmissionReading prev = new EmissionReading();
        prev.setTimestamp(t1);
        prev.setCo2Ppm(new BigDecimal("400.00"));

        // Jump from 400 to 2500 ppm (delta = 2100 > maxCo2JumpPpm 1000)
        IoTReadingRequest request = new IoTReadingRequest(
                "ESP32-001", "secret", new BigDecimal("2500.00"), t2
        );

        EmissionValidationService.ValidationResult result = validationService.validate(request, Optional.of(prev));

        assertThat(result.status()).isEqualTo(ValidationStatus.SUSPICIOUS);
        assertThat(result.reason()).contains("Sudden unrealistic jump");
    }

    @Test
    @DisplayName("24b. Suspicious deterministic anomaly: abnormal interval (<5s or >300s) returns SUSPICIOUS")
    void validate_abnormalInterval_returnsSuspicious() {
        Instant t1 = Instant.now().minusSeconds(2); // 2s interval (< min 5s)
        Instant t2 = Instant.now();

        EmissionReading prev = new EmissionReading();
        prev.setTimestamp(t1);
        prev.setCo2Ppm(new BigDecimal("400.00"));

        IoTReadingRequest request = new IoTReadingRequest(
                "ESP32-001", "secret", new BigDecimal("420.00"), t2
        );

        EmissionValidationService.ValidationResult result = validationService.validate(request, Optional.of(prev));

        assertThat(result.status()).isEqualTo(ValidationStatus.SUSPICIOUS);
        assertThat(result.reason()).contains("Clearly abnormal interval");
    }
}
