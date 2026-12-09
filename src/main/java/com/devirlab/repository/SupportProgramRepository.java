package com.devirlab.repository;

import com.devirlab.domain.SupportProgram;
import org.springframework.data.jpa.repository.JpaRepository;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface SupportProgramRepository extends JpaRepository<SupportProgram, String> {

    String OTHER = "Diğer";

    Optional<SupportProgram> findByProgramName(String programName);

    /** All programs in Turkish alphabetical order, with "Diğer" last. */
    default List<SupportProgram> findAllInTurkishOrder() {
        Collator turkish = Collator.getInstance(Locale.forLanguageTag("tr"));
        return findAll().stream()
                .sorted(Comparator.comparing((SupportProgram program) -> OTHER.equals(program.getProgramName()))
                        .thenComparing(SupportProgram::getProgramName, turkish))
                .toList();
    }
}
