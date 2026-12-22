package com.pgoogol.reels;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class ReelsApplicationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("aplikacja wstaje na prawdziwej bazie i zgłasza UP bez tokenu")
    void health_whenDatabaseIsAvailable_returnsUp() throws Exception {

        // when / then
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    @DisplayName("actuator nie wystawia nic poza health i info, nawet z tokenem")
    void actuator_whenEndpointIsNotExposed_returnsNotFound() throws Exception {

        // when / then
        mockMvc.perform(get("/actuator/env")
                .header(HttpHeaders.AUTHORIZATION, IntegrationTest.BEARER))
            .andExpect(status().isNotFound());
    }
}
