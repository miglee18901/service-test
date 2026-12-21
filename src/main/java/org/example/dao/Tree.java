package org.example.dao;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonView;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.Collection;

@JsonInclude(JsonInclude.Include.NON_NULL)
@EqualsAndHashCode(callSuper = true)
@Getter
@Setter
public abstract class Tree extends BaseResponseDTO implements Moveable, Serializable {
    private static final long serialVersionUID = 1L;

    private boolean checkRemove;

    @JsonView(Tree.class)
    private boolean enable;

    private Boolean isNotManipulated;
    private String errorKey;

    public abstract Collection<Tree> getTemplates();

    public abstract void setTemplates(Collection<Tree> templates);

    @JsonIgnore
    public abstract Long getParentId();

    public abstract void setParentId(Long parentId);

    public abstract String getTreeType();

    public abstract void setTreeType(String treeType);

    public abstract Integer getCategoryLevel();

    public abstract void setCategoryLevel(Integer categoryLevel);

    public abstract String getType();

    public void setType(String type) {
    }
}
