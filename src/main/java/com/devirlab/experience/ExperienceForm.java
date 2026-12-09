package com.devirlab.experience;

import com.devirlab.domain.ExperienceRecord;
import jakarta.validation.constraints.Size;

public record ExperienceForm(
        @Size(max = 5000) String developmentProcess,
        @Size(max = 5000) String attemptedMethods,
        @Size(max = 5000) String challenges,
        @Size(max = 5000) String lessonsLearned,
        @Size(max = 5000) String recommendations,
        @Size(max = 5000) String continuationPoints) {

    static ExperienceForm empty() {
        return new ExperienceForm("", "", "", "", "", "");
    }

    static ExperienceForm from(ExperienceRecord r) {
        return new ExperienceForm(nz(r.getDevelopmentProcess()), nz(r.getAttemptedMethods()),
                nz(r.getChallenges()), nz(r.getLessonsLearned()),
                nz(r.getRecommendations()), nz(r.getContinuationPoints()));
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}