package org.example.dao;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CharacteristicOfVersionDTO {
    private Long id;
    private Long charspecId;
    private String name;
    private String value;
    private String description;
    private String descriptionCharspec;
    private String apiParameterName;
    private Boolean extensible;
    private Long charspecValueUseId;
    private List<ValuesDTO> values;
    private String charspecValue;

    public CharacteristicOfVersionDTO(long id, long charspecId, String name,
                                      String descriptionCharspec, Boolean extensible, String apiParameterName,
                                      String description) {
        this(id, charspecId, name, descriptionCharspec, extensible, apiParameterName, description, null);
    }

    public CharacteristicOfVersionDTO(long id, long charspecId, String name,
                                      String descriptionCharspec, Boolean extensible, String apiParameterName,
                                      String description, String charspecValue) {
        this.id = id;
        this.charspecId = charspecId;
        this.name = name;
        this.descriptionCharspec = descriptionCharspec;
        this.extensible = extensible;
        this.apiParameterName = apiParameterName;
        this.description = description;
        this.charspecValue = charspecValue;
    }

    public CharacteristicOfVersionDTO(long id, long charspecId, String name, String apiParameterName,
                                      String description) {
        this(id, charspecId, name, apiParameterName, description, null);
    }

    public CharacteristicOfVersionDTO(long id, long charspecId, String name, String apiParameterName,
                                      String description, String charspecValue) {
        this(id, charspecId, name, null, null, apiParameterName, description, charspecValue);
    }
}
