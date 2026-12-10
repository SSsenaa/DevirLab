package com.devirlab.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UniversityEmailPolicyTest {

    private final UniversityEmailPolicy policy = new UniversityEmailPolicy("adu.edu.tr");

    @Test
    void acceptsUniversityDomainAndSubDomains() {
        assertThat(policy.isUniversityEmail("advisor@adu.edu.tr")).isTrue();
        assertThat(policy.isUniversityEmail("student@stu.adu.edu.tr")).isTrue();
        assertThat(policy.isUniversityEmail("  Student@STU.ADU.EDU.TR ")).isTrue();
    }

    @Test
    void rejectsOtherDomains() {
        assertThat(policy.isUniversityEmail("someone@gmail.com")).isFalse();
        assertThat(policy.isUniversityEmail("someone@fakeadu.edu.tr")).isFalse();
        assertThat(policy.isUniversityEmail("someone@adu.edu.tr.evil.com")).isFalse();
        assertThat(policy.isUniversityEmail("no-at-sign")).isFalse();
        assertThat(policy.isUniversityEmail(null)).isFalse();
    }
}
