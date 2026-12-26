package com.devirlab.project;

import com.devirlab.domain.Project;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.domain.VisibilityLevel;
import com.devirlab.repository.AcademicUnitRepository;
import com.devirlab.repository.CategoryRepository;
import com.devirlab.repository.ProjectRepository;
import com.devirlab.repository.UserRepository;
import com.devirlab.support.TestClock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.util.FileSystemUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** US-08 (TASK-10): optional cover image upload and the default image. */
@SpringBootTest
@AutoConfigureMockMvc
class CoverImageTests {
    @Autowired MockMvc mvc;
    @Autowired ProjectRepository projects;
    @Autowired UserRepository users;
    @Autowired AcademicUnitRepository units;
    @Autowired CategoryRepository categories;
    @Value("${devirlab.covers.directory}") Path directory;

    private User owner;

    @BeforeEach
    void setUp() throws Exception {
        clean();
        owner = addUser("student@adu.edu.tr");
    }

    @AfterEach
    void clean() throws Exception {
        projects.deleteAll();
        users.deleteAll();
        FileSystemUtils.deleteRecursively(directory);
    }

    private User addUser(String email) {
        User account = new User("Test user", email, UserRole.STUDENT);
        account.setPasswordHash("unused-by-mock-session");
        return users.save(account);
    }

