package org.example.service;

import org.example.client.MockOfferTemplateVersionCharspecUseRepository;
import org.example.dao.Tree;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CharacteristicTreeBuilderTest {
    private final OfferTemplateVersionCharspecUseService service =
            new OfferTemplateVersionCharspecUseService(new MockOfferTemplateVersionCharspecUseRepository());

    @Test
    void buildTree_duplicatePaths_groupsNodesInInsertionOrderWithinEachParent() {
        List<Object[]> rows = Arrays.asList(
                new Object[]{2L, "second", 20L, "child-a"},
                new Object[]{1L, "first", 20L, "different-parent-child"},
                new Object[]{2L, "ignored later name", 21L, "child-b"},
                new Object[]{2L, "second", 20L, "child-a"});
        List<Tree> roots = service.buildTree(rows, 0, 1);
        assertEquals(2, roots.size());
        assertEquals(2L, roots.get(0).getId());
        assertEquals("second", roots.get(0).getName());
        assertEquals("action", roots.get(0).getTreeType());
        assertEquals(4, roots.get(0).getPosIndex());
        assertEquals(2, roots.get(0).getTemplates().size());
        assertEquals(20L, roots.get(0).getTemplates().get(0).getId());
        assertEquals(21L, roots.get(0).getTemplates().get(1).getId());
        assertEquals("PC", roots.get(0).getTemplates().get(0).getTreeType());
        assertTrue(roots.get(0).getTemplates().get(0).getTemplates().isEmpty());
        assertEquals("different-parent-child", roots.get(1).getTemplates().get(0).getName());
    }

    @Test
    void buildTree_sixLevelPath_assignsNodeTypesAndConvertsIdsToLong() {
        Object[] row = {new BigDecimal("1"), "a", 2, "p", 3L, "b", 4L, "f", 5L, "r", 6L, "n"};
        Tree node = service.buildTree(Collections.singletonList(row), 0, 1).get(0);
        String[] types = {"action", "PC", "Block", "Rating filter", "Rate table", "Normalize"};
        for (int i = 0; i < types.length; i++) {
            assertEquals((long) i + 1, node.getId());
            assertEquals(types[i], node.getTreeType());
            assertEquals(12, node.getPosIndex());
            if (i < types.length - 1) node = node.getTemplates().get(0);
        }
        assertNull(node.getTemplates());
    }

    @Test
    void buildTree_nullOrEmptyRowsAndNullIds_ignoresEmptyInputAndGroupsNullIds() {
        assertTrue(service.buildTree(null, 0, 1).isEmpty());
        assertTrue(service.buildTree(Collections.emptyList(), 0, 1).isEmpty());
        assertTrue(service.buildTree(Collections.singletonList(new Object[0]), 0, 1).isEmpty());
        Tree node = service.buildTree(Collections.singletonList(new Object[]{null, null}), 0, 7).get(0);
        assertNull(node.getId());
        assertNull(node.getName());
        assertEquals("Rating filter", node.getTreeType());
        assertTrue(node.getTemplates().isEmpty());
    }

    @Test
    void exportObjectsUseCharacteristic_incompleteProjection_reportsUnexpectedWidth() {
        MockOfferTemplateVersionCharspecUseRepository repository =
                mock(MockOfferTemplateVersionCharspecUseRepository.class);
        when(repository.findTreeData(eq(42L), anyInt()))
                .thenReturn(Collections.singletonList(new Object[]{1L, "action"}));
        OfferTemplateVersionCharspecUseService exporter = new OfferTemplateVersionCharspecUseService(repository);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> exporter.exportObjectsUseCharacteristic(42L, 10L));

        assertEquals("Unexpected characteristic export projection width: 2", error.getMessage());
    }
}
