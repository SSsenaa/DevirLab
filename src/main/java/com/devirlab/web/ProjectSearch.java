package com.devirlab.web;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * TASK-28 (US-25): keyword search over title, summary and keywords.
 * A locked card has no summary, so a search can never reveal text the viewer may not read.
 * normalize() does the same as the browser search in interface.js.
 */
final class ProjectSearch {
    private static final Locale TR = Locale.forLanguageTag("tr");

    private ProjectSearch() {
    }

    static List<GalleryCard> filter(List<GalleryCard> cards, String query) {
        String needle = normalize(query);
        if (needle.isEmpty()) {
            return cards;
        }
        return cards.stream().filter(card -> normalize(haystack(card)).contains(needle)).toList();
    }

    private static String haystack(GalleryCard card) {
        return card.title() + " " + card.summary() + " " + String.join(" ", card.keywords());
    }

    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return Normalizer.normalize(text.strip().toLowerCase(TR), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('ı', 'i');
    }
}
