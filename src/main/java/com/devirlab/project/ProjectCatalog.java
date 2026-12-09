package com.devirlab.project;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.SupportProgram;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.SupportProgramRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Component
class ProjectCatalog implements ApplicationRunner {

    /** Official names of all faculties of Aydın Adnan Menderes University (source: adu.edu.tr/tr/fakulteler). */
    static final List<String> FACULTIES = List.of(
            "Diş Hekimliği Fakültesi",
            "Eğitim Fakültesi",
            "Fen Fakültesi",
            "Hemşirelik Fakültesi",
            "İlahiyat Fakültesi",
            "İletişim Fakültesi",
            "İnsan ve Toplum Bilimleri Fakültesi",
            "Kuşadası Denizcilik Fakültesi",
            "Mühendislik Fakültesi",
            "Nazilli Güzel Sanatlar Fakültesi",
            "Nazilli İktisadi ve İdari Bilimler Fakültesi",
            "Sağlık Bilimleri Fakültesi",
            "Siyasal Bilgiler Fakültesi",
            "Söke İşletme Fakültesi",
            "Söke Mimarlık ve Tasarım Fakültesi",
            "Spor Bilimleri Fakültesi",
            "Tıp Fakültesi",
            "Turizm Fakültesi",
            "Uygulamalı Bilimler Fakültesi",
            "Veteriner Fakültesi",
            "Ziraat Fakültesi");

    /** Project types (Category): what kind of work the project is. Required, exactly one. */
    static final List<String> PROJECT_TYPES = List.of(
            "Ders Projesi",
            "Bitirme Projesi",
            "Tez Çalışması",
            "Araştırma Projesi",
            "Topluluk Projesi",
            "Bağımsız Proje");

    /** Competition / support programs (SupportProgram). Optional, any number. */
    static final List<String> SUPPORT_PROGRAMS = List.of(
            "TEKNOFEST",
            "TÜBİTAK 2209-A",
            "TÜBİTAK 2209-B",
            "BAP",
            SupportProgramRepository.OTHER);

    /** Category names used by the first catalog. "Competition Project" was a program, not a type. */
    private static final Map<String, String> RENAMED_CATEGORIES = Map.of(
            "Course Project", "Ders Projesi",
            "Graduation Project", "Bitirme Projesi",
            "Competition Project", "Bağımsız Proje");

    /** Unit names used by the first catalog. Existing records keep their projects and get the official name. */
    private static final Map<String, String> RENAMED_UNITS = Map.of(
            "Faculty of Engineering", "Mühendislik Fakültesi",
            "Faculty of Education", "Eğitim Fakültesi",
            "Faculty of Communication", "İletişim Fakültesi");

    private final AcademicUnitRepository units;
    private final CategoryRepository categories;
    private final SupportProgramRepository programs;

    ProjectCatalog(AcademicUnitRepository units, CategoryRepository categories, SupportProgramRepository programs) {
        this.units = units;
        this.categories = categories;
        this.programs = programs;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        RENAMED_UNITS.forEach((oldName, officialName) -> units.findByUnitName(oldName).ifPresent(unit -> {
            if (units.findByUnitName(officialName).isEmpty()) {
                unit.setUnitName(officialName);
                units.saveAndFlush(unit);
            }
        }));
        for (String faculty : FACULTIES) {
            if (units.findByUnitName(faculty).isEmpty()) {
                units.save(new AcademicUnit(faculty));
            }
        }
        RENAMED_CATEGORIES.forEach((oldName, newName) -> categories.findByCategoryName(oldName).ifPresent(category -> {
            if (categories.findByCategoryName(newName).isEmpty()) {
                category.setCategoryName(newName);
                categories.saveAndFlush(category);
            }
        }));
        for (String type : PROJECT_TYPES) {
            if (categories.findByCategoryName(type).isEmpty()) {
                categories.save(new Category(type));
            }
        }
        for (String program : SUPPORT_PROGRAMS) {
            if (programs.findByProgramName(program).isEmpty()) {
                programs.save(new SupportProgram(program));
            }
        }
    }
}
