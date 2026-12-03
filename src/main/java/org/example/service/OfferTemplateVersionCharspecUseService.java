package org.example.service;

import org.example.client.MockOfferTemplateVersionCharspecUseRepository;
import org.example.dao.Tree;
import org.example.dao.CategoryDTO;
import org.example.dao.CharacteristicOfVersionDTO;
import org.example.utils.ExcelUtils;
import org.example.utils.OCSUtils;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.IdentityHashMap;

@Service
public class OfferTemplateVersionCharspecUseService {
    private final MockOfferTemplateVersionCharspecUseRepository offerTemplateVersionCharspecUseRepository;
    private static final String SHEETNewTast = "ListCharacteristic";
    private static final String[] HEADERNewTasts = {"ID", "Name", "Default Value", "API Param Name", "Description", "Action", "Price Component", "Block", "Rate table", "Normalize"};
    private static final String TITLENewTast = "List Characteristic ";
    // MOCK column mapping: original ID_COLUMNS/NAME_COLUMNS definitions were not supplied.
    private static final int[] ID_COLUMNS = {0, 2, 4, 6, 8, 10};
    private static final int[] NAME_COLUMNS = {1, 3, 5, 7, 9, 11};

    private enum ExportLevel {
        ACTION(4, "action"), PC(11, "PC"), BLOCK(12, "Block"),
        DYNAMIC_FILTER(5, "Rating filter"), DYNAMIC_RATE(6, "Rate table"), DYNAMIC_NORMALIZER(7, "Normalize"),
        PRIORITY_FILTER(8, "Rating filter"), PRIORITY_RATE(9, "Rate table"), PRIORITY_NORMALIZER(10, "Normalize"),
        BLOCK_FILTER(13, "Rating filter"), FILTER_RATE(14, "Rate table"), FILTER_NORMALIZER(15, "Normalize"),
        NORMAL_RATE(16, "Rate table"), NORMALIZER(17, "Normalize");

        final int column;
        final String type;

        ExportLevel(int column, String type) {
            this.column = column;
            this.type = type;
        }
    }

    public OfferTemplateVersionCharspecUseService(MockOfferTemplateVersionCharspecUseRepository repository) {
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
        List<Object[]> listTree = offerTemplateVersionCharspecUseRepository.findTreeData(charSpecId, domainId);
        CharacteristicOfVersionDTO characteristicOfVersionDTO = offerTemplateVersionCharspecUseRepository.chooseCharacteristic(charSpecId, domainId, offerTemplateVersionId);
        List<Tree> result = new ArrayList<>();
        Map<Tree, Map<Integer, Map<Long, Tree>>> nodesByParent = new IdentityHashMap<>();
        Map<Tree, Integer> columnsByNode = new IdentityHashMap<>();
        appendExportPaths(listTree, result, nodesByParent, columnsByNode, ExportLevel.ACTION, ExportLevel.PC,
                ExportLevel.BLOCK, ExportLevel.NORMAL_RATE, ExportLevel.NORMALIZER);
        List<Object[]> listActionDynamic = offerTemplateVersionCharspecUseRepository.findActionDynamicFilterRateTableNormalizer(charSpecId, domainId);
        appendExportPaths(listActionDynamic, result, nodesByParent, columnsByNode, ExportLevel.ACTION,
                ExportLevel.DYNAMIC_FILTER, ExportLevel.DYNAMIC_RATE, ExportLevel.DYNAMIC_NORMALIZER);
        List<Object[]> listActionPriority = offerTemplateVersionCharspecUseRepository.findActionPriorityFilterRateTableNormalizer(charSpecId, domainId);
        appendExportPaths(listActionPriority, result, nodesByParent, columnsByNode, ExportLevel.ACTION,
                ExportLevel.PRIORITY_FILTER, ExportLevel.PRIORITY_RATE, ExportLevel.PRIORITY_NORMALIZER);
        List<Object[]> listActionAllBlockFilter = offerTemplateVersionCharspecUseRepository.findActionPriceComponentBlockFilterRateTableNormalizer(charSpecId, domainId);
        appendExportPaths(listActionAllBlockFilter, result, nodesByParent, columnsByNode, ExportLevel.ACTION, ExportLevel.PC,
                ExportLevel.BLOCK, ExportLevel.BLOCK_FILTER, ExportLevel.FILTER_RATE, ExportLevel.FILTER_NORMALIZER);
        if (includeCharspecValue) {
            return ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataWithCharspecValue(characteristicOfVersionDTO,
                    result, SHEETNewTast, TITLENewTast, columnsByNode);
        }
        return ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataTest(characteristicOfVersionDTO, result, SHEETNewTast,
                TITLENewTast, columnsByNode);
    }

