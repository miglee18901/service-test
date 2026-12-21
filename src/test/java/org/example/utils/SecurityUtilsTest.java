package org.example.utils;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SecurityUtilsTest {
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getDomainIdFromToken_withoutAuthentication_returnsUnauthorized() {
        SecurityContextHolder.clearContext();
        ResponseStatusException error = assertThrows(ResponseStatusException.class, OCSUtils::getDomain);
        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
    }

    @Test
    void getDomainIdFromToken_decodedClaims_convertsDomainAccordingToItsType() {
        DomainAuthenticationFixture.authenticate(7);
        assertEquals(Integer.valueOf(7), OCSUtils.getDomain());
        DomainAuthenticationFixture.authenticate("8");
        assertEquals(Integer.valueOf(8), OCSUtils.getDomain());
        DomainAuthenticationFixture.authenticate("invalid");
        assertEquals(Integer.valueOf(0), OCSUtils.getDomain());
        DomainAuthenticationFixture.authenticate(null);
        assertNull(OCSUtils.getDomain());
        DomainAuthenticationFixture.authenticate(Boolean.TRUE);
        assertNull(OCSUtils.getDomain());
    }
}
