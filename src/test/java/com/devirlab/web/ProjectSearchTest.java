package com.devirlab.web;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProjectSearchTest {

    private static GalleryCard card(boolean locked) {
        return new GalleryCard("1", "Akıllı Sulama", "Toprak nemini ölçer", "Su tasarrufu", 2026, "",
                "Bitirme Projesi", List.of(), "Mühendislik Fakültesi", "", "", null,
                List.of("sensör", "IoT"), locked, List.of(), List.of());
    }

    @Test
    void findsByTitleSummaryAndKeywordIgnoringCaseAndTurkishLetters() {
        List<GalleryCard> cards = List.of(card(false));
        assertThat(ProjectSearch.filter(cards, "AKILLI sulama")).hasSize(1);
        assertThat(ProjectSearch.filter(cards, "toprak NEMİ")).hasSize(1);
        assertThat(ProjectSearch.filter(cards, "sensor")).hasSize(1);
        assertThat(ProjectSearch.filter(cards, "IOT")).hasSize(1);
    }

    @Test
    void blankQueryKeepsEverythingAndUnknownWordFindsNothing() {
        List<GalleryCard> cards = List.of(card(false));
        assertThat(ProjectSearch.filter(cards, "  ")).isEqualTo(cards);
        assertThat(ProjectSearch.filter(cards, "blockchain")).isEmpty();
    }

    @Test
    void lockedCardCannotBeFoundThroughItsHiddenSummary() {
        List<GalleryCard> cards = List.of(card(true));
        assertThat(ProjectSearch.filter(cards, "toprak")).isEmpty();
        assertThat(ProjectSearch.filter(cards, "sulama")).hasSize(1);
    }
}
