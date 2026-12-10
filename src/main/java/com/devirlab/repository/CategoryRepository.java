package com.devirlab.repository;

import com.devirlab.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, String> {

    Optional<Category> findByCategoryName(String categoryName);

    /** All project types in Turkish alphabetical order. */
    default List<Category> findAllInTurkishOrder() {
        Collator turkish = Collator.getInstance(Locale.forLanguageTag("tr"));
        return findAll().stream()
                .sorted(Comparator.comparing(Category::getCategoryName, turkish))
                .toList();
    }
}
