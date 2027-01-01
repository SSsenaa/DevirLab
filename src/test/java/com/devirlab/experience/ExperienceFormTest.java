package com.devirlab.experience;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** US-15, US-17, US-18: the 5000 character limit of the experience fields (DEF-A01). */
class ExperienceFormTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static ExperienceForm withLesson(String lesson) {
        return new ExperienceForm("", "", "", lesson, "", "");
    }

    @Test
    void lineBreakCountsAsOneCharacterAtTheLimit() {
        ExperienceForm form = withLesson("a".repeat(2499) + "\r\n" + "a".repeat(2500));

        assertThat(form.lessonsLearned()).hasSize(5000).doesNotContain("\r");
        assertThat(validator.validate(form)).isEmpty();
    }

    @Test
    void oneCharacterOverTheLimitIsRejected() {
        ExperienceForm form = withLesson("a".repeat(2500) + "\r\n" + "a".repeat(2500));

        assertThat(validator.validate(form)).hasSize(1);
    }
}
