package com.devirlab.project;

import com.devirlab.domain.AcademicUnit;
import com.devirlab.domain.Category;
import com.devirlab.domain.Project;
import com.devirlab.domain.Team;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.TeamRepository;
import com.devirlab.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ConcurrentModel;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** US-06, 07, 08, 09, 10, 11 and 12 without a database: the repositories and the file storage are test doubles. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // setUp describes a complete, valid form for every test
class ProjectControllerUnitTest {

    private static final LocalDate START = LocalDate.of(2026, 10, 1);
    private static final String LIST = "redirect:/my-projects";
    private static final String FORM = "projects/form";

    @Mock ProjectRepository projects;
    @Mock AcademicUnitRepository units;
    @Mock CategoryRepository categories;
    @Mock UserRepository users;
    @Mock TeamRepository teams;
    @Mock CoverImageStorage covers;
    @InjectMocks ProjectController controller;

    private final Principal principal = () -> "owner@stu.adu.edu.tr";
    private final User owner = user("owner", UserRole.STUDENT);
    private final User advisor = user("advisor", UserRole.ACADEMIC_ADVISOR);
    private final AcademicUnit unit = new AcademicUnit("Mühendislik Fakültesi");
    private final Category category = new Category("Bitirme Projesi");
    private final Team team = new Team("Robotik", owner);
    private final RedirectAttributesModelMap redirect = new RedirectAttributesModelMap();
    private BeanPropertyBindingResult errors;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(unit, "unitId", "unit");
        ReflectionTestUtils.setField(category, "categoryId", "category");
        ReflectionTestUtils.setField(team, "teamId", "team");
        when(users.findByEmailIgnoreCase("owner@stu.adu.edu.tr")).thenReturn(Optional.of(owner));
        when(users.findSelectableAdvisors()).thenReturn(List.of(advisor));
        when(units.findById("unit")).thenReturn(Optional.of(unit));
        when(categories.findById("category")).thenReturn(Optional.of(category));
        when(teams.findByMembersContainingOrderByTeamNameAsc(owner)).thenReturn(List.of(team));
        when(covers.problem(any())).thenReturn(Optional.empty());
    }

    private static User user(String id, UserRole role) {
        User user = new User("Test " + id, id + "@stu.adu.edu.tr", role);
        ReflectionTestUtils.setField(user, "userId", id);
        return user;
    }

    private static ProjectForm form(LocalDate end, String unitId, String categoryId, String keywords,
                                    String teamId, String advisorId, MultipartFile cover, boolean removeCover) {
        return new ProjectForm("  Sensör ağı ", "Özet", "Amaç", START, end, unitId, categoryId, keywords,
                List.of(SupportProgram.BAP), teamId, advisorId, cover, removeCover);
    }

    private static ProjectForm form() {
        return form(null, "unit", "category", "IoT, enerji", "", "", null, false);
    }

    private String create(ProjectForm form) {
        errors = new BeanPropertyBindingResult(form, "form");
        return controller.create(form, errors, principal, new ConcurrentModel(), redirect);
    }

    private String update(ProjectForm form) {
        errors = new BeanPropertyBindingResult(form, "form");
        return controller.update("p1", form, errors, principal, new ConcurrentModel(), redirect);
    }

    private Project created() {
        ArgumentCaptor<Project> saved = ArgumentCaptor.forClass(Project.class);
        verify(projects).save(saved.capture());
        return saved.getValue();
    }

    /** A stored project with the same values as {@link #form()}. */
    private Project stored() {
        Project project = new Project();
        ReflectionTestUtils.setField(project, "projectId", "p1");
        project.setOwner(owner);
        project.setTitle("Sensör ağı");
        project.setSummary("Özet");
        project.setPurpose("Amaç");
        project.setStartDate(START);
        project.setAcademicUnit(unit);
        project.setCategory(category);
        project.getKeywords().addAll(List.of("IoT", "enerji"));
        project.getSupportPrograms().add(SupportProgram.BAP);
        when(projects.findByProjectIdAndOwner("p1", owner)).thenReturn(Optional.of(project));
        return project;
    }

    private void assertRefused(String view, String field) {
        assertThat(view).isEqualTo(FORM);
        assertThat(errors.getFieldErrors()).extracting(error -> error.getField()).containsExactly(field);
        verify(projects, never()).save(any());
    }

    // ----- US-06, US-09, US-10: create -----

    @Test
    void createSavesTheProjectOfTheSignedInStudent() {
        assertThat(create(form())).isEqualTo(LIST);

        Project project = created();
        assertThat(project.getOwner()).isSameAs(owner);
        assertThat(project.getTitle()).isEqualTo("Sensör ağı");
        assertThat(project.getYear()).isEqualTo(2026);
        assertThat(project.getAcademicUnit()).isSameAs(unit);
        assertThat(project.getCategory()).isSameAs(category);
        assertThat(project.getKeywords()).containsExactly("IoT", "enerji");
        assertThat(project.getSupportPrograms()).containsExactly(SupportProgram.BAP);
        assertThat(project.getTeam()).isNull();
        assertThat(project.getAdvisor()).isNull();
        assertThat(redirect.getFlashAttributes().get("notice")).isEqualTo("Proje oluşturuldu.");
    }

    @Test
    void advisorsAndVisitorsCannotCreate() {
        when(users.findByEmailIgnoreCase("owner@stu.adu.edu.tr")).thenReturn(Optional.of(advisor));
        assertThatThrownBy(() -> create(form())).isInstanceOf(ResponseStatusException.class).hasMessageContaining("403");
        assertThatThrownBy(() -> controller.createForm(null, new ConcurrentModel()))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("401");
        verify(projects, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"2026-09-30, false", "2026-10-01, true", "2026-10-02, true"})
    void endDateCannotBeBeforeTheStartDate(LocalDate end, boolean valid) {
        String view = create(form(end, "unit", "category", "", "", "", null, false));
        if (valid) {
            assertThat(created().getEndDate()).isEqualTo(end);
        } else {
            assertRefused(view, "endDate");
        }
    }

    @Test
    void unknownFacultyIsRefused() {
        assertRefused(create(form(null, "missing", "category", "", "", "", null, false)), "unitId");
    }

    @Test
    void unknownProjectTypeIsRefused() {
        assertRefused(create(form(null, "unit", "missing", "", "", "", null, false)), "categoryId");
    }

    @ParameterizedTest
    @CsvSource({"254, true", "255, true", "256, false"})
    void keywordLengthLimit(int length, boolean valid) {
        String keyword = "k".repeat(length);
        String view = create(form(null, "unit", "category", "IoT, " + keyword, "", "", null, false));
        if (valid) {
            assertThat(created().getKeywords()).containsExactly("IoT", keyword);
        } else {
            assertRefused(view, "keywords");
        }
    }

    // ----- US-11: team -----

    @Test
    void ownTeamIsLinkedAndAnotherTeamIsRefused() {
        assertRefused(create(form(null, "unit", "category", "", "foreign", "", null, false)), "teamId");
        create(form(null, "unit", "category", "", "team", "", null, false));
        assertThat(created().getTeam()).isSameAs(team);
    }

    @Test
    void linkedTeamStaysSelectableAfterTheOwnerLeftIt() {
        Project project = stored();
        project.setTeam(team);
        when(teams.findByMembersContainingOrderByTeamNameAsc(owner)).thenReturn(List.of());

        assertThat(update(form(null, "unit", "category", "IoT", "team", "", null, false))).isEqualTo(LIST);
        assertThat(project.getTeam()).isSameAs(team);
    }

    // ----- US-12: advisor -----

    @Test
    void selectableAdvisorIsAssignedAndOthersAreRefused() {
        assertRefused(create(form(null, "unit", "category", "", "", "owner", null, false)), "advisorId");
        create(form(null, "unit", "category", "", "", "advisor", null, false));
        assertThat(created().getAdvisor()).isSameAs(advisor);
    }

    // ----- US-07: edit -----

    @Test
    void someoneElsesProjectIsNotFound() {
        when(projects.findByProjectIdAndOwner("p1", owner)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> controller.editForm("p1", principal, new ConcurrentModel()))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        assertThatThrownBy(() -> update(form()))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
        verify(projects, never()).save(any());
    }

    @Test
    void editRefreshesTheUpdatedDate() {
        Project project = stored();
        assertThat(project.getUpdatedDate()).isNull();
        assertThat(update(form(null, "unit", "category", "IoT", "", "", null, false))).isEqualTo(LIST);
        assertThat(project.getKeywords()).containsExactly("IoT");
        assertThat(project.getUpdatedDate()).isNotNull();
        verify(projects).save(project);
    }

    @Test
    void savingTheSameValuesWritesNothing() {
        Project project = stored();
        assertThat(update(form())).isEqualTo(LIST);
        assertThat(project.getUpdatedDate()).isNull();
        assertThat(redirect.getFlashAttributes().get("notice")).isEqualTo("Herhangi bir değişiklik yapılmadı.");
        verify(projects, never()).save(any());
    }

    /** Projects saved before line breaks were normalized still have CR LF in the database. */
    @Test
    void anOldLineBreakIsNotAChange() {
        Project project = stored();
        project.setSummary("Bir\r\niki");
        ProjectForm same = new ProjectForm("Sensör ağı", "Bir\r\niki", "Amaç", START, null, "unit", "category",
                "IoT, enerji", List.of(SupportProgram.BAP), "", "", null, false);
        update(same);
        verify(projects, never()).save(any());
    }

    // ----- US-08: cover image -----

    @Test
    void newCoverReplacesTheOldOne() {
        Project project = stored();
        project.setCoverImageUrl("/covers/old.png");
        MultipartFile cover = new MockMultipartFile("cover", new byte[]{1});
        when(covers.store(cover)).thenReturn("/covers/new.png");

        update(form(null, "unit", "category", "IoT, enerji", "", "", cover, false));

        assertThat(project.getCoverImageUrl()).isEqualTo("/covers/new.png");
        verify(covers).deleteAfterCommit("/covers/old.png");
    }

    @Test
    void refusedCoverIsNotStored() {
        MultipartFile cover = new MockMultipartFile("cover", new byte[]{1});
        when(covers.problem(cover)).thenReturn(Optional.of("Görsel en fazla 5 MB olabilir."));
        assertRefused(create(form(null, "unit", "category", "", "", "", cover, false)), "cover");
        verify(covers, never()).store(any());
    }

    @Test
    void coverIsOptionalAndCanBeRemoved() {
        Project project = stored();
        project.setCoverImageUrl("/covers/old.png");
        update(form(null, "unit", "category", "IoT, enerji", "", "", null, true));
        assertThat(project.getCoverImageUrl()).isNull();
        verify(covers, never()).store(any());
        verify(covers).deleteAfterCommit("/covers/old.png");
    }
}
