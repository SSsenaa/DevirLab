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

    public ExperienceForm {
        developmentProcess = lineBreaks(developmentProcess);
        attemptedMethods = lineBreaks(attemptedMethods);
        challenges = lineBreaks(challenges);
        lessonsLearned = lineBreaks(lessonsLearned);
        recommendations = lineBreaks(recommendations);
        continuationPoints = lineBreaks(continuationPoints);
    }

    /**
     * Browsers count a line break as one character but send two (CR LF); it is kept as one, so the server applies the
     * same limit as the text box.
     */
    static String lineBreaks(String text) {
        return text == null ? null : text.replace("\r\n", "\n");
    }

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