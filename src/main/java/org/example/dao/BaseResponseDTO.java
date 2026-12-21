package org.example.dao;

import com.fasterxml.jackson.annotation.JsonView;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
public class BaseResponseDTO {
    @JsonView(Tree.class)
    private Long id;
    private String name;
    private Boolean hasWarningMessage = Boolean.FALSE;
    private Boolean hasAccessDenied = Boolean.FALSE;
    private Integer domainId;
    private boolean importNew;

    public BaseResponseDTO(Long id, String name) {
        this.id = id;
        this.name = name;
    }
}
