package com.pgoogol.reels.api.reel;

import static com.pgoogol.reels.api.ApiRequests.authorized;
import static com.pgoogol.reels.api.ApiRequests.withJson;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pgoogol.reels.config.SecurityConfig;
import com.pgoogol.reels.ingest.LinkSubmissionService;
import com.pgoogol.reels.reel.ReelQueryService;
import com.pgoogol.reels.security.ApiSecurityProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Token, walidacja i format błędów. Do serwisów nic tu nie dociera, więc baza jest zbędna. */
@WebMvcTest(controllers = ReelController.class,
    excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@Import({SecurityConfig.class, ReelApiMapperImpl.class})
@EnableConfigurationProperties(ApiSecurityProperties.class)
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
    @DisplayName("bez tokenu nic nie trafia do kolejki")
    void submit_whenTokenIsMissing_returnsUnauthorized() throws Exception {

        // given
        String body = """
            {"urls": ["https://www.instagram.com/reel/DehZj9wggt0/"]}""";

        // when / then
        mockMvc.perform(withJson(post(REELS), body))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"))
            .andExpect(jsonPath("$.traceId", notNullValue()));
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

    @ParameterizedTest
    @DisplayName("parametr poza zakresem daje 400 z nazwą parametru")
    @ValueSource(strings = {"size=101", "size=0", "page=-1", "status=NIEZNANY"})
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

    @Test
    @DisplayName("nieznany adres to 404, a nie błąd serwera")
    void anyPath_whenItDoesNotExist_returnsNotFound() throws Exception {

        // when / then
        mockMvc.perform(authorized(get("/reels/api/v1/nic")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.errorCode").value("REQUEST_REJECTED"));
    }
}
