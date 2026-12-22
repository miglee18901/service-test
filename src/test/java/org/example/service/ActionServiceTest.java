package org.example.service;

import org.example.repository.ActionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActionServiceTest {
    @Mock
    private ActionRepository actionRepository;

    @InjectMocks
    private ActionService actionService;

    @Test
    void findIdsHasMultiValueCharspec_matchingActions_returnsRepositoryIds() {
        List<Long> ids = Arrays.asList(42L, 73L);
        when(actionRepository.findIdsHasMultiValueCharspec()).thenReturn(ids);

        assertEquals(ids, actionService.findIdsHasMultiValueCharspec());
        verify(actionRepository).findIdsHasMultiValueCharspec();
    }

    @Test
    void findIdsHasMultiValueCharspec_noMatchingActions_returnsEmptyList() {
        when(actionRepository.findIdsHasMultiValueCharspec()).thenReturn(Collections.emptyList());

        assertEquals(Collections.emptyList(), actionService.findIdsHasMultiValueCharspec());
        verify(actionRepository).findIdsHasMultiValueCharspec();
    }
}
