package com.devirlab.access;

import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.RequestStatus;
import com.devirlab.repository.AccessRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-21 on the pages: the "Erişim iste" button and the request form. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(AccessTestFixture.class)
class AccessRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessRequestRepository accessRequestRepository;

    @Autowired
    private AccessTestFixture data;

    @BeforeEach
    void setUp() {
        data.create();
    }

    private String requestPage(String projectId) {
        return "/projects/" + projectId + "/access-request";
    }

    private List<AccessRequest> requestsOf(String projectId) {
        return accessRequestRepository.findAll().stream()
                .filter(r -> r.getProject().getProjectId().equals(projectId))
                .toList();
    }

    @Test
    void lockedCardOffersTheRequestButton() throws Exception {
        String id = data.approvalRequiredProject.getProjectId();

        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(data.verifiedStudent.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(requestPage(id))));
    }

    @Test
    void openCardsDoNotOfferTheRequestButton() throws Exception {
        String id = data.publicProject.getProjectId();

        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(data.verifiedStudent.getEmail())))
                .andExpect(content().string(not(containsString(requestPage(id)))));
    }

    @Test
    void visitorsAreSentToTheLoginPage() throws Exception {
        mockMvc.perform(get(requestPage(data.approvalRequiredProject.getProjectId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void studentSeesTheRequestForm() throws Exception {
        mockMvc.perform(get(requestPage(data.approvalRequiredProject.getProjectId()))
                        .with(user(data.verifiedStudent.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Approval Required Project")))
                .andExpect(content().string(containsString("name=\"requestMessage\"")))
                // the locked information stays hidden on the request page
                .andExpect(content().string(not(containsString("Summary of Approval Required Project"))));
    }

    @Test
    void signedInStudentSeesTheAccountMenuInsteadOfTheLoginLink() throws Exception {
        for (String page : List.of(requestPage(data.approvalRequiredProject.getProjectId()),
                "/access-requests/incoming")) {
            mockMvc.perform(get(page).with(user(data.verifiedStudent.getEmail())))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("account-menu")))
                    .andExpect(content().string(not(containsString("login-link"))));
        }
    }

    @Test
    void sendingTheFormSavesAPendingRequest() throws Exception {
        String id = data.approvalRequiredProject.getProjectId();

        mockMvc.perform(post(requestPage(id)).with(csrf()).with(user(data.verifiedStudent.getEmail()))
                        .param("requestMessage", "Bitirme projem için incelemek istiyorum."))
                .andExpect(redirectedUrl(requestPage(id)))
                .andExpect(flash().attributeExists("notice"));

        List<AccessRequest> requests = requestsOf(id);
        assertThat(requests).hasSize(1);
        assertThat(requests.get(0).getRequestStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(requests.get(0).getRequester()).isEqualTo(data.verifiedStudent);
        assertThat(requests.get(0).getRequestMessage()).isEqualTo("Bitirme projem için incelemek istiyorum.");
    }

    @Test
    void messageCanBeLeftEmpty() throws Exception {
        String id = data.approvalRequiredProject.getProjectId();

        mockMvc.perform(post(requestPage(id)).with(csrf()).with(user(data.verifiedStudent.getEmail()))
                        .param("requestMessage", ""))
                .andExpect(redirectedUrl(requestPage(id)));

        assertThat(requestsOf(id)).hasSize(1);
        assertThat(requestsOf(id).get(0).getRequestMessage()).isNull();
    }

    @Test
    void pendingRequestHidesTheFormAndASecondRequestIsRefused() throws Exception {
        String id = data.approvalRequiredProject.getProjectId();
        data.accessRequest(data.verifiedStudent, data.approvalRequiredProject, RequestStatus.PENDING);

        mockMvc.perform(get(requestPage(id)).with(user(data.verifiedStudent.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("beklemede")))
                .andExpect(content().string(not(containsString("name=\"requestMessage\""))));

        mockMvc.perform(post(requestPage(id)).with(csrf()).with(user(data.verifiedStudent.getEmail()))
                        .param("requestMessage", "Tekrar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("beklemede olan bir isteğin zaten var")));

        assertThat(requestsOf(id)).hasSize(1);
    }

    @Test
    void tooLongMessageIsRejectedOnTheForm() throws Exception {
        String id = data.approvalRequiredProject.getProjectId();

        mockMvc.perform(post(requestPage(id)).with(csrf()).with(user(data.verifiedStudent.getEmail()))
                        .param("requestMessage", "a".repeat(AccessRequestService.MAX_MESSAGE_LENGTH + 1)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("en fazla")));

        assertThat(requestsOf(id)).isEmpty();
    }

    @Test
    void publicProjectPageExplainsThatNoRequestIsNeeded() throws Exception {
        String id = data.publicProject.getProjectId();

        mockMvc.perform(get(requestPage(id)).with(user(data.verifiedStudent.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("erişim isteği gönderilemez")))
                .andExpect(content().string(not(containsString("name=\"requestMessage\""))));
    }

    @Test
    void hiddenAndUnknownProjectsAreNotFound() throws Exception {
        // ADU_TEAM_ONLY is hidden (NONE) from a student outside the team: the page must not reveal it
        mockMvc.perform(get(requestPage(data.aduTeamOnlyProject.getProjectId()))
                        .with(user(data.verifiedStudent.getEmail())))
                .andExpect(status().isNotFound());

        mockMvc.perform(get(requestPage("no-such-project")).with(user(data.verifiedStudent.getEmail())))
                .andExpect(status().isNotFound());
    }

    @Test
    void ownerCannotRequestOwnProject() throws Exception {
        String id = data.approvalRequiredProject.getProjectId();
        data.owner.setVerified(true);

        mockMvc.perform(post(requestPage(id)).with(csrf()).with(user(data.owner.getEmail()))
                        .param("requestMessage", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Kendi projen")));

        assertThat(requestsOf(id)).isEmpty();
    }
}
