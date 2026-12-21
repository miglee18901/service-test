package org.example.service;

import org.example.dao.CharacteristicOfVersionDTO;
import org.example.repository.OfferTemplateVersionCharspecUseRepository;
import org.example.utils.ExcelUtils.ExportLevel;
import org.example.utils.OCSUtils;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;

@Service
public class OfferTemplateVersionCharspecUseService {
    private final OfferTemplateVersionCharspecUseRepository offerTemplateVersionCharspecUseRepository;

    public OfferTemplateVersionCharspecUseService(OfferTemplateVersionCharspecUseRepository repository) {
        this.offerTemplateVersionCharspecUseRepository = repository;
    }

    public ByteArrayInputStream exportObjectsUseCharacteristic(Long charSpecId, Long offerTemplateVersionId)
            throws IOException {
        return exportObjectsUseCharacteristic(charSpecId, offerTemplateVersionId, false);
    }

    public ByteArrayInputStream exportObjectsUseCharacteristicWithValue(Long charSpecId, Long offerTemplateVersionId)
            throws IOException {
        return exportObjectsUseCharacteristic(charSpecId, offerTemplateVersionId, true);
    }

    private ByteArrayInputStream exportObjectsUseCharacteristic(Long charSpecId, Long offerTemplateVersionId,
                                                                boolean includeCharspecValue) throws IOException {
        Integer domainId = OCSUtils.getDomain();
        List<Long> actionIds = offerTemplateVersionCharspecUseRepository
                .findActionIdsByOfferTemplateVersionIdAndDomainId(offerTemplateVersionId, domainId);
        CharacteristicOfVersionDTO characteristicOfVersionDTO = offerTemplateVersionCharspecUseRepository
                .chooseCharacteristic(charSpecId, domainId, offerTemplateVersionId);
        CharacteristicExportTree tree = new CharacteristicExportTree();
        if (!actionIds.isEmpty()) {
            tree.appendExportPaths(offerTemplateVersionCharspecUseRepository.findTreeData(charSpecId, domainId, actionIds),
                    ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT,
                    ExportLevel.BLOCK, ExportLevel.NORMAL_RATE, ExportLevel.NORMALIZER);
            tree.appendExportPaths(offerTemplateVersionCharspecUseRepository.findTreeDataFromRateTable(charSpecId, domainId, actionIds),
                    ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT,
                    ExportLevel.BLOCK, ExportLevel.NORMAL_RATE);
            tree.appendExportPaths(offerTemplateVersionCharspecUseRepository.findActionDynamicFilterRateTableNormalizer(charSpecId, domainId, actionIds),
                    ExportLevel.ACTION,
                    ExportLevel.DYNAMIC_FILTER, ExportLevel.DYNAMIC_RATE, ExportLevel.DYNAMIC_NORMALIZER);
            tree.appendExportPaths(offerTemplateVersionCharspecUseRepository.findActionDynamicFilterRateTable(charSpecId, domainId, actionIds),
                    ExportLevel.ACTION, ExportLevel.DYNAMIC_FILTER, ExportLevel.DYNAMIC_RATE);
            tree.appendExportPaths(offerTemplateVersionCharspecUseRepository.findActionPriorityFilterRateTableNormalizer(charSpecId, domainId, actionIds),
                    ExportLevel.ACTION,
                    ExportLevel.PRIORITY_FILTER, ExportLevel.PRIORITY_RATE, ExportLevel.PRIORITY_NORMALIZER);
            tree.appendExportPaths(offerTemplateVersionCharspecUseRepository.findActionPriorityFilterRateTable(charSpecId, domainId, actionIds),
                    ExportLevel.ACTION, ExportLevel.PRIORITY_FILTER, ExportLevel.PRIORITY_RATE);
            tree.appendExportPaths(offerTemplateVersionCharspecUseRepository.findActionPriceComponentBlockFilterRateTableNormalizer(charSpecId, domainId, actionIds),
                    ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT,
                    ExportLevel.BLOCK, ExportLevel.BLOCK_FILTER, ExportLevel.FILTER_RATE, ExportLevel.FILTER_NORMALIZER);
            tree.appendExportPaths(offerTemplateVersionCharspecUseRepository.findActionPriceComponentBlockFilterRateTable(charSpecId, domainId, actionIds),
                    ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT,
                    ExportLevel.BLOCK, ExportLevel.BLOCK_FILTER, ExportLevel.FILTER_RATE);
        }
        return tree.toExcel(characteristicOfVersionDTO, includeCharspecValue);
    }
}
