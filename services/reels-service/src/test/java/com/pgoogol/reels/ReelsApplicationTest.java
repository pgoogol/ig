package com.pgoogol.reels;

import static com.pgoogol.reels.api.ApiRequests.authorized;
import static com.pgoogol.reels.api.ApiRequests.fromExtension;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.download.ytdlp.YtDlpVersion;
import com.pgoogol.reels.reel.WorkerPause;
import com.pgoogol.reels.reel.WorkerPauseRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class ReelsApplicationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private YtDlpVersion ytDlpVersion;

    @Autowired
    private WorkerPauseRepository workerPauseRepository;

    @Test
    @DisplayName("aplikacja wstaje na prawdziwej bazie i zgłasza UP bez tokenu")
    void health_whenEverythingWorks_returnsUp() throws Exception {

        // given
        when(ytDlpVersion.read()).thenReturn(Optional.of("2026.12.12"));

        // when / then
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"))
            .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    @DisplayName("z tokenem widać wersję yt-dlp i powód przerwy, a przerwa to nie awaria")
    void health_whenDownloadIsPaused_showsReasonToOwner() throws Exception {

        // given
        when(ytDlpVersion.read()).thenReturn(Optional.of("2026.12.12"));
        Instant until = Instant.now().plusSeconds(600);
        workerPauseRepository.save(new WorkerPause(WorkerStep.DOWNLOAD, until, "blokada"));

        // when / then
        mockMvc.perform(authorized(get("/actuator/health")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.components.download.status").value("UP"))
            .andExpect(jsonPath("$.components.download.details.ytDlp").value("2026.12.12"))
            .andExpect(jsonPath("$.components.download.details.pauseReason").value("blokada"));
    }

    @Test
    @DisplayName("token rozszerzenia widzi tylko, że serwis żyje")
    void health_whenTokenBelongsToExtension_hidesDetails() throws Exception {

        // given
        when(ytDlpVersion.read()).thenReturn(Optional.of("2026.12.12"));

        // when / then
        mockMvc.perform(fromExtension(get("/actuator/health")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    @DisplayName("bez yt-dlp serwis nie jest zdrowy")
    void health_whenYtDlpIsMissing_returnsDown() throws Exception {

        // given
        when(ytDlpVersion.read()).thenReturn(Optional.empty());

        // when / then
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.status").value("DOWN"));
    }

    @Test
    @DisplayName("actuator nie wystawia nic poza health i info, nawet z tokenem")
    void actuator_whenEndpointIsNotExposed_returnsNotFound() throws Exception {

        // when / then
        mockMvc.perform(authorized(get("/actuator/env")))
            .andExpect(status().isNotFound());
    }
}
