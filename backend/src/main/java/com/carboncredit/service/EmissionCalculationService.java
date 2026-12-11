package com.carboncredit.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Authoritative emission calculation service implementing the LOCKED formula:
 *
 * CO2_kg = FlowRate(m³/s) × Duration(seconds) × (CO2_ppm / 1,000,000) × 1.96
 *
 * Requirements:
 * - BigDecimal arithmetic exclusively (no float/double).
 * - Fixed density factor: 1.96 kg/m³.
 * - Fixed divisor: 1,000,000.
 * - Output scale: 6 decimal places, RoundingMode.HALF_UP.
 * - For first reading (duration = 0), returns 0.000000 kg.
 */
@Service
public class EmissionCalculationService {

    public static final BigDecimal DENSITY_FACTOR = new BigDecimal("1.96");
    public static final BigDecimal PPM_DIVISOR = new BigDecimal("1000000");
    public static final int EMISSION_SCALE = 6;

    /**
     * Calculates estimated CO2 emissions in kilograms according to the locked formula.
     *
     * @param flowRate        authoritative backend flow rate in m³/s
     * @param durationSeconds duration of interval in seconds
     * @param co2Ppm          calibrated CO2 concentration in parts per million
     * @return estimated CO2 in kilograms (scale = 6, HALF_UP)
     */
    public BigDecimal calculateEmission(BigDecimal flowRate, long durationSeconds, BigDecimal co2Ppm) {
        if (flowRate == null || co2Ppm == null || durationSeconds <= 0) {
            return BigDecimal.ZERO.setScale(EMISSION_SCALE, RoundingMode.HALF_UP);
        }

        // CO2_kg = FlowRate × Duration × (CO2_ppm / 1,000,000) × 1.96
        // Multiplication performed before division preserves maximum numeric precision.
        BigDecimal durationBd = BigDecimal.valueOf(durationSeconds);
        return flowRate
                .multiply(durationBd)
                .multiply(co2Ppm)
                .multiply(DENSITY_FACTOR)
                .divide(PPM_DIVISOR, EMISSION_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Calculates CO2 in tonnes from kilograms (CO2_tonnes = CO2_kg / 1000).
     */
    public BigDecimal toTonnes(BigDecimal kgCo2) {
        if (kgCo2 == null) {
            return BigDecimal.ZERO.setScale(EMISSION_SCALE, RoundingMode.HALF_UP);
        }
        return kgCo2.divide(new BigDecimal("1000"), EMISSION_SCALE, RoundingMode.HALF_UP);
    }
}
