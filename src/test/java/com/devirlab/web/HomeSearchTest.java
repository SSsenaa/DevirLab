package com.devirlab.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HomeSearchTest {
    @Autowired MockMvc mvc;

    @Test
    void exampleSearchShowsItsScopeAndMatchingProject() throws Exception {
        mvc.perform(get("/").param("koleksiyon", "ornek").param("q", "Otonom"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"ornek\" selected=\"selected\"")))
                .andExpect(content().string(containsString("Otonom Tarım İHA’sı")));
    }

    @Test
    void campusMissLinksToTheSameQueryInExamples() throws Exception {
        String query = "Otonom";
        var result = mvc.perform(get("/").param("koleksiyon", "kampus").param("q", query))
                .andExpect(status().isOk())
                .andExpect(model().attribute("cards", org.hamcrest.Matchers.empty()))
                .andExpect(content().string(containsString("value=\"kampus\" selected=\"selected\"")))
                .andExpect(content().string(containsString("“Otonom” ile eşleşen proje bulunamadı")))
                .andExpect(content().string(containsString("Arama kapsamı:")))
                .andExpect(content().string(containsString(
                        "id=\"explore-examples\" href=\"/?koleksiyon=ornek#arsiv\" hidden=\"hidden\"")))
                .andExpect(content().string(containsString("href=\"/?koleksiyon=ornek&amp;q=Otonom#arsiv\"")))
                .andExpect(content().string(containsString("href=\"/?koleksiyon=kampus#arsiv\"")))
                .andReturn();

        var otherPage = mvc.perform(get("/").param("koleksiyon", "ornek").param("q", query))
                .andExpect(status().isOk()).andReturn();
        int expected = ((java.util.List<?>) otherPage.getModelAndView().getModel().get("cards")).size();
        org.junit.jupiter.api.Assertions.assertTrue(expected > 0);
        org.junit.jupiter.api.Assertions.assertEquals(expected,
                result.getModelAndView().getModel().get("otherMatches"));
        org.hamcrest.MatcherAssert.assertThat(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8),
                containsString("<span>Örnek koleksiyonda</span> <span>" + expected + "</span> sonuç var"));
    }

    @Test
    void noMatchInEitherCollectionShowsNoSuggestion() throws Exception {
        mvc.perform(get("/").param("koleksiyon", "ornek").param("q", "zzzxyz"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Otonom Tarım İHA’sı"))))
                .andExpect(model().attribute("otherMatches", 0))
                .andExpect(content().string(containsString("“zzzxyz” ile eşleşen proje bulunamadı")))
                .andExpect(content().string(not(containsString("class=\"other-results\""))));
    }

    @Test
    void withoutAQueryThePageHasNoSearchSpecificMessage() throws Exception {
        mvc.perform(get("/").param("koleksiyon", "ornek"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("ile eşleşen proje bulunamadı"))))
                .andExpect(content().string(containsString("id=\"reset-search\"")))
                .andExpect(content().string(containsString("id=\"reset-filters\"")));
    }
}
