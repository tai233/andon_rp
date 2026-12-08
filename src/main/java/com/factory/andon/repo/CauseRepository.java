package com.factory.andon.repo;

import com.factory.andon.model.AndonCause;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CauseRepository extends JpaRepository<AndonCause, Integer> {
    List<AndonCause> findAllByOrderBySortOrderAsc();
}
