package org.example.repository;

import org.example.model.ExecutionInfo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

public interface ExecutionInfoRepository extends JpaRepository<ExecutionInfo, Long> {
    @Query("select CURRENT_TIMESTAMP from ExecutionInfo e where e.id = :id")
    Date databaseTime(@Param("id") Long id);

    @Transactional
    default void updateStartExecutionTime(Long id) {
        findById(id).ifPresent(execution -> {
            execution.setStartExecutionTime(databaseTime(id));
            flush();
        });
    }

    default ExecutionInfo findOne(Long id) {
        return findById(id).orElse(null);
    }
}
