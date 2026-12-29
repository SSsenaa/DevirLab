package com.devirlab.e2e;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** US-25 Project Search, on the example collection (8 projects). */
class ProjectSearchIT extends BaseSeleniumIT {

    /** ST-01: successful search. */
    @Test
    void searchShowsTheMatchingProject() {
        open("/?koleksiyon=ornek");
        waitForCards(8);

        element("#site-search").sendKeys("türbin");

        waitForCards(1);
        assertThat(element("#card-grid .gallery-card:not([hidden]) .card-title").getText())
                .isEqualTo("Rüzgâr Türbini Verimlilik Analizi");
    }

    /** ST-02: unsuccessful search. */
    @Test
    void searchWithoutAMatchShowsAMessage() {
        open("/?koleksiyon=ornek");
        waitForCards(8);

        element("#site-search").sendKeys("zzzxyz");

        waitForCards(0);
        assertThat(element("#no-results h3").getText())
                .isEqualTo("“zzzxyz” ile eşleşen proje bulunamadı");
    }
}