    private static byte[] image(String format) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB), format, output);
        return output.toByteArray();
    }

    private static MockMultipartFile file(byte[] content) {
        return new MockMultipartFile("cover", "kapak.png", "image/png", content);
    }

    private MockMultipartHttpServletRequestBuilder form(String path, User actor, MockMultipartFile cover) {
        MockMultipartHttpServletRequestBuilder request = multipart(path);
        if (cover != null) request.file(cover);
        request.with(user(actor.getEmail())).with(csrf())
                .param("title", "Sensor network").param("summary", "A campus sensor study")
                .param("purpose", "Measure energy use").param("startDate", "2026-11-27")
                .param("unitId", units.findByUnitName("Mühendislik Fakültesi").orElseThrow().getUnitId())
                .param("categoryId", categories.findByCategoryName("Bitirme Projesi").orElseThrow().getCategoryId());
        return request;
    }

    private Project create(MockMultipartFile cover) throws Exception {
        mvc.perform(form("/my-projects", owner, cover)).andExpect(redirectedUrl("/my-projects"));
        return projects.findAll().get(0);
    }

    private Project reload(Project project) {
        return projects.findById(project.getProjectId()).orElseThrow();
    }

    private static String path(Project project) {
        return "/my-projects/" + project.getProjectId();
    }

    private long storedFiles() throws Exception {
        if (!Files.exists(directory)) return 0;
        try (var files = Files.list(directory)) {
            return files.count();
        }
    }

    @Test
    void uploadedCoverIsShownInTheGalleryAndOnTheForm() throws Exception {
        byte[] png = image("png");
        Project project = create(file(png));
        String url = project.getCoverImageUrl();
        assertThat(url).matches("/covers/[0-9a-f-]{36}\\.png");
        mvc.perform(get("/").param("koleksiyon", "kampus").with(user(owner.getEmail())))
                .andExpect(content().string(containsString("src=\"" + url + "\"")))
                .andExpect(content().string(not(containsString("class=\"default-cover\""))));
        mvc.perform(get(path(project) + "/edit").with(user(owner.getEmail())))
                .andExpect(content().string(containsString("src=\"" + url + "\"")))
                .andExpect(content().string(containsString("name=\"removeCover\"")));
        mvc.perform(get(url).with(user(owner.getEmail())))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(png));
    }

    @Test
    void projectWithoutACoverShowsTheDefaultImage() throws Exception {
        // Browsers send an empty file when nothing was selected.
        Project project = create(file(new byte[0]));
        assertThat(project.getCoverImageUrl()).isNull();
        assertThat(storedFiles()).isZero();
        mvc.perform(get("/").param("koleksiyon", "kampus").with(user(owner.getEmail())))
                .andExpect(content().string(containsString("class=\"default-cover\"")));
        mvc.perform(get(path(project) + "/edit").with(user(owner.getEmail())))
                .andExpect(content().string(containsString("class=\"default-cover\"")))
                .andExpect(content().string(not(containsString("name=\"removeCover\""))));
    }

    @Test
    void typeIsTakenFromTheContentNotFromTheFileName() throws Exception {
        assertThat(create(file(image("jpg"))).getCoverImageUrl()).endsWith(".jpg");
    }

    @Test
    void newCoverReplacesTheOldFile() throws Exception {
        Project project = create(file(image("png")));
        TestClock.waitForNextTick();
        mvc.perform(form(path(project), owner, file(image("jpg"))))
                .andExpect(flash().attribute("notice", "Değişiklikler kaydedildi."));
        Project updated = reload(project);
        assertThat(updated.getCoverImageUrl()).isNotEqualTo(project.getCoverImageUrl()).endsWith(".jpg");
        assertThat(updated.getUpdatedDate()).isAfter(project.getUpdatedDate());
        assertThat(storedFiles()).isEqualTo(1);
    }

    @Test
    void savingWithoutANewFileKeepsTheCover() throws Exception {
        Project project = create(file(image("png")));
        mvc.perform(form(path(project), owner, file(new byte[0])))
                .andExpect(flash().attribute("notice", "Herhangi bir değişiklik yapılmadı."));
        assertThat(reload(project).getCoverImageUrl()).isEqualTo(project.getCoverImageUrl());
        assertThat(storedFiles()).isEqualTo(1);
    }

    @Test
    void ownerCanRemoveTheCover() throws Exception {
        Project project = create(file(image("png")));
        mvc.perform(form(path(project), owner, null).param("removeCover", "true"))
                .andExpect(redirectedUrl("/my-projects"));
        assertThat(reload(project).getCoverImageUrl()).isNull();
        assertThat(storedFiles()).isZero();
        mvc.perform(get(project.getCoverImageUrl()).with(user(owner.getEmail()))).andExpect(status().isNotFound());
    }

    @Test
    void otherFilesAndTooLargeFilesAreRejectedAndTheCoverStays() throws Exception {
        Project project = create(file(image("png")));
        byte[] tooLarge = java.util.Arrays.copyOf(image("png"), (int) CoverImageStorage.MAX_BYTES + 1);
        for (byte[] content : new byte[][]{"<script>alert(1)</script>".getBytes(), image("gif"), tooLarge}) {
            mvc.perform(form(path(project), owner, file(content)))
                    .andExpect(status().isOk()).andExpect(view().name("projects/form"))
                    .andExpect(model().attributeHasFieldErrors("form", "cover"));
        }
        assertThat(reload(project).getCoverImageUrl()).isEqualTo(project.getCoverImageUrl());
        assertThat(storedFiles()).isEqualTo(1);
    }

    @Test
    void anotherErrorOnTheFormAsksForTheFileAgain() throws Exception {
        mvc.perform(form("/my-projects", owner, file(image("png"))).param("endDate", "2020-01-01"))
                .andExpect(model().attributeHasFieldErrors("form", "endDate"))
                .andExpect(content().string(containsString("Lütfen yeniden seç.")));
        assertThat(storedFiles()).isZero();
    }

    @Test
    void malformedDateOnAProjectWithACoverIsAFormError() throws Exception {
        Project project = create(file(image("png")));
        mvc.perform(form(path(project), owner, file(image("jpg"))).param("endDate", "not-a-date"))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form", "endDate"))
                .andExpect(content().string(containsString("name=\"removeCover\"")));
        assertThat(reload(project).getCoverImageUrl()).isEqualTo(project.getCoverImageUrl());
    }

    @Test
    void onlyTheOwnerCanChangeTheCover() throws Exception {
        Project project = create(file(image("png")));
        User other = addUser("other@adu.edu.tr");
        mvc.perform(form(path(project), other, file(image("jpg")))).andExpect(status().isNotFound());
        assertThat(reload(project).getCoverImageUrl()).isEqualTo(project.getCoverImageUrl());
    }

    @Test
    void coverFollowsTheVisibilityOfTheProject() throws Exception {
        Project project = create(file(image("png")));
        User other = addUser("other@adu.edu.tr");
        // PUBLIC: visitors see the card, so they see its cover too.
        mvc.perform(get(project.getCoverImageUrl())).andExpect(status().isOk());
        project.getVisibilitySetting().setVisibilityLevel(VisibilityLevel.ADU_TEAM_ONLY);
        projects.save(project);
        mvc.perform(get(project.getCoverImageUrl())).andExpect(status().isNotFound());
        mvc.perform(get(project.getCoverImageUrl()).with(user(other.getEmail()))).andExpect(status().isNotFound());
        mvc.perform(get(project.getCoverImageUrl()).with(user(owner.getEmail()))).andExpect(status().isOk());
    }

    @Test
    void unknownCoverIsNotFound() throws Exception {
        mvc.perform(get("/covers/00000000-0000-0000-0000-000000000000.png")).andExpect(status().isNotFound());
    }
}
