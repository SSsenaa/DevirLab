package com.devirlab.project;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
class ProjectCatalog implements ApplicationRunner {

    private final AcademicUnitRepository units;
    private final CategoryRepository categories;

    ProjectCatalog(AcademicUnitRepository units, CategoryRepository categories) {
        this.units = units;
        this.categories = categories;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // Give a new installation a small starting catalog. Preserve existing catalogs.
        if (units.count() == 0) {
            units.saveAll(List.of(new AcademicUnit("Faculty of Engineering"),
                    new AcademicUnit("Faculty of Education"), new AcademicUnit("Faculty of Communication")));
        }
        if (categories.count() == 0) {
            categories.saveAll(List.of(new Category("Course Project"), new Category("Graduation Project"),
                    new Category("Competition Project")));
        }
    }
}
