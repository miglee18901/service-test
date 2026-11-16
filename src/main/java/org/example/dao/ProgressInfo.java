package org.example.dao;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ProgressInfo {
    public int executedRecords;
    public int totalRecords;
    public boolean active;
    public CellSessionInfoActionType processType;
    public boolean aliveStatus;
    public String message;

    public enum CellSessionInfoActionType { LOAD, ROLLBACK }
}
