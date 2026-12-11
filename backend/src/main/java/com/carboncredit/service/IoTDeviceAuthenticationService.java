package com.carboncredit.service;

import com.carboncredit.entity.Company;
import com.carboncredit.entity.IoTDevice;
import com.carboncredit.entity.enums.IoTDeviceStatus;
import com.carboncredit.exception.IoTAuthenticationException;
import com.carboncredit.repository.IoTDeviceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Handles IoT device credential verification.
 *
 * Devices authenticate via deviceId + deviceSecret.
 * Device secrets are stored ONLY as BCrypt hashes (deviceSecretHash).
 * Plaintext secrets are NEVER logged, stored, or returned through APIs.
 *
 * All authentication failures return a generic IoTAuthenticationException
 * to avoid leaking device existence or specific failure reasons.
 */
@Service
public class IoTDeviceAuthenticationService {

    private static final Logger logger = LoggerFactory.getLogger(IoTDeviceAuthenticationService.class);

    private final IoTDeviceRepository ioTDeviceRepository;
    private final PasswordEncoder passwordEncoder;

    public IoTDeviceAuthenticationService(IoTDeviceRepository ioTDeviceRepository,
                                          PasswordEncoder passwordEncoder) {
        this.ioTDeviceRepository = ioTDeviceRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Authenticates an IoT device using its deviceId and deviceSecret.
     *
     * @param deviceId     the unique device identifier
     * @param deviceSecret the plaintext device secret
     * @return the authenticated active IoTDevice entity
     * @throws IoTAuthenticationException if credentials are missing, device not found,
     *                                    device not active, or secret does not match
     */
    public IoTDevice authenticate(String deviceId, String deviceSecret) {
        if (!StringUtils.hasText(deviceId) || !StringUtils.hasText(deviceSecret)) {
            logger.warn("IoT authentication rejected: missing deviceId or deviceSecret");
            throw new IoTAuthenticationException("Invalid device credentials");
        }

        Optional<IoTDevice> deviceOpt = ioTDeviceRepository.findByDeviceId(deviceId);
        if (deviceOpt.isEmpty()) {
            logger.warn("IoT authentication failed: unknown deviceId [{}]", sanitizeForLog(deviceId));
            throw new IoTAuthenticationException("Invalid device credentials");
        }

        IoTDevice device = deviceOpt.get();

        if (device.getStatus() != IoTDeviceStatus.ACTIVE) {
            logger.warn("IoT authentication failed: device [{}] is not ACTIVE (status: {})",
                    sanitizeForLog(deviceId), device.getStatus());
            throw new IoTAuthenticationException("Invalid device credentials");
        }

        if (device.getDeviceSecretHash() == null ||
                !passwordEncoder.matches(deviceSecret, device.getDeviceSecretHash())) {
            logger.warn("IoT authentication failed: secret mismatch for device [{}]",
                    sanitizeForLog(deviceId));
            throw new IoTAuthenticationException("Invalid device credentials");
        }

        return device;
    }

    /**
     * Helper for tests to provision a device with a BCrypt-hashed secret.
     * Does NOT store or expose plaintext secrets.
     */
    public IoTDevice createTestDevice(String deviceId, String rawSecret, Company company,
                                      BigDecimal flowRate, IoTDeviceStatus status) {
        IoTDevice device = new IoTDevice();
        device.setDeviceId(deviceId);
        device.setDeviceSecretHash(passwordEncoder.encode(rawSecret));
        device.setCompany(company);
        device.setFlowRate(flowRate);
        device.setStatus(status);
        return ioTDeviceRepository.save(device);
    }

    private String sanitizeForLog(String input) {
        if (input == null) return "null";
        return input.replaceAll("[\r\n]", "_");
    }
}
