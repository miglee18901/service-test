package org.example.model;

import lombok.Value;

@Value
public class Action {
    long id;
    String name;
    long categoryId;
    String categoryName;
    long actionTypeId;
    boolean hasMultiValueCharspec;
}
