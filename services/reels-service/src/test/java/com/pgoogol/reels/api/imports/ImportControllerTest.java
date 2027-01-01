package com.pgoogol.reels.api.imports;

import static com.pgoogol.reels.api.ApiRequests.authorized;
import static com.pgoogol.reels.api.ApiRequests.fromExtension;
import static com.pgoogol.reels.api.ApiRequests.withJson;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pgoogol.reels.config.SecurityConfig;
import com.pgoogol.reels.ingest.ReelImportService;
import com.pgoogol.reels.ingest.SavedReel;
import com.pgoogol.reels.security.ApiSecurityProperties;
import com.pgoogol.reels.security.WebLoginProperties;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ImportController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@Import(SecurityConfig.class)
@EnableConfigurationProperties({ApiSecurityProperties.class, WebLoginProperties.class})
class ImportControllerTest {

    private static final String IMPORTS = "/reels/api/v1/imports";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReelImportService reelImportService;

    @Test
    @DisplayName("odpowiedź podaje, ile rolek przybyło, a ile pominięto")
    void importReels_whenSomeAreKnown_countsBoth() throws Exception {

        // given
        SavedReel fresh = new SavedReel("https://www.instagram.com/reel/AAAAAAAAAAA/", "Na lato");
        SavedReel known = new SavedReel("https://www.instagram.com/reel/BBBBBBBBBBB/", null);
        when(reelImportService.importAll(List.of(fresh, known), false)).thenReturn(1);
        String body = """
            {"reels": [
              {"url": "https://www.instagram.com/reel/AAAAAAAAAAA/", "collection": "Na lato"},
              {"url": "https://www.instagram.com/reel/BBBBBBBBBBB/"}]}""";

        // when / then
        mockMvc.perform(authorized(withJson(post(IMPORTS), body)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.added").value(1))
            .andExpect(jsonPath("$.skipped").value(1));
    }

    @Test
    @DisplayName("rozszerzenie może zapytać, ile rolek jest nowych, bez ich dodawania")
    void importReels_whenExtensionOnlyCounts_passesDryRun() throws Exception {

        // given
        SavedReel reel = new SavedReel("https://www.instagram.com/p/AAAAAAAAAAA/", null);
        when(reelImportService.importAll(List.of(reel), true)).thenReturn(1);
        String body = """
            {"reels": [{"url": "https://www.instagram.com/p/AAAAAAAAAAA/"}]}""";

        // when / then
        mockMvc.perform(fromExtension(withJson(post(IMPORTS).param("dryRun", "true"), body)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.added").value(1));
    }

    @ParameterizedTest
    @DisplayName("niepoprawna treść żądania daje 400")
    @MethodSource("invalidBodies")
    void importReels_whenBodyIsInvalid_returnsBadRequest(String body) throws Exception {

        // when / then
        mockMvc.perform(authorized(withJson(post(IMPORTS), body)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
        verifyNoInteractions(reelImportService);
    }

    private static Stream<String> invalidBodies() {

        String tooMany = "{\"url\": \"x\"},".repeat(10_000) + "{\"url\": \"x\"}";
        String longName = "a".repeat(201);
        return Stream.of("{}", list(""), list("null"), list("{}"), list(tooMany),
            list("{\"url\": \"x\", \"collection\": \"" + longName + "\"}"));
    }

    private static String list(String reels) {

        return "{\"reels\": [%s]}".formatted(reels);
    }
}
