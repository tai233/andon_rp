package com.factory.andon.repo;

import com.factory.andon.model.Technician;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianRepository extends JpaRepository<Technician, Long> {
    Optional<Technician> findByEmpCodeIgnoreCase(String empCode);

    List<Technician> findAllByOrderByFullNameAsc();

    
    List<Technician> findByEmpCodeContainingIgnoreCaseOrFullNameContainingIgnoreCaseOrderByFullNameAsc(
        String code, String name, Pageable page);
}