    private void appendExportPaths(List<Object[]> rows, List<Tree> roots,
                                   Map<Tree, Map<Integer, Map<Long, Tree>>> nodesByParent,
                                   Map<Tree, Integer> columnsByNode,
                                   ExportLevel... levels) {
        for (Object[] row : rows) {
            if (row.length != levels.length * 2) {
                throw new IllegalArgumentException("Unexpected characteristic export projection width: " + row.length);
            }
            Tree parent = null;
            List<Tree> siblings = roots;
            for (int i = 0; i < levels.length; i++) {
                Long id = ((Number) row[i * 2]).longValue();
                ExportLevel level = levels[i];
                Map<Long, Tree> nodes = nodesByParent.computeIfAbsent(parent, ignored -> new LinkedHashMap<>())
                        .computeIfAbsent(level.column, ignored -> new LinkedHashMap<>());
                Tree node = nodes.get(id);
                if (node == null) {
                    node = new CategoryDTO();
                    node.setId(id);
                    node.setName(row[i * 2 + 1] == null ? "" : row[i * 2 + 1].toString());
                    node.setTreeType(level.type);
                    columnsByNode.put(node, level.column);
                    node.setTemplates(new ArrayList<>());
                    nodes.put(id, node);
                    siblings.add(node);
                }
                parent = node;
                siblings = node.getTemplates();
            }
        }
    }

    // MOCK overload: only the three-argument overload was supplied. Demo roots are actions.
    protected List<Tree> buildTree(List<Object[]> rows) {
        return buildTree(rows, 0, 1);
    }

    public List<Tree> buildTree(List<Object[]> rows, int level, int type) {
        return buildTreeRecursiveOnly(rows, level, type);
    }

    private List<Tree> buildTreeRecursiveOnly(List<Object[]> rows, int level, int type) {
        List<Tree> result = new ArrayList<>();
        if (rows == null || rows.isEmpty()) {
            return result;
        }
        Map<Object, List<Object[]>> groupedRows = new LinkedHashMap<>();
        int idColumn = ID_COLUMNS[level];
        if (idColumn >= rows.get(0).length) {
            return result;
        }
        for (Object[] row : rows) {
            Object id = row[idColumn];
            groupedRows.computeIfAbsent(id, key -> new ArrayList<>()).add(row);
        }
        for (Map.Entry<Object, List<Object[]>> entry : groupedRows.entrySet()) {
            Tree dto = new CategoryDTO();
            Object id = entry.getKey();
            dto.setId(id == null ? null : ((Number) id).longValue());
            dto.setPosIndex(rows.get(0).length);
            int nameColumn = NAME_COLUMNS[level];
            //    if (nameColumn >= 0) {
            Object name = entry.getValue().get(0)[nameColumn];
            dto.setName(name == null ? null : name.toString());
            switch (type) {
                case 1:
                    dto.setTreeType("action");
                    break;
                case 3:
                    dto.setTreeType("PC");
                    break;
                case 5:
                    dto.setTreeType("Block");
                    break;
                case 7:
                    dto.setTreeType("Rating filter");
                    break;
                case 9:
                    dto.setTreeType("Rate table");
                    break;
                case 11:
                    dto.setTreeType("Normalize");
                    break;
                default:
                    break;
            }

            // Đệ quy xuống cấp tiếp theo
            if (level + 1 < ID_COLUMNS.length) {
                dto.setTemplates(buildTreeRecursiveOnly(entry.getValue(), level + 1, type + 2));
            }
            result.add(dto);
        }
        return result;
    }
}
