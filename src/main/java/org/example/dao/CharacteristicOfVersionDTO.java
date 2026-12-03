package org.example.dao;

import lombok.Value;
import lombok.AllArgsConstructor;

/** Mock projection: the original chooseCharacteristic projection was not supplied. */
@Value
@AllArgsConstructor
public class CharacteristicOfVersionDTO {
    Long charSpecId;
    Integer domainId;
    Long offerTemplateVersionId;
    String name;
    String descriptionCharspec;
    String apiParameterName;
    String description;
    String charspecValue;

    public CharacteristicOfVersionDTO(Long charSpecId, Integer domainId, Long offerTemplateVersionId, String name) {
        this(charSpecId, domainId, offerTemplateVersionId, name, null, null, null);
    }

    public CharacteristicOfVersionDTO(Long charSpecId, Integer domainId, Long offerTemplateVersionId, String name,
                                      String descriptionCharspec, String apiParameterName, String description) {
        this(charSpecId, domainId, offerTemplateVersionId, name, descriptionCharspec, apiParameterName, description, null);
    }
}
