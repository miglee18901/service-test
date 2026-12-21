package org.example.utils;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.provider.authentication.OAuth2AuthenticationDetails;

import java.util.Collections;
import java.util.LinkedHashMap;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class DomainAuthenticationFixture {
    private DomainAuthenticationFixture() {
    }

    public static void authenticate(Object domainId) {
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                "operator", "unused", Collections.emptyList());
        LinkedHashMap<String, Object> claims = new LinkedHashMap<>();
        claims.put(SecurityUtils.DOMAIN_ID, domainId);
        OAuth2AuthenticationDetails details = mock(OAuth2AuthenticationDetails.class);
        when(details.getDecodedDetails()).thenReturn(claims);
        authentication.setDetails(details);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
