package org.example.dao;

import lombok.Value;

/** Import progress is completed files / total files as an integer percentage from 0 to 100. */
@Value
public class PercentStatusDto {
    boolean aliveStatus;
    int percent;
    String message;
}
