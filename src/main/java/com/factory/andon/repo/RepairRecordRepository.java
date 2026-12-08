package com.factory.andon.repo;

import com.factory.andon.model.RepairRecord;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RepairRecordRepository extends JpaRepository<RepairRecord, Long> {

    @EntityGraph(attributePaths = {"device", "cause", "asset"})
    @Query("""
        select r from RepairRecord r left join r.asset a
        where (:dateFrom is null or r.startTime >= :dateFrom)
          and (:dateTo is null or r.startTime < :dateTo)
          and (:qr is null or lower(r.device.qrName) like lower(concat('%', :qr, '%')))
          and (:asset is null or lower(a.assetCode) like lower(concat('%', :asset, '%')))
          and (:causeId is null or r.cause.causeId = :causeId)
          and (:worker is null or lower(r.workerName) like lower(concat('%', :worker, '%')))
          and (:emp is null or lower(r.empCode) like lower(concat('%', :emp, '%')))
        order by r.startTime desc
        """)
    Page<RepairRecord> search(@Param("dateFrom") LocalDateTime dateFrom,
                              @Param("dateTo") LocalDateTime dateTo,
                              @Param("qr") String qr,
                              @Param("asset") String asset,
                              @Param("causeId") Integer causeId,
                              @Param("worker") String worker,
                              @Param("emp") String emp,
                              Pageable pageable);
}
