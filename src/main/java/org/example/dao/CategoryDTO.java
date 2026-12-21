package org.example.dao;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.util.Collection;

@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
public class CategoryDTO extends Tree {
    private static final long serialVersionUID = 1L;

    private Integer posIndex = 0;
    private String treeType;
    private Collection<Tree> templates;
    private Long parentId;
    private Integer categoryLevel;
    private String type;
}
