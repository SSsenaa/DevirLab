package com.devirlab.repository;

import com.devirlab.domain.AcademicUnit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface AcademicUnitRepository extends JpaRepository<AcademicUnit, String> {

    Optional<AcademicUnit> findByUnitName(String unitName);

    /** All academic units in Turkish alphabetical order (Ç, İ, Ö, Ş, Ü in their Turkish places). */
    default List<AcademicUnit> findAllInTurkishOrder() {
        Collator turkish = Collator.getInstance(Locale.forLanguageTag("tr"));
        return findAll().stream()
                .sorted(Comparator.comparing(AcademicUnit::getUnitName, turkish))
                .toList();
    }
}
