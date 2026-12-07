package com.devirlab.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Outside the dev profile the H2 console is off and normal CSRF and frame protection apply. */
@SpringBootTest(properties = "spring.h2.console.enabled=false")
@AutoConfigureMockMvc
class H2ConsoleExposureTests {

    @Autowired
    MockMvc mvc;

    @Test
    void consoleIsNotServedAndPagesCannotBeFramed() throws Exception {
        mvc.perform(get("/h2-console/")).andExpect(status().isNotFound());
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(header().string("X-Frame-Options", "DENY"));
    }

    @Test
    void consolePathHasNoCsrfException() throws Exception {
        mvc.perform(post("/h2-console/login.do")).andExpect(status().isForbidden());
    }
}
