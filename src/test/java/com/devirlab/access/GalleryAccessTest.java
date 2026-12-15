package com.devirlab.access;

import com.devirlab.domain.RequestStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-20 on the home gallery (TASK-23): every viewer sees each project only as far as the access rules allow. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(AccessTestFixture.class)
class GalleryAccessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessTestFixture data;

    @BeforeEach
    void setUp() {
        data.create();
    }

    @Test
    void visitorSeesPublicAndApprovalProjectsOnlyWithBasicInformation() throws Exception {
        mockMvc.perform(get("/").param("misafir", "").param("koleksiyon", "kampus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Public Project")))
                .andExpect(content().string(containsString("Approval Required Project")))
                .andExpect(content().string(not(containsString("ADU Team Only Project"))))
                .andExpect(content().string(not(containsString("Summary of Public Project"))))
                .andExpect(content().string(not(containsString("Summary of Approval Required Project"))));
    }

    @Test
    void verifiedStudentOutsideTheTeamDoesNotSeeTeamOnlyProjects() throws Exception {
        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(data.verifiedStudent.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Summary of Public Project")))
                .andExpect(content().string(not(containsString("ADU Team Only Project"))))
                .andExpect(content().string(containsString("Approval Required Project")))
                .andExpect(content().string(not(containsString("Summary of Approval Required Project"))));
    }

    @Test
    void teamMemberSeesTheTeamsProjectsInFullWithoutARequest() throws Exception {
        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(data.teamMember.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Summary of ADU Team Only Project")))
                .andExpect(content().string(containsString("Summary of Approval Required Project")));
    }

    @Test
    void approvedAccessRequestOpensTheCard() throws Exception {
        data.accessRequest(data.verifiedStudent, data.approvalRequiredProject, RequestStatus.APPROVED);

        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(data.verifiedStudent.getEmail())))
                .andExpect(content().string(containsString("Summary of Approval Required Project")));
    }

    @Test
    void ownerSeesOwnProjectsInFull() throws Exception {
        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(data.owner.getEmail())))
                .andExpect(content().string(containsString("Summary of Public Project")))
                .andExpect(content().string(containsString("Summary of ADU Team Only Project")))
                .andExpect(content().string(containsString("Summary of Approval Required Project")));
    }
}
