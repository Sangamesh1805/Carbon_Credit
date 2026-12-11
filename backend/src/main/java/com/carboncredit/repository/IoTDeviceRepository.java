package com.carboncredit.repository;

import com.carboncredit.entity.IoTDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IoTDeviceRepository extends JpaRepository<IoTDevice, Long> {

    Optional<IoTDevice> findByDeviceId(String deviceId);

    List<IoTDevice> findByCompanyId(Long companyId);

    org.springframework.data.domain.Page<IoTDevice> findByCompanyId(Long companyId, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<IoTDevice> findByStatus(com.carboncredit.entity.enums.IoTDeviceStatus status, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<IoTDevice> findByCompanyIdAndStatus(Long companyId, com.carboncredit.entity.enums.IoTDeviceStatus status, org.springframework.data.domain.Pageable pageable);

    long countByStatus(com.carboncredit.entity.enums.IoTDeviceStatus status);

    boolean existsByDeviceId(String deviceId);
}
