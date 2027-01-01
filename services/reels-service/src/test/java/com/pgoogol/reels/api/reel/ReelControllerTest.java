package com.pgoogol.reels.api.reel;

import static com.pgoogol.reels.api.ApiRequests.authorized;
import static com.pgoogol.reels.api.ApiRequests.fromExtension;
import static com.pgoogol.reels.api.ApiRequests.withJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pgoogol.reels.config.SecurityConfig;
import com.pgoogol.reels.ingest.LinkSubmissionService;
import com.pgoogol.reels.reel.ReelQueryService;
import com.pgoogol.reels.security.ApiSecurityProperties;
import com.pgoogol.reels.security.WebLoginProperties;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;

/** Token, walidacja i format błędów. Do serwisów nic tu nie dociera, więc baza jest zbędna. */
@WebMvcTest(controllers = ReelController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@Import({SecurityConfig.class, ReelApiMapperImpl.class})
@EnableConfigurationProperties({ApiSecurityProperties.class, WebLoginProperties.class})
@ExtendWith(OutputCaptureExtension.class)
class ReelControllerTest {

    private static final String REELS = "/reels/api/v1/reels";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LinkSubmissionService linkSubmissionService;

    @MockitoBean
    private ReelQueryService reelQueryService;

    @ParameterizedTest
    @DisplayName("niepoprawna treść żądania daje 400")
    @ValueSource(strings = {
        "{\"urls\": []}",
        "{}",
        "{\"urls\": [null]}",
        "{\"urls\": [\"x\"], \"source\": \"TELEGRAM\"}",
        "{\"urls\": ",
        ""
    })
    void submit_whenBodyIsInvalid_returnsBadRequest(String body) throws Exception {

        // when / then
        mockMvc.perform(authorized(withJson(post(REELS), body)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
        verifyNoInteractions(linkSubmissionService);
    }

    @Test
    @DisplayName("bez tokenu nic nie da się przeczytać")
    void list_whenTokenIsMissing_returnsUnauthorized() throws Exception {

        // when / then
        mockMvc.perform(get(REELS))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"))
            .andExpect(jsonPath("$.traceId", notNullValue()));
        verifyNoInteractions(reelQueryService);
    }

    @Test
    @DisplayName("bez tokenu nic nie trafia do kolejki")
    void submit_whenTokenIsMissing_returnsForbidden() throws Exception {

        // given
        String body = """
            {"urls": ["https://www.instagram.com/reel/DehZj9wggt0/"]}""";

        // when / then
        mockMvc.perform(withJson(post(REELS), body))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"))
            .andExpect(jsonPath("$.message", containsString("nagłówek Authorization")));
        verifyNoInteractions(linkSubmissionService);
    }

    @ParameterizedTest
    @DisplayName("zły token albo zły schemat daje 401")
    @ValueSource(strings = {
        "Bearer zly-token",
        "Bearer ",
        "Basic dGVzdDp0ZXN0",
        "test-token-test-token-test-token"
    })
    void list_whenTokenIsWrong_returnsUnauthorized(String authorization) throws Exception {

        // when / then
        mockMvc.perform(get(REELS).header(HttpHeaders.AUTHORIZATION, authorization))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(reelQueryService);
    }

    @Test
    @DisplayName("rozszerzenie dodaje rolki swoim tokenem")
    void submit_whenTokenBelongsToExtension_isAllowed() throws Exception {

        // given
        String body = """
            {"urls": ["https://www.instagram.com/p/DehZj9wggt0/"], "source": "CHROME_EXT"}""";

        // when / then
        mockMvc.perform(fromExtension(withJson(post(REELS), body)))
            .andExpect(status().isOk());
    }

    @ParameterizedTest
    @DisplayName("token rozszerzenia nie czyta rolek, notatek ani filmów")
    @ValueSource(strings = {"", "/some-reel", "/some-reel/markdown", "/some-reel/video"})
    void anyRead_whenTokenBelongsToExtension_isForbidden(String path) throws Exception {

        // when / then
        mockMvc.perform(fromExtension(get(REELS + path)))
            .andExpect(status().isForbidden());
        verifyNoInteractions(reelQueryService);
    }

    @ParameterizedTest
    @DisplayName("parametr poza zakresem daje 400 z nazwą parametru")
    @MethodSource("invalidParameters")
    void list_whenParameterIsInvalid_returnsBadRequest(String query) throws Exception {

        // given
        String[] parameter = query.split("=");

        // when / then
        mockMvc.perform(authorized(get(REELS).param(parameter[0], parameter[1])))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.message", containsString(parameter[0])));
        verifyNoInteractions(reelQueryService);
    }

    private static Stream<String> invalidParameters() {

        String tooLong = "a".repeat(201);
        return Stream.of("size=101", "size=0", "page=-1", "status=NIEZNANY", "status=NEW,X",
            "order=NIEZNANA",
            "q=" + tooLong);
    }

    @Test
    @DisplayName("odtwarzacz dostaje kawałek filmu, o który prosi, więc może przewijać")
    void getVideo_whenRangeIsGiven_returnsPart() throws Exception {

        // given
        byte[] film = "0123456789".getBytes(StandardCharsets.US_ASCII);
        when(reelQueryService.getVideo("some-reel")).thenReturn(new ByteArrayResource(film));

        // when / then
        mockMvc.perform(authorized(get(REELS + "/some-reel/video").header(HttpHeaders.RANGE,
                "bytes=2-5")))
            .andExpect(status().isPartialContent())
            .andExpect(content().contentType("video/mp4"))
            .andExpect(header().string(HttpHeaders.CONTENT_RANGE, "bytes 2-5/10"))
            .andExpect(content().string("2345"));
    }

    @Test
    @DisplayName("cały film mówi, że da się go przewijać, i zostaje w pamięci przeglądarki")
    void getVideo_whenRangeIsMissing_returnsWholeVideo() throws Exception {

        // given
        byte[] film = "0123456789".getBytes(StandardCharsets.US_ASCII);
        when(reelQueryService.getVideo("some-reel")).thenReturn(new ByteArrayResource(film));

        // when / then
        mockMvc.perform(authorized(get(REELS + "/some-reel/video")))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.ACCEPT_RANGES, "bytes"))
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=86400, private"))
            .andExpect(content().bytes(film));
    }

    @Test
    @DisplayName("odtwarzacz, który się rozłącza, nie zostawia błędu w logu")
    void getVideo_whenPlayerDisconnects_logsNoError(CapturedOutput output) throws Exception {

        // given
        when(reelQueryService.getVideo("some-reel")).thenAnswer(reading -> {

            throw new AsyncRequestNotUsableException("Broken pipe");
        });

        // when
        mockMvc.perform(authorized(get(REELS + "/some-reel/video")));

        // then
        assertThat(output).doesNotContain("ERROR");
    }

    @Test
    @DisplayName("nieznany adres to 404, a nie błąd serwera")
    void anyPath_whenItDoesNotExist_returnsNotFound() throws Exception {

        // when / then
        mockMvc.perform(authorized(get("/reels/api/v1/nic")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.errorCode").value("REQUEST_REJECTED"));
    }
}
