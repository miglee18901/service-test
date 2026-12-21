package org.example.service;

import org.example.dao.CategoryDTO;
import org.example.dao.CharacteristicOfVersionDTO;
import org.example.dao.Tree;
import org.example.utils.ExcelUtils;
import org.example.utils.ExcelUtils.ExportLevel;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class CharacteristicExportTree {
    static final String SHEET_NAME = "ListCharacteristic";
    static final String TITLE = "List Characteristic ";

    private final List<Tree> roots = new ArrayList<>();
    private final Map<Tree, Map<Integer, Map<Long, Tree>>> nodesByParent = new IdentityHashMap<>();
    private final Map<Tree, Integer> columnsByNode = new IdentityHashMap<>();

    ByteArrayInputStream toExcel(CharacteristicOfVersionDTO characteristic, boolean includeCharspecValue)
            throws IOException {
        if (includeCharspecValue) {
            return ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataWithCharspecValue(
                    characteristic, roots, SHEET_NAME, TITLE, columnsByNode);
        }
        return ExcelUtils.ExcelUtilsForTask.exportGeoNetZoneDataTest(
                characteristic, roots, SHEET_NAME, TITLE, columnsByNode);
    }

    void appendExportPaths(List<Object[]> rows, ExportLevel... levels) {
        appendExportPaths(rows, roots, nodesByParent, columnsByNode, levels);
    }

    static void appendExportPaths(List<Object[]> rows, List<Tree> roots,
                                  Map<Tree, Map<Integer, Map<Long, Tree>>> nodesByParent,
                                  Map<Tree, Integer> columnsByNode, ExportLevel... levels) {
        for (Object[] row : rows) {
            if (row.length != levels.length * 2) {
                throw new IllegalArgumentException("Unexpected characteristic export projection width: " + row.length);
            }
            Tree parent = null;
            Collection<Tree> siblings = roots;
            for (int i = 0; i < levels.length; i++) {
                Long id = ((Number) row[i * 2]).longValue();
                ExportLevel level = levels[i];
                Map<Long, Tree> nodes = nodesByParent.computeIfAbsent(parent, ignored -> new LinkedHashMap<>())
                        .computeIfAbsent(level.getColumn(), ignored -> new LinkedHashMap<>());
                Tree node = nodes.get(id);
                if (node == null) {
                    node = new CategoryDTO();
                    node.setId(id);
                    node.setName(row[i * 2 + 1] == null ? "" : row[i * 2 + 1].toString());
                    node.setTreeType(level.getType());
                    columnsByNode.put(node, level.getColumn());
                    node.setTemplates(new ArrayList<>());
                    nodes.put(id, node);
                    siblings.add(node);
                }
                parent = node;
                siblings = node.getTemplates();
            }
        }
    }
}
