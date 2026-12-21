package org.example.utils;

public final class OCSUtils {
    private OCSUtils() { }

    public static Integer getDomain() {
        return SecurityUtils.getDomainIdFromToken();
    }
}
