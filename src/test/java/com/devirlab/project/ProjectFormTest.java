package com.devirlab.project;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** US-06 (required fields and length limits), US-09 (programs) and US-10 (keywords), without Spring. */
class ProjectFormTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void openValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    private static ProjectForm form(String title, String summary, String purpose, LocalDate start, String keywords,
                                    List<SupportProgram> programs) {
        return new ProjectForm(title, summary, purpose, start, null, "unit", "category", keywords, programs,
                null, null, null, null);
    }

    private static ProjectForm texts(String title, String summary, String purpose) {
        return form(title, summary, purpose, LocalDate.of(2026, 10, 1), null, null);
    }

    private static ProjectForm keywords(String keywords) {
        return form("Başlık", "Özet", "Amaç", LocalDate.of(2026, 10, 1), keywords, null);
    }

    private static Set<String> invalidFields(ProjectForm form) {
        return validator.validate(form).stream()
                .map(violation -> violation.getPropertyPath().toString()).collect(Collectors.toSet());
    }

    @Test
    void validFormHasNoErrors() {
        assertThat(invalidFields(texts("Başlık", "Özet", "Amaç"))).isEmpty();
    }

    @Test
    void requiredFieldsCannotBeMissing() {
        ProjectForm form = new ProjectForm(null, null, null, null, null, null, null, null, null, null, null, null, null);
        assertThat(invalidFields(form)).containsExactlyInAnyOrder(
                "title", "summary", "purpose", "startDate", "unitId", "categoryId");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\t\n", "\u2003"}) // the last one is a wide (em) space
    void blankTextsAreInvalid(String blank) {
        assertThat(invalidFields(texts(blank, blank, blank)))
                .containsExactlyInAnyOrder("title", "summary", "purpose");
    }

    @ParameterizedTest
    @CsvSource({"1, true", "254, true", "255, true", "256, false"})
    void titleLengthLimit(int length, boolean valid) {
        assertThat(invalidFields(texts("a".repeat(length), "Özet", "Amaç")).isEmpty()).isEqualTo(valid);
    }

    @ParameterizedTest
    @CsvSource({"1999, true", "2000, true", "2001, false"})
    void summaryAndPurposeLengthLimit(int length, boolean valid) {
        String text = "a".repeat(length);
        assertThat(invalidFields(texts("Başlık", text, "Amaç")).isEmpty()).isEqualTo(valid);
        assertThat(invalidFields(texts("Başlık", "Özet", text)).isEmpty()).isEqualTo(valid);
    }

    /** Browsers count a line break as one character in the text box but send it as two (CR LF). */
    @Test
    void aLineBreakCountsAsOneCharacter() {
        String text = "a".repeat(999) + "\r\n" + "b".repeat(1000);
        assertThat(invalidFields(texts("Başlık", text, text))).isEmpty();
        assertThat(invalidFields(texts("Başlık", text + "c", "Amaç"))).containsExactly("summary");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", ",", " , ,, "})
    void keywordsAreOptional(String keywords) {
        assertThat(keywords(keywords).keywordList()).isEmpty();
    }

    @Test
    void keywordsAreSplitTrimmedAndNotRepeated() {
        assertThat(keywords(" IoT, enerji ölçümü ,, IoT,ESP32 ").keywordList())
                .containsExactly("IoT", "enerji ölçümü", "ESP32");
    }

    @Test
    void repeatedAndUnknownProgramsAreDropped() {
        ProjectForm form = form("Başlık", "Özet", "Amaç", LocalDate.of(2026, 10, 1), null,
                Arrays.asList(SupportProgram.BAP, null, SupportProgram.BAP, SupportProgram.OTHER));
        assertThat(form.programs()).containsExactly(SupportProgram.BAP, SupportProgram.OTHER);
    }
}
