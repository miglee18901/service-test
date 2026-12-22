package org.example.controller;

import org.example.service.OfferVersionPolicyCharspecUseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class OfferVersionPolicyCharspecUseControllerTest {
    private static final String EXPORT_PATH = "/offer-version-policy-charspec-use/{versionPolicyCharspecId}/export";

    @Mock
    private OfferVersionPolicyCharspecUseService service;

    @InjectMocks
    private OfferVersionPolicyCharspecUseController controller;

    private MockMvc mvc;

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void exportOfferVersionPolicyCharspecUse_validRequest_returnsExcelAttachment() throws Exception {
        byte[] file = {1, 2, 3};
        when(service.exportOfferVersionPolicyCharspecUse(7L, 99L)).thenReturn(new ByteArrayInputStream(file));

        mvc.perform(get(EXPORT_PATH, 7L).param("offerVersionId", "99"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/vnd.ms-excel"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=offerVersionPolicyCharspecUse.xls"))
                .andExpect(content().bytes(file));

        verify(service).exportOfferVersionPolicyCharspecUse(7L, 99L);
    }

    @Test
    void exportOfferVersionPolicyCharspecUse_missingVersionId_returnsBadRequest() throws Exception {
        mvc.perform(get(EXPORT_PATH, 1L)).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void exportOfferVersionPolicyCharspecUse_serviceReportsNotFound_returnsNotFound() throws Exception {
        when(service.exportOfferVersionPolicyCharspecUse(1L, 99L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        mvc.perform(get(EXPORT_PATH, 1L).param("offerVersionId", "99"))
                .andExpect(status().isNotFound());
    }
}
