package org.example.service;

import org.example.constants.ReferTypeConstants;
import org.example.dao.CharacteristicOfVersionDTO;
import org.example.dao.Tree;
import org.example.model.OfferVersionPolicyCharspecValueUse;
import org.example.model.PolicyCharspec;
import org.example.model.ReferTable;
import org.example.repository.OfferTemplateVersionPolicyCharspecUseRepository;
import org.example.repository.OfferVersionPolicyCharspecValueUseRepository;
import org.example.repository.PolicyCharspecRepository;
import org.example.repository.ReferTableRepository;
import org.example.utils.ExcelUtils;
import org.example.utils.ExcelUtils.ExportLevel;
import org.example.utils.OCSUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.example.service.CharacteristicExportTree.SHEET_NAME;
import static org.example.service.CharacteristicExportTree.TITLE;
import static org.example.service.CharacteristicExportTree.appendExportPaths;

@Service
@Transactional
public class OfferVersionPolicyCharspecUseService {
    @Autowired
    private PolicyCharspecRepository policyCharspecRepository;

    @Autowired
    private OfferTemplateVersionPolicyCharspecUseRepository offerTemplateVersionPolicyCharspecUseRepository;

    @Autowired
    private OfferVersionPolicyCharspecValueUseRepository offerVersionPolicyCharspecValueUseRepository;

    @Autowired
    private OfferVersionActionService offerVersionActionService;

    @Autowired
    private ReferTableRepository referTableRepository;

    public InputStream exportOfferVersionPolicyCharspecUse(Long versionPolicyCharspecId, Long offerVersionId)
            throws IOException {
        Integer domainId = OCSUtils.getDomain();
        Set<Long> actionIds = offerVersionActionService.getActionIds(offerVersionId, domainId);
        OfferVersionPolicyCharspecValueUse offerVersionPolicyCharspecValueUse =
                offerVersionPolicyCharspecValueUseRepository.findByIdAndDomainId(versionPolicyCharspecId, domainId);
        if (offerVersionPolicyCharspecValueUse == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer version policy characteristic value use not found");
        }
        PolicyCharspec policyCharspec = policyCharspecRepository.findByIdAndDomainId(
                offerVersionPolicyCharspecValueUse.getCharspecId(), domainId);
        if (policyCharspec == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Policy characteristic not found");
        }
        CharacteristicOfVersionDTO characteristicOfVersionDTO = new CharacteristicOfVersionDTO(
                offerVersionPolicyCharspecValueUse.getId(),
                policyCharspec.getId(),
                policyCharspec.getName(),
                offerVersionPolicyCharspecValueUse.getApiParameterName(),
                offerVersionPolicyCharspecValueUse.getDescription(),
                offerVersionPolicyCharspecValueUse.getValue());
        Set<Long> objectIds = offerVersionPolicyCharspecValueUseRepository.findAllObjectIdByOfferTemplateVersionPolicyCharspecUse(
                offerVersionPolicyCharspecValueUse.getApiParameterName(), offerVersionPolicyCharspecValueUse.getCharspecId(),
                offerVersionId, domainId);
        List<Tree> result = new ArrayList<>();
        Map<Tree, Map<Integer, Map<Long, Tree>>> nodesByParent = new IdentityHashMap<>();
        Map<Tree, Integer> columnsByNode = new IdentityHashMap<>();
        ReferTable referTable = referTableRepository.findByReferTypeAndValue(
                ReferTypeConstants.ObjectType, policyCharspec.getObjectType());
        switch (referTable.getName()) {
            case "ACTION": {
                List<Object[]> listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromActionByIds(
                        objectIds, domainId);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION);
                break;
            }
            case "RESERVE_INFO": {
                List<Object[]> listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromActionByReserveInfoIds(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION);
                break;
            }
            case "PRICE_COMPONENT": {
                List<Object[]> listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromPriceComponent(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT);
                break;
            }
            case "BLOCK": {
                List<Object[]> listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromBlock(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT, ExportLevel.BLOCK);
                break;
            }
            case "RATING_FILTER": {
                List<Object[]> listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromRatingFilter(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT, ExportLevel.BLOCK,
                        ExportLevel.BLOCK_FILTER);
                listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromRatingFilterInActionDynamicFilter(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.DYNAMIC_FILTER);
                listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromRatingFilterInActionPriorityFilter(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRIORITY_FILTER);
                break;
            }
            case "RATE_TABLE": {
                List<Object[]> listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromRateTable(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT, ExportLevel.BLOCK,
                        ExportLevel.NORMAL_RATE);
                listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromRateTableInRatingFilter(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT, ExportLevel.BLOCK,
                        ExportLevel.BLOCK_FILTER, ExportLevel.FILTER_RATE);
                listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromRateTableInActionDynamicFilter(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.DYNAMIC_FILTER,
                        ExportLevel.DYNAMIC_RATE);
                listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromRateTableInActionPriorityFilter(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRIORITY_FILTER,
                        ExportLevel.PRIORITY_RATE);
                break;
            }
            case "NORMALIZER": {
                List<Object[]> listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromNormalizer(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT, ExportLevel.BLOCK,
                        ExportLevel.NORMAL_RATE, ExportLevel.NORMALIZER);
                listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromNormalizerInRatingFilter(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRICE_COMPONENT, ExportLevel.BLOCK,
                        ExportLevel.BLOCK_FILTER, ExportLevel.FILTER_RATE,
                        ExportLevel.NORMALIZER);
                listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromNormalizerInActionDynamicFilter(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.DYNAMIC_FILTER,
                        ExportLevel.DYNAMIC_RATE, ExportLevel.NORMALIZER);
                listTree = offerTemplateVersionPolicyCharspecUseRepository.findTreeDataFromNormalizerInActionPriorityFilter(
                        objectIds, domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExportLevel.ACTION, ExportLevel.PRIORITY_FILTER,
                        ExportLevel.PRIORITY_RATE, ExportLevel.NORMALIZER);
                break;
            }
        }
        return ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataWithCharspecValue(
                characteristicOfVersionDTO, result, SHEET_NAME, TITLE, columnsByNode);
    }
}
