package com.devirlab.project;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.Project;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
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

    static final String COMPETITION_PROJECT = "Competition Project";

    /**
     * Category names used by the first catalog. "Competition Project" was a program, not a type:
     * its projects become "Bağımsız Proje" and get the "Diğer" program, so the competition is not lost.
     */
    private static final Map<String, String> RENAMED_CATEGORIES = Map.of(
            "Course Project", "Ders Projesi",
            "Graduation Project", "Bitirme Projesi",
            COMPETITION_PROJECT, "Bağımsız Proje");

    /** Unit names used by the first catalog. Existing records keep their projects and get the official name. */
    private static final Map<String, String> RENAMED_UNITS = Map.of(
            "Faculty of Engineering", "Mühendislik Fakültesi",
            "Faculty of Education", "Eğitim Fakültesi",
            "Faculty of Communication", "İletişim Fakültesi");

    private final AcademicUnitRepository units;
    private final CategoryRepository categories;
    private final ProjectRepository projects;

    ProjectCatalog(AcademicUnitRepository units, CategoryRepository categories, ProjectRepository projects) {
        this.units = units;
        this.categories = categories;
        this.projects = projects;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        RENAMED_UNITS.forEach(this::renameOrMergeUnit);
        for (String faculty : FACULTIES) {
            if (units.findByUnitName(faculty).isEmpty()) {
                units.save(new AcademicUnit(faculty));
            }
        }
        RENAMED_CATEGORIES.forEach(this::renameOrMergeCategory);
        for (String type : PROJECT_TYPES) {
            if (categories.findByCategoryName(type).isEmpty()) {
                categories.save(new Category(type));
            }
        }
    }

    /**
     * Gives an old English unit its official name. If the official unit already exists,
     * its projects move there and the old record is removed, so the list never shows a faculty twice.
     */
    private void renameOrMergeUnit(String oldName, String officialName) {
        units.findByUnitName(oldName).ifPresent(old -> {
            var official = units.findByUnitName(officialName);
            if (official.isEmpty()) {
                old.setUnitName(officialName);
                units.saveAndFlush(old);
                return;
            }
            for (Project project : projects.findByAcademicUnit(old)) {
                project.setAcademicUnit(official.get());
                projects.save(project);
            }
            projects.flush();
            units.delete(old);
            units.flush();
        });
    }

    /** Same as {@link #renameOrMergeUnit} for project types. */
    private void renameOrMergeCategory(String oldName, String newName) {
        categories.findByCategoryName(oldName).ifPresent(old -> {
            if (COMPETITION_PROJECT.equals(oldName)) {
                for (Project project : projects.findByCategory(old)) {
                    if (project.getSupportPrograms().add(SupportProgram.OTHER)) {
                        projects.save(project);
                    }
                }
            }
            var current = categories.findByCategoryName(newName);
            if (current.isEmpty()) {
                old.setCategoryName(newName);
                categories.saveAndFlush(old);
                return;
            }
            for (Project project : projects.findByCategory(old)) {
                project.setCategory(current.get());
                projects.save(project);
            }
            projects.flush();
            categories.delete(old);
            categories.flush();
        });
    }
}
