package org.example.repository;

import org.example.model.ExecutionInfo;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExecutionInfoRepository extends JpaRepository<ExecutionInfo, Long> {
    @Modifying
    @Query("update ExecutionInfo e set e.startExecutionTime = CURRENT_TIMESTAMP where e.id = :id")
    void updateStartExecutionTime(@Param("id") Long id);

    default ExecutionInfo findOne(Long id) {
        return findById(id).orElse(null);
    }
}
