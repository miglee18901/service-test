package org.example.service;

import org.example.constants.ReferTypeConstants;
import org.example.dao.CharacteristicOfVersionDTO;
import org.example.dao.Tree;
import org.example.model.OfferTemplateVersionPolicyCharspecUse;
import org.example.model.PolicyCharspec;
import org.example.model.ReferTable;
import org.example.repository.OfferTemplateVersionPolicyCharspecProjectionRepository;
import org.example.repository.OfferTemplateVersionPolicyCharspecUseRepository;
import org.example.repository.PolicyCharspecRepository;
import org.example.repository.ReferTableRepository;
import org.example.utils.ExcelUtils;
import org.example.utils.OCSUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.example.service.CharacteristicExportTree.SHEET_NAME;
import static org.example.service.CharacteristicExportTree.TITLE;
import static org.example.service.CharacteristicExportTree.appendExportPaths;

@Service
public class OfferTemplateVersionPolicyCharspecUseService {
    @Autowired
    private OfferTemplateVersionActionService offerTemplateVersionActionService;

    @Autowired
    private OfferTemplateVersionPolicyCharspecUseRepository offerTemplateVersionPolicyCharspecUseRepository;

    @Autowired
    private PolicyCharspecRepository policyCharspecRepository;

    @Autowired
    private ReferTableRepository referTableRepository;

    @Autowired
    private OfferTemplateVersionPolicyCharspecProjectionRepository otvpcRepository;

    public InputStream exportOfferTemplateVersionPolicyCharspecUse(Long policyCharspecId, Long offerTemplateVersionId)
            throws IOException {
        Integer domainId = getDomainId();
        Set<Long> actionIds = new HashSet<>(offerTemplateVersionActionService.getActionIds(offerTemplateVersionId, domainId));
        OfferTemplateVersionPolicyCharspecUse offerTemplateVersionPolicyCharspecUses =
                offerTemplateVersionPolicyCharspecUseRepository.findByIdAndDomainId(policyCharspecId, domainId);
        if (offerTemplateVersionPolicyCharspecUses == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Policy characteristic use not found");
        }
        PolicyCharspec policyCharspec = policyCharspecRepository.findByIdAndDomainId(
                offerTemplateVersionPolicyCharspecUses.getCharspecId(), domainId);
        if (policyCharspec == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Policy characteristic not found");
        }
        CharacteristicOfVersionDTO characteristicOfVersionDTO = new CharacteristicOfVersionDTO(
                offerTemplateVersionPolicyCharspecUses.getId(),
                policyCharspec.getId(), policyCharspec.getName(),
                offerTemplateVersionPolicyCharspecUses.getApiParameterName(),
                offerTemplateVersionPolicyCharspecUses.getDescription()
        );
        List<Tree> result = new ArrayList<>();
        Map<Tree, Map<Integer, Map<Long, Tree>>> nodesByParent = new IdentityHashMap<>();
        Map<Tree, Integer> columnsByNode = new IdentityHashMap<>();
        ReferTable referTable = referTableRepository.findByReferTypeAndValue(
                ReferTypeConstants.ObjectType, policyCharspec.getObjectType());
        switch (referTable.getName()) {
            case "ACTION": {
                List<Object[]> listTree = otvpcRepository.findTreeDataFromActionByIds(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION);
                break;
            }
            case "RESERVE_INFO": {
                List<Object[]> listTree = otvpcRepository.findTreeDataFromActionByReserveInfoIds(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION);
                break;
            }
            case "PRICE_COMPONENT": {
                List<Object[]> listTree = otvpcRepository.findTreeDataFromPriceComponent(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRICE_COMPONENT);
                break;
            }
            case "BLOCK": {
                List<Object[]> listTree = otvpcRepository.findTreeDataFromBlock(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRICE_COMPONENT, ExcelUtils.ExportLevel.BLOCK);
                break;
            }
            case "RATING_FILTER": {
                List<Object[]> listTree = otvpcRepository.findTreeDataFromRatingFilter(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRICE_COMPONENT, ExcelUtils.ExportLevel.BLOCK,
                        ExcelUtils.ExportLevel.BLOCK_FILTER);
                listTree = otvpcRepository.findTreeDataFromRatingFilterInActionDynamicFilter(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.DYNAMIC_FILTER);
                listTree = otvpcRepository.findTreeDataFromRatingFilterInActionPriorityFilter(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRIORITY_FILTER);
                break;
            }
            case "RATE_TABLE": {
                List<Object[]> listTree = otvpcRepository.findTreeDataFromRateTable(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRICE_COMPONENT, ExcelUtils.ExportLevel.BLOCK,
                        ExcelUtils.ExportLevel.NORMAL_RATE);
                listTree = otvpcRepository.findTreeDataFromRateTableInRatingFilter(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRICE_COMPONENT, ExcelUtils.ExportLevel.BLOCK,
                        ExcelUtils.ExportLevel.BLOCK_FILTER, ExcelUtils.ExportLevel.FILTER_RATE);
                listTree = otvpcRepository.findTreeDataFromRateTableInActionDynamicFilter(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.DYNAMIC_FILTER,
                        ExcelUtils.ExportLevel.DYNAMIC_RATE);
                listTree = otvpcRepository.findTreeDataFromRateTableInActionPriorityFilter(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRIORITY_FILTER,
                        ExcelUtils.ExportLevel.PRIORITY_RATE);
                break;
            }
            case "NORMALIZER": {
                List<Object[]> listTree = otvpcRepository.findTreeDataFromNormalizer(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRICE_COMPONENT, ExcelUtils.ExportLevel.BLOCK,
                        ExcelUtils.ExportLevel.NORMAL_RATE, ExcelUtils.ExportLevel.NORMALIZER);
                listTree = otvpcRepository.findTreeDataFromNormalizerInRatingFilter(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRICE_COMPONENT, ExcelUtils.ExportLevel.BLOCK,
                        ExcelUtils.ExportLevel.BLOCK_FILTER, ExcelUtils.ExportLevel.FILTER_RATE,
                        ExcelUtils.ExportLevel.NORMALIZER);
                listTree = otvpcRepository.findTreeDataFromNormalizerInActionDynamicFilter(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.DYNAMIC_FILTER,
                        ExcelUtils.ExportLevel.DYNAMIC_RATE, ExcelUtils.ExportLevel.NORMALIZER);
                listTree = otvpcRepository.findTreeDataFromNormalizerInActionPriorityFilter(
                        Collections.singleton(offerTemplateVersionPolicyCharspecUses.getObjectId()), domainId, actionIds);
                appendExportPaths(listTree, result, nodesByParent, columnsByNode,
                        ExcelUtils.ExportLevel.ACTION, ExcelUtils.ExportLevel.PRIORITY_FILTER,
                        ExcelUtils.ExportLevel.PRIORITY_RATE, ExcelUtils.ExportLevel.NORMALIZER);
                break;
            }
        }
        return ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataTest(
                characteristicOfVersionDTO, result, SHEET_NAME, TITLE, columnsByNode);
    }

    private Integer getDomainId() {
        return OCSUtils.getDomain();
    }
}
