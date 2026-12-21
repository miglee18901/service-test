package org.example.repository;

import org.example.model.ReferTable;

public interface ReferTableRepository {
    ReferTable findByReferTypeAndValue(String referType, Integer value);
}
