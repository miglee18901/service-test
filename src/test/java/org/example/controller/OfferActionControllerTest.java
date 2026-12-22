package org.example.controller;

import org.example.service.ActionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class OfferActionControllerTest {
    @Mock
    private ActionService actionService;

    @InjectMocks
    private OfferActionController controller;

    private MockMvc mvc;

    @BeforeEach
    void setup() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "operator", "unused", Collections.singletonList(new SimpleGrantedAuthority("OFFER_ACTION_READ"))));
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getAction_isAliasTemplateFalse_excludesActionsWithMultiValueCharspec() throws Exception {
        List<Long> multiValueIds = Arrays.asList(42L, 73L);
        when(actionService.findIdsHasMultiValueCharspec()).thenReturn(multiValueIds);

        mvc.perform(post("/search-actions").param("isAliasTemplate", "false")).andExpect(status().isOk());

        verify(actionService).findIdsHasMultiValueCharspec();
        verify(actionService).getActionTreeForVersion("", null, multiValueIds, null);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "true")
    void getAction_isAliasTemplateTrueOrOmitted_keepsActionsWithMultiValueCharspec(String isAliasTemplate)
            throws Exception {
        MockHttpServletRequestBuilder request = post("/search-actions");
        if (isAliasTemplate != null) {
            request.param("isAliasTemplate", isAliasTemplate);
        }

        mvc.perform(request).andExpect(status().isOk());

        verify(actionService, never()).findIdsHasMultiValueCharspec();
        verify(actionService).getActionTreeForVersion("", null, Collections.emptyList(), null);
    }
}
