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

/** US-22 on the pages: the owner's "Erişim istekleri" page with "Onayla" and "Reddet". */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(AccessTestFixture.class)
class AccessRequestReviewControllerTest {

    private static final String INCOMING = "/access-requests/incoming";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessRequestService accessRequestService;

    @Autowired
    private AccessRequestRepository accessRequestRepository;

    @Autowired
    private AccessTestFixture data;

    private AccessRequest request;

    @BeforeEach
    void setUp() {
        data.create();
        request = accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, "Bitirme projem için inceleyebilir miyim?");
    }

    private RequestStatus statusOfRequest() {
        return accessRequestRepository.findById(request.getRequestId()).orElseThrow().getRequestStatus();
    }

    @Test
    void visitorsAreSentToTheLoginPage() throws Exception {
        mockMvc.perform(get(INCOMING))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void sideMenuLeadsStudentsToTheRequestsPage() throws Exception {
        mockMvc.perform(get("/").with(user(data.owner.getEmail())))
                .andExpect(content().string(containsString("href=\"" + INCOMING + "\"")));
    }

    @Test
    void requestsPageShowsTheSignedInMenuAndMarksItsLink() throws Exception {
        mockMvc.perform(get(INCOMING).with(user(data.owner.getEmail())))
                .andExpect(content().string(containsString("href=\"/my-projects\"")))
                .andExpect(content().string(containsString("href=\"" + INCOMING + "\"")))
                .andExpect(content().string(containsString("data-page=\"requests\"")));
    }

    @Test
    void ownerSeesTheIncomingRequest() throws Exception {
        mockMvc.perform(get(INCOMING).with(user(data.owner.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Approval Required Project")))
                .andExpect(content().string(containsString("Verified Student")))
                .andExpect(content().string(containsString("Bitirme projem için inceleyebilir miyim?")))
                .andExpect(content().string(containsString("/access-requests/" + request.getRequestId() + "/approve")))
                .andExpect(content().string(containsString("/access-requests/" + request.getRequestId() + "/reject")));
    }

    @Test
    void otherUsersDoNotSeeTheOwnersRequests() throws Exception {
        mockMvc.perform(get(INCOMING).with(user(data.verifiedStudent.getEmail())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Yanıt bekleyen erişim isteği yok.")))
                .andExpect(content().string(not(containsString(request.getRequestId()))));
    }

    @Test
    void ownerApprovesTheRequest() throws Exception {
        mockMvc.perform(post("/access-requests/" + request.getRequestId() + "/approve")
                        .with(csrf()).with(user(data.owner.getEmail())))
                .andExpect(redirectedUrl(INCOMING))
                .andExpect(flash().attributeExists("notice"));

        assertThat(statusOfRequest()).isEqualTo(RequestStatus.APPROVED);
    }

    @Test
    void ownerRejectsTheRequest() throws Exception {
        mockMvc.perform(post("/access-requests/" + request.getRequestId() + "/reject")
                        .with(csrf()).with(user(data.owner.getEmail())))
                .andExpect(redirectedUrl(INCOMING))
                .andExpect(flash().attributeExists("notice"));

        assertThat(statusOfRequest()).isEqualTo(RequestStatus.REJECTED);
    }

    @Test
    void approvedProjectOpensOnTheHomePageForTheRequester() throws Exception {
        mockMvc.perform(post("/access-requests/" + request.getRequestId() + "/approve")
                .with(csrf()).with(user(data.owner.getEmail())));

        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(data.verifiedStudent.getEmail())))
                .andExpect(content().string(containsString("Summary of Approval Required Project")));
    }

    @Test
    void someoneElseCannotApprove() throws Exception {
        mockMvc.perform(post("/access-requests/" + request.getRequestId() + "/approve")
                        .with(csrf()).with(user(data.verifiedStudent.getEmail())))
                .andExpect(redirectedUrl(INCOMING))
                .andExpect(flash().attribute("error", "Bu isteği yalnızca proje sahibi değerlendirebilir."));

        assertThat(statusOfRequest()).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    void evaluatedRequestLeavesThePage() throws Exception {
        mockMvc.perform(post("/access-requests/" + request.getRequestId() + "/reject")
                .with(csrf()).with(user(data.owner.getEmail())));

        mockMvc.perform(get(INCOMING).with(user(data.owner.getEmail())))
                .andExpect(content().string(containsString("Yanıt bekleyen erişim isteği yok.")));
    }
}
