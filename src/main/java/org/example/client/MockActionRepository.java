package org.example.client;

import org.example.model.Action;
import org.example.repository.ActionRepository;
import org.example.utils.OCSUtils;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class MockActionRepository implements ActionRepository {
    private static final List<Action> ACTIONS = Collections.unmodifiableList(Arrays.asList(
            new Action(2043L, "PCRK.MK100.MIFT09", 1L, "Mobile", 1L, false),
            new Action(2969L, "test alias", 1L, "Mobile", 1L, true),
            new Action(3003L, "MOCK Action with direct rates", 2L, "Data", 2L, false)));

    @Override
    public List<Long> findIdsHasMultiValueCharspec() {
        return findAllByDomainId(OCSUtils.getDomain()).stream()
                .filter(Action::isHasMultiValueCharspec)
                .map(Action::getId)
                .collect(Collectors.toList());
    }

    @Override
    public List<Action> findAllByDomainId(Integer domainId) {
        return Integer.valueOf(1).equals(domainId) ? ACTIONS : Collections.emptyList();
    }
}
