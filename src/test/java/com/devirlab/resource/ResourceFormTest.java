package com.devirlab.resource;

import com.devirlab.domain.ResourceType;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** US-13 and US-14: required values, length limits and accepted addresses of an external resource. */
class ResourceFormTest {

    private static final String URL = "https://example.com/";

    private static Set<String> invalidFields(String title, String url, ResourceType type) {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            return factory.getValidator().validate(new ResourceForm(title, url, type)).stream()
                    .map(violation -> violation.getPropertyPath().toString()).collect(Collectors.toSet());
        }
    }

    @Test
    void titleAddressAndTypeAreRequired() {
        assertThat(invalidFields("Depo", URL, ResourceType.DEMO)).isEmpty();
        assertThat(invalidFields(null, null, null)).containsExactlyInAnyOrder("title", "url", "resourceType");
        assertThat(invalidFields("  ", " ", null)).containsExactlyInAnyOrder("title", "url", "resourceType");
    }

    @ParameterizedTest
    @CsvSource({"1, true", "255, true", "256, false"})
    void titleLengthLimit(int length, boolean valid) {
        assertThat(invalidFields("a".repeat(length), URL, ResourceType.DEMO).isEmpty()).isEqualTo(valid);
    }

    @ParameterizedTest
    @CsvSource({"1999, true", "2000, true", "2001, false"})
    void addressLengthLimit(int length, boolean valid) {
        String url = URL + "a".repeat(length - URL.length());
        assertThat(invalidFields("Depo", url, ResourceType.DEMO).isEmpty()).isEqualTo(valid);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://example.com", "HTTPS://example.com", " https://example.com:8443/a?b=c#d ",
            "http://localhost:8080", "https://tr.wikipedia.org/wiki/Aydın", "https://öğrenci.example.com/proje",
            "https://sensor_net.example.com"})
    void webAddressesAreAccepted(String url) {
        assertThat(new ResourceForm("Depo", url, ResourceType.OTHER).hasWebAddress()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "example.com", "https:", "https://", "https:///a", "https://:8080", "mailto:a@example.com",
            "javascript:alert(1)", "https://user@example.com", "https://user:pw@öğrenci.example.com", "https://a b.com"})
    void otherAddressesAreRefused(String url) {
        assertThat(new ResourceForm("Depo", url, ResourceType.OTHER).hasWebAddress()).isFalse();
    }
}
