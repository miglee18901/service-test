package org.example.repository;

import org.example.model.ExecutionInfoHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ExecutionInfoHistoryRepository extends JpaRepository<ExecutionInfoHistory, Long> {
    @Query("select coalesce(max(history.id), 0) from ExecutionInfoHistory history")
    Long findMaxHistoryId();
}
