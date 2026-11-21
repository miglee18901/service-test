package org.example.dao;

import lombok.Data;
import java.util.List;

/** Supporting DTO exposing the members used in the screenshots; full OCS type is unavailable. */
@Data
public class Tree {
    private Long id;
    private String name;
    private int posIndex;
    private String treeType;
    private List<Tree> templates;
}
