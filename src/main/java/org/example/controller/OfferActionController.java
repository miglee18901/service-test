package org.example.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.example.dao.ActionDTO;
import org.example.dao.ActionType;
import org.example.dao.Tree;
import org.example.service.ActionService;
import org.example.service.OfferTemplateVersionActionService;
import org.example.service.OfferVersionActionService;
import org.example.utils.OCSUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@RestController
public class OfferActionController {
    @Autowired
    private OfferTemplateVersionActionService offerTemplateVersionActionService;

    @Autowired
    private OfferVersionActionService offerVersionActionService;

    @Autowired
    private ActionService actionService;

    @PostMapping("/search-actions")
    @JsonView(Tree.class)
    public ResponseEntity<List<Tree>> getAction(
            @RequestParam(value = "name", defaultValue = "") String name,
            @RequestParam(value = "offerVersionId", required = false) Long offerVersionId,
            @RequestParam(value = "offerTemplateVersionId", required = false) Long offerTemplateVersionId,
            @RequestParam(value = "isPopup", required = false) Boolean isPopup,
            @RequestParam(value = "categoryName", required = false) String categoryName,
            @RequestParam(value = "categoryId", required = false) Long categoryId,
            @RequestParam(value = "actionTypeId", required = false) Long actionTypeId,
            @RequestParam(value = "isAliasTemplate", required = false, defaultValue = "true") Boolean isAliasTemplate,
            @RequestBody(required = false) List<ActionDTO> actionsDTO) {
        requireActionPermission();
        if (offerVersionId != null && offerTemplateVersionId != null) {
            return ResponseEntity.badRequest().build();
        }
        List<Long> removeIds = new ArrayList<>();
        if (offerTemplateVersionId != null) {
            removeIds.addAll(offerTemplateVersionActionService.getActionIds(offerTemplateVersionId, OCSUtils.getDomain()));
        }
        if (offerVersionId != null) {
            removeIds.addAll(offerVersionActionService.getActionIds(offerVersionId, OCSUtils.getDomain()));
        }
        if (!CollectionUtils.isEmpty(actionsDTO)) {
            removeIds.removeAll(actionsDTO.stream().filter(action -> action.getActionType() == ActionType.DELETE)
                    .map(ActionDTO::getId).collect(Collectors.toList()));
            removeIds.addAll(actionsDTO.stream().filter(action -> action.getActionType() == ActionType.ADD)
                    .map(ActionDTO::getId).collect(Collectors.toList()));
        }
        if (!isAliasTemplate) {
            removeIds.addAll(actionService.findIdsHasMultiValueCharspec());
        }
        String searchName = name != null ? name.trim() : "";
        List<Tree> list;
        if (!StringUtils.hasText(categoryName)) {
            list = actionService.getActionTreeForVersion(searchName, offerVersionId, removeIds, isPopup);
        } else {
            list = actionService.getActionTreeForVersionFilterByCategoryNameInOffer(searchName,
                    offerVersionId, offerTemplateVersionId, categoryName, categoryId, actionTypeId, removeIds, isPopup);
        }
        return ResponseEntity.ok().body(list);
    }

    private void requireActionPermission() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        boolean allowed = authentication.getAuthorities().stream().anyMatch(authority ->
                "OFFER_ACTION_READ".equals(authority.getAuthority()) || "OFFER_ACTION_WRITE".equals(authority.getAuthority()));
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}
