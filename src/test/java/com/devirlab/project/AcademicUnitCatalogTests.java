package com.devirlab.project;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.repository.AcademicUnitRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AcademicUnitCatalogTests {
    @Autowired MockMvc mvc;
    @Autowired AcademicUnitRepository units;
    @Autowired ProjectCatalog catalog;

    @Test
    void catalogContainsEveryAduFacultyWithItsOfficialName() {
        assertThat(units.findAll()).extracting(AcademicUnit::getUnitName)
                .containsAll(ProjectCatalog.FACULTIES)
                .doesNotContain("Faculty of Engineering", "Faculty of Education", "Faculty of Communication");
        assertThat(ProjectCatalog.FACULTIES).hasSize(21).doesNotHaveDuplicates();
    }

    @Test
    void unitsAreListedInTurkishAlphabeticalOrder() {
        var names = units.findAllInTurkishOrder().stream().map(AcademicUnit::getUnitName).toList();
        assertThat(names.indexOf("İletişim Fakültesi")).isLessThan(names.indexOf("Kuşadası Denizcilik Fakültesi"));
        assertThat(names.indexOf("Söke Mimarlık ve Tasarım Fakültesi")).isLessThan(names.indexOf("Spor Bilimleri Fakültesi"));
        assertThat(names.indexOf("Sağlık Bilimleri Fakültesi")).isLessThan(names.indexOf("Siyasal Bilgiler Fakültesi"));
    }

    @Test
    void oldEnglishUnitNameIsRenamedAndNotDuplicated() throws Exception {
        AcademicUnit spor = units.findByUnitName("Spor Bilimleri Fakültesi").orElseThrow();
        // Simulate a unit stored by the first catalog under its English name.
        AcademicUnit legacy = units.findByUnitName("İletişim Fakültesi").orElseThrow();
        legacy.setUnitName("Faculty of Communication");
        units.saveAndFlush(legacy);
        catalog.run(null);
        // Same record (same id), so projects linked to it keep their faculty.
        assertThat(units.findById(legacy.getUnitId()).orElseThrow().getUnitName()).isEqualTo("İletişim Fakültesi");
        assertThat(units.findByUnitName("Faculty of Communication")).isEmpty();
        long count = units.count();
        catalog.run(null);
        assertThat(units.count()).isEqualTo(count);
        assertThat(spor.getUnitName()).isEqualTo("Spor Bilimleri Fakültesi");
    }

    @Test
    void homeFilterOffersEveryFaculty() throws Exception {
        var page = mvc.perform(get("/").param("misafir", "")).andExpect(status().isOk());
        for (String faculty : ProjectCatalog.FACULTIES) {
            page.andExpect(content().string(containsString("<option value=\"" + faculty + "\"")));
        }
        mvc.perform(get("/").param("misafir", "").param("koleksiyon", "kampus"))
                .andExpect(content().string(containsString("Kuşadası Denizcilik Fakültesi")));
    }
}
