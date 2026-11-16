package org.example.dao;

import lombok.Value;

/** Legacy LOAD contract: percent is a stage count from 0 to 4, not a percentage from 0 to 100. */
@Value
public class PercentStatusDto {
    boolean aliveStatus;
    int percent;
    String message;
}
