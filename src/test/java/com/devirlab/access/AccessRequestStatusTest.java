package com.devirlab.access;

import com.devirlab.domain.AccessRequest;
import com.devirlab.domain.User;
import com.devirlab.domain.UserRole;
import com.devirlab.repository.UserRepository;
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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-23 acceptance criteria: requests are listed with their status; access opens for an approved project. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(AccessTestFixture.class)
class AccessRequestStatusTest {

    private static final String REQUESTS_PAGE = "/access-requests/incoming";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessRequestService accessRequestService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccessTestFixture data;

    private AccessRequest request;

    @BeforeEach
    void setUp() {
        data.create();
        request = accessRequestService.submit(data.verifiedStudent, data.approvalRequiredProject, null);
    }

    private String studentPage() throws Exception {
        return mockMvc.perform(get(REQUESTS_PAGE).with(user(data.verifiedStudent.getEmail())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    // ----- requests are listed with their status -----

    @Test
    void studentSeesOwnRequestsOnly() {
        User another = new User("Another Student", "another@stu.adu.edu.tr", UserRole.STUDENT);
        another.setPasswordHash("not-used-in-these-tests");
        another.setVerified(true);
        another = userRepository.save(another);
        AccessRequest othersRequest = accessRequestService.submit(another, data.approvalRequiredProject, null);

        assertThat(accessRequestService.sentRequests(data.verifiedStudent))
                .extracting(AccessRequest::getRequestId).containsExactly(request.getRequestId());
        assertThat(accessRequestService.sentRequests(another))
                .extracting(AccessRequest::getRequestId).containsExactly(othersRequest.getRequestId());
        assertThat(accessRequestService.sentRequests(null)).isEmpty();
    }

    @Test
    void pendingRequestIsListedAsWaiting() throws Exception {
        assertThat(studentPage())
                .contains("Gönderdiğin istekler", "Approval Required Project", "Beklemede")
                .doesNotContain("Onaylandı", "Reddedildi");
    }

    @Test
    void approvedRequestIsListedWithALinkToTheProject() throws Exception {
        accessRequestService.approve(data.owner, request.getRequestId());

        assertThat(studentPage())
                .contains("Onaylandı", "Projeyi aç", "proje=" + data.approvalRequiredProject.getProjectId())
                .doesNotContain("Beklemede");
    }

    @Test
    void rejectedRequestIsListedAndCanBeSentAgain() throws Exception {
        accessRequestService.reject(data.owner, request.getRequestId());

        assertThat(studentPage())
                .contains("Reddedildi", "Yeniden istek gönder",
                        "/projects/" + data.approvalRequiredProject.getProjectId() + "/access-request")
                .doesNotContain("Beklemede");
    }

    @Test
    void studentWithoutRequestsSeesAnEmptyList() throws Exception {
        mockMvc.perform(get(REQUESTS_PAGE).with(user(data.teamMember.getEmail())))
                .andExpect(content().string(containsString("Henüz erişim isteği göndermedin.")))
                .andExpect(content().string(not(containsString("Beklemede"))));
    }

    // ----- access opens for an approved project -----

    @Test
    void accessOpensOnlyAfterApproval() throws Exception {
        String summary = "Summary of Approval Required Project";

        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(data.verifiedStudent.getEmail())))
                .andExpect(content().string(not(containsString(summary))));

        accessRequestService.approve(data.owner, request.getRequestId());

        mockMvc.perform(get("/").param("koleksiyon", "kampus").with(user(data.verifiedStudent.getEmail())))
                .andExpect(content().string(containsString(summary)));
    }

    @Test
    void requestPageLeadsToTheStatusList() throws Exception {
        mockMvc.perform(get("/projects/" + data.approvalRequiredProject.getProjectId() + "/access-request")
                        .with(user(data.verifiedStudent.getEmail())))
                .andExpect(content().string(containsString(REQUESTS_PAGE + "#gonderdigim")));
    }
}
