package org.example.repository;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class OfferTemplateVersionCharspecUseRepositoryTest {
    @Test
    void repositoryQueries_fourNativeQueries_bindNamedParametersWithMatchingCase() {
        int nativeQueryCount = 0;
        for (Method method : OfferTemplateVersionCharspecUseRepository.class.getDeclaredMethods()) {
            Query query = method.getAnnotation(Query.class);
            if (query == null) {
                continue;
            }
            nativeQueryCount++;
            assertTrue(query.nativeQuery());
            Set<String> bindings = new HashSet<>();
            for (Parameter parameter : method.getParameters()) bindings.add(parameter.getAnnotation(Param.class).value());
            Set<String> placeholders = new HashSet<>();
            Matcher matcher = Pattern.compile(":([A-Za-z][A-Za-z0-9]*)").matcher(query.value());
            while (matcher.find()) placeholders.add(matcher.group(1));
            assertEquals(bindings, placeholders, method.getName());
            assertTrue(bindings.contains("actionIds"), method.getName());
        }
        assertEquals(4, nativeQueryCount);
    }
}
