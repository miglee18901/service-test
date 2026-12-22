package org.example.service;

import org.example.dao.CategoryDTO;
import org.example.dao.Tree;
import org.example.model.Action;
import org.example.repository.ActionRepository;
import org.example.utils.OCSUtils;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class ActionService {
    private final ActionRepository actionRepository;

    public ActionService(ActionRepository actionRepository) {
        this.actionRepository = actionRepository;
    }

    public List<Long> findIdsHasMultiValueCharspec() {
        return actionRepository.findIdsHasMultiValueCharspec();
    }

    public List<Tree> getActionTreeForVersion(String name, Long offerVersionId, List<Long> removeIds, Boolean isPopup) {
        return search(name, null, null, null, removeIds);
    }

    public List<Tree> getActionTreeForVersionFilterByCategoryNameInOffer(
            String name, Long offerVersionId, Long offerTemplateVersionId, String categoryName, Long categoryId,
            Long actionTypeId, List<Long> removeIds, Boolean isPopup) {
        return search(name, categoryName, categoryId, actionTypeId, removeIds);
    }

    private List<Tree> search(String name, String categoryName, Long categoryId, Long actionTypeId, List<Long> removeIds) {
        String searchName = name.toLowerCase(Locale.ROOT);
        String searchCategory = categoryName == null ? "" : categoryName.trim().toLowerCase(Locale.ROOT);
        return actionRepository.findAllByDomainId(OCSUtils.getDomain()).stream()
                .filter(action -> !removeIds.contains(action.getId()))
                .filter(action -> action.getName().toLowerCase(Locale.ROOT).contains(searchName))
                .filter(action -> action.getCategoryName().toLowerCase(Locale.ROOT).contains(searchCategory))
                .filter(action -> categoryId == null || categoryId.equals(action.getCategoryId()))
                .filter(action -> actionTypeId == null || actionTypeId.equals(action.getActionTypeId()))
                .map(this::toTree)
                .collect(Collectors.toList());
    }

    private Tree toTree(Action action) {
        CategoryDTO node = new CategoryDTO();
        node.setId(action.getId());
        node.setName(action.getName());
        node.setTreeType("action");
        node.setEnable(true);
        node.setTemplates(Collections.emptyList());
        return node;
    }
}
