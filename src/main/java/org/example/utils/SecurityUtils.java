package org.example.utils;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.provider.authentication.OAuth2AuthenticationDetails;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class SecurityUtils {
    public static final String DOMAIN_ID = "domainId";

    private SecurityUtils() { }

    public static Integer getDomainIdFromToken() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken || !getCurrentUserLogin().isPresent()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        return getDomainId(getDecodedDetailsFromToken(authentication));
    }

    @SuppressWarnings("unchecked")
    private static LinkedHashMap<String, Object> getDecodedDetailsFromToken(Authentication authentication) {
        OAuth2AuthenticationDetails details = (OAuth2AuthenticationDetails) authentication.getDetails();
        return (LinkedHashMap<String, Object>) details.getDecodedDetails();
    }

    private static Integer getDomainId(Map<String, Object> decodedDetails) {
        Object domainId = decodedDetails.get(DOMAIN_ID);
        if (domainId instanceof Integer) {
            return (Integer) domainId;
        }
        if (domainId instanceof String) {
            try {
                return Integer.valueOf((String) domainId);
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return null;
    }

    public static Optional<String> getCurrentUserLogin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return Optional.empty();
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof UserDetails) {
            return Optional.of(((UserDetails) principal).getUsername());
        }
        return principal instanceof String ? Optional.of((String) principal) : Optional.empty();
    }
}
