package com.devirlab.e2e;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.VisibilityLevel;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * NFT-01 Response time (non-functional requirement).
 * Criterion: every main page is fully loaded in the browser within 2 seconds, in each of 5 loads.
 * The time is read from the browser (Navigation Timing API: from the request until the load event ends).
 */
class ResponseTimeIT extends SignedInSeleniumIT {

    static final long LIMIT_MS = 2000;
    static final int LOADS = 5;

    @Test
    void mainPagesLoadWithinTwoSeconds() {
        User student = createStudent("Süre Ölçümü");
        Project project = createProject(student, "Süre Ölçümü Projesi", VisibilityLevel.PUBLIC, null);

        assertLoadTime("/login");
        signIn(student);
        assertLoadTime("/");
        assertLoadTime("/projects/" + project.getProjectId());
        assertLoadTime("/my-projects");
        assertLoadTime("/access-requests/incoming");
    }

    private void assertLoadTime(String path) {
        open(path); // the first load prepares the page template, so it is not measured
        List<Long> times = new ArrayList<>();
        for (int i = 0; i < LOADS; i++) {
            open(path);
            times.add(loadTime());
        }
        long slowest = times.stream().mapToLong(Long::longValue).max().orElseThrow();
        long average = Math.round(times.stream().mapToLong(Long::longValue).average().orElseThrow());
        System.out.printf("NFT-01 %-30s slowest %4d ms, average %4d ms, all: %s%n", path, slowest, average, times);
        assertThat(slowest).as("slowest of %d loads of %s, in ms", LOADS, path).isLessThan(LIMIT_MS);
    }

    /** Milliseconds from the request to the end of the load event of the current page. */
    private long loadTime() {
        JavascriptExecutor browser = (JavascriptExecutor) driver;
        String script = "const n = performance.getEntriesByType('navigation')[0];"
                + " return n && n.loadEventEnd > 0 ? n.loadEventEnd - n.startTime : -1;";
        wait.until(d -> ((Number) browser.executeScript(script)).doubleValue() >= 0);
        return Math.round(((Number) browser.executeScript(script)).doubleValue());
    }
}
