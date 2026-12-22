package com.pgoogol.reels;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Tag("integration")
class ReelsApplicationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("aplikacja wstaje na prawdziwej bazie i zgłasza UP")
    void health_whenDatabaseIsAvailable_returnsUp() throws Exception {

        // when / then
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("actuator nie wystawia nic poza health i info")
    void actuator_whenEndpointIsNotExposed_returnsNotFound() throws Exception {

        // when / then
        mockMvc.perform(get("/actuator/env"))
            .andExpect(status().isNotFound());
    }
}
