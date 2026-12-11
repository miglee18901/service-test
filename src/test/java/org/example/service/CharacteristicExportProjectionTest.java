package org.example.service;

import org.example.repository.OfferTemplateVersionCharspecUseRepository;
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

class CharacteristicExportProjectionTest {
    @Test
    void repositoryQueries_fourNativeQueries_bindNamedParametersWithMatchingCase() {
        assertEquals(4, OfferTemplateVersionCharspecUseRepository.class.getDeclaredMethods().length);
        for (Method method : OfferTemplateVersionCharspecUseRepository.class.getDeclaredMethods()) {
            Query query = method.getAnnotation(Query.class);
            assertNotNull(query);
            assertTrue(query.nativeQuery());
            Set<String> bindings = new HashSet<>();
            for (Parameter parameter : method.getParameters()) bindings.add(parameter.getAnnotation(Param.class).value());
            Set<String> placeholders = new HashSet<>();
            Matcher matcher = Pattern.compile(":([A-Za-z][A-Za-z0-9]*)").matcher(query.value());
            while (matcher.find()) placeholders.add(matcher.group(1));
            assertEquals(bindings, placeholders, method.getName());
        }
    }
}
