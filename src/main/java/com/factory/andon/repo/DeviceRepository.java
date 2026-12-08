package com.factory.andon.repo;

import com.factory.andon.model.AndonDevice;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceRepository extends JpaRepository<AndonDevice, String> {
    Optional<AndonDevice> findByQrNameAndActiveTrue(String qrName);
    List<AndonDevice> findAllByOrderByQrNameAsc();
}
