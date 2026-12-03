package com.trustgraph.repository;

import com.trustgraph.entity.Device;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface DeviceRepository extends JpaRepository<Device, Long> {
    Optional<Device> findByUserIdAndFingerprintHash(Long userId, String hash);
    List<Device> findByUserIdOrderByLastSeenDesc(Long userId);
}
