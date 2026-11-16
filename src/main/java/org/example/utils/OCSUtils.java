package org.example.utils;

/** Compatibility adapter for the screenshot; domain lookup remains this project's existing mock. */
public final class OCSUtils {
    private OCSUtils() { }

    public static Integer getDomain() {
        return SecurityUtil.getDomainId();
    }
}
