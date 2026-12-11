package com.carboncredit.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.assertj.core.api.Assertions.assertThat;

class EmissionCalculationServiceTest {

    private EmissionCalculationService calculationService;

    @BeforeEach
    void setUp() {
        calculationService = new EmissionCalculationService();
    }

    @Test
    @DisplayName("14. Emission calculation uses exactly the locked formula: FlowRate * Duration * (CO2_ppm / 1,000,000) * 1.96")
    void calculateEmission_usesLockedFormula() {
        // Example:
        // flowRate = 0.500000 m³/s
        // duration = 30 seconds
        // co2Ppm = 500.0000 ppm
        // CO2_kg = 0.5 * 30 * (500 / 1,000,000) * 1.96
        // = 15 * 0.0005 * 1.96 = 0.0075 * 1.96 = 0.014700 kg
        BigDecimal flowRate = new BigDecimal("0.500000");
        long duration = 30L;
        BigDecimal co2Ppm = new BigDecimal("500.0000");

        BigDecimal result = calculationService.calculateEmission(flowRate, duration, co2Ppm);

        assertThat(result).isEqualByComparingTo(new BigDecimal("0.014700"));
        assertThat(result.scale()).isEqualTo(6);
    }

    @Test
    @DisplayName("15. BigDecimal arithmetic is used without float/double inaccuracies")
    void calculateEmission_usesBigDecimalArithmeticAccurately() {
        BigDecimal flowRate = new BigDecimal("0.123456");
        long duration = 30L;
        BigDecimal co2Ppm = new BigDecimal("450.2500");

        // 0.123456 * 30 * 450.2500 * 1.96 / 1,000,000
        // = 3.70368 * 450.25 * 1.96 / 1,000,000
        // = 1667.58192 * 1.96 / 1,000,000
        // = 3268.4605632 / 1,000,000 = 0.0032684605632...
        // scale 6 HALF_UP -> 0.003268
        BigDecimal result = calculationService.calculateEmission(flowRate, duration, co2Ppm);

        assertThat(result).isNotNull();
        assertThat(result.scale()).isEqualTo(6);
        assertThat(result).isEqualByComparingTo(new BigDecimal("0.003268"));
    }

    @Test
    @DisplayName("16. First reading is handled without inventing historical duration (duration = 0 -> 0 kg)")
    void calculateEmission_firstReadingHasZeroEmission() {
        BigDecimal flowRate = new BigDecimal("0.500000");
        long duration = 0L;
        BigDecimal co2Ppm = new BigDecimal("500.0000");

        BigDecimal result = calculationService.calculateEmission(flowRate, duration, co2Ppm);

        assertThat(result).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.scale()).isEqualTo(6);
    }

    @Test
    @DisplayName("17. Subsequent reading duration is calculated correctly")
    void calculateEmission_subsequentReadingCalculatedCorrectly() {
        BigDecimal flowRate = new BigDecimal("1.000000");
        long duration = 60L; // 60-second gap
        BigDecimal co2Ppm = new BigDecimal("1000.0000");

        // 1.0 * 60 * (1000 / 1,000,000) * 1.96 = 60 * 0.001 * 1.96 = 0.06 * 1.96 = 0.117600
        BigDecimal result = calculationService.calculateEmission(flowRate, duration, co2Ppm);

        assertThat(result).isEqualByComparingTo(new BigDecimal("0.117600"));
    }

    @Test
    @DisplayName("18. Missing readings do not become zero emissions (calculates actual duration interval)")
    void calculateEmission_missingReadingsPreserveIntervalCalculation() {
        BigDecimal flowRate = new BigDecimal("0.500000");
        long intervalWithMissedReading = 90L; // Represents 3 intervals of 30s
        BigDecimal co2Ppm = new BigDecimal("400.0000");

        BigDecimal result = calculationService.calculateEmission(flowRate, intervalWithMissedReading, co2Ppm);

        // 0.5 * 90 * (400 / 1,000,000) * 1.96 = 45 * 0.0004 * 1.96 = 0.018 * 1.96 = 0.035280
        assertThat(result).isGreaterThan(BigDecimal.ZERO);
        assertThat(result).isEqualByComparingTo(new BigDecimal("0.035280"));
    }

    @Test
    @DisplayName("toTonnes converts kg to tonnes correctly")
    void toTonnes_convertsCorrectly() {
        BigDecimal kg = new BigDecimal("1000.000000");
        BigDecimal tonnes = calculationService.toTonnes(kg);
        assertThat(tonnes).isEqualByComparingTo(new BigDecimal("1.000000"));
    }
}
