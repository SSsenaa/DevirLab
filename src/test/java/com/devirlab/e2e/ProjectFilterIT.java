package com.devirlab.e2e;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** US-26 Project Filtering, on the example collection (8 projects). */
class ProjectFilterIT extends BaseSeleniumIT {

    /** ST-03: filters are combined and cleared. */
    @Test
    void filtersAreCombinedAndCleared() {
        open("/?koleksiyon=ornek");
        waitForCards(8);

        select("#year", "2023");
        select("#category", "Bitirme Projesi");
        waitForCards(3);

        select("#unit", "Ziraat Fakültesi");
        waitForCards(1);

        element("#toolbar-reset-filters").click();
        waitForCards(8);
    }

    /** ST-04: a combination that no project matches. */
    @Test
    void combinationWithoutAMatchShowsAMessage() {
        open("/?koleksiyon=ornek");
        waitForCards(8);

        select("#year", "2022");
        select("#category", "Bitirme Projesi");

        waitForCards(0);
        assertThat(element("#no-results h3").getText()).isEqualTo("Eşleşen proje bulunamadı");
    }
}
