package com.devirlab.access;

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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * US-21 lets academic advisors request access too (US-12), so they also follow their requests (US-23):
 * the side menu shows them "Erişim istekleri", and the page lists their sent requests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(AccessTestFixture.class)
class AdvisorAccessRequestStatusTest {

    private static final String REQUESTS_PAGE = "/access-requests/incoming";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessRequestService accessRequestService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccessTestFixture data;

    private User advisor;

    @BeforeEach
    void setUp() {
        data.create();
        User created = new User("Request Advisor", "request.advisor@adu.edu.tr", UserRole.ACADEMIC_ADVISOR);
        created.setPasswordHash("not-used-in-these-tests");
        created.setVerified(true);
        advisor = userRepository.save(created);
    }

    private String page(String url, User viewer) throws Exception {
        return mockMvc.perform(get(url).with(user(viewer.getEmail())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void advisorSeesTheRequestsLinkInTheSideMenu() throws Exception {
        assertThat(page("/", advisor)).contains("href=\"" + REQUESTS_PAGE + "\"");
    }

    @Test
    void advisorFollowsTheStatusOfSentRequests() throws Exception {
        accessRequestService.submit(advisor, data.approvalRequiredProject, null);

        assertThat(page(REQUESTS_PAGE, advisor))
                .contains("Gönderdiğin istekler", "Approval Required Project", "Beklemede")
                // advisors own no projects, so the incoming section is not shown to them
                .doesNotContain("Projelerine gelen istekler");
    }

    @Test
    void studentsStillSeeBothSections() throws Exception {
        assertThat(page(REQUESTS_PAGE, data.owner))
                .contains("Projelerine gelen istekler", "Gönderdiğin istekler");
    }
}
