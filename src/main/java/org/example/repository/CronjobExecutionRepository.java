package org.example.repository;

import org.example.model.CronjobExecution;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.transaction.annotation.Transactional;

import javax.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface CronjobExecutionRepository extends JpaRepository<CronjobExecution, Long> {
    boolean existsByExecutionInfoId(Long executionInfoId);

    boolean existsByExecutionInfoIdAndIdNot(Long executionInfoId, Long id);

    boolean existsByCronjobId(Long cronjobId);

    boolean existsByCronjobIdAndStatusTrue(Long cronjobId);

    List<CronjobExecution> findByCronjobId(Long cronjobId);

    List<CronjobExecution> findByCronjobIdAndStatusTrue(Long cronjobId);

    @Query("select ce from CronjobExecution ce " +
            "join ce.cronjob c join ce.executionInfo e " +
            "where (:cronjobId is null or c.id = :cronjobId) " +
            "and (:executionInfoId is null or e.id = :executionInfoId) " +
            "and (:executionName = '' or lower(e.name) like lower(concat('%', :executionName, '%'))) " +
            "and (:status is null or ce.status = :status)")
    Page<CronjobExecution> search(
            @Param("cronjobId") Long cronjobId,
            @Param("executionInfoId") Long executionInfoId,
            @Param("executionName") String executionName,
            @Param("status") Boolean status,
            Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ce from CronjobExecution ce where ce.cronjob.id = :cronjobId order by ce.id")
    List<CronjobExecution> lockByCronjobId(@Param("cronjobId") Long cronjobId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ce from CronjobExecution ce where ce.id = :id and ce.status = :currentStatus")
    Optional<CronjobExecution> lockByIdAndStatus(@Param("id") Long id, @Param("currentStatus") Boolean currentStatus);

    @Transactional
    default void updateStatusByCronjobId(Long cronjobId, Boolean newStatus) {
        for (CronjobExecution mapping : lockByCronjobId(cronjobId)) {
            mapping.setStatus(newStatus);
        }
        flush();
    }

    @Transactional
    default int updateStatusIfMatches(Long id, Boolean currentStatus, Boolean newStatus) {
        Optional<CronjobExecution> matching = lockByIdAndStatus(id, currentStatus);
        if (!matching.isPresent()) {
            return 0;
        }
        matching.get().setStatus(newStatus);
        flush();
        return 1;
    }
}
