package com.pgoogol.reels.api.reel;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import java.time.Duration;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@IntegrationTest
class ReelApiTest {

    private static final String REELS = "/reels/api/v1/reels";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("wysłany link staje się rolką NEW, a duplikat nie tworzy drugiej")
    void submit_whenSameLinkComesTwice_createsOneReel() throws Exception {

        // when / then
        String body = """
            {"urls": ["https://www.instagram.com/reel/DehZj9wggt0/?igsh=1"]}""";
        mockMvc.perform(submit(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queued").value(1))
            .andExpect(jsonPath("$.items[0].shortcode").value("DehZj9wggt0"))
            .andExpect(jsonPath("$.items[0].outcome").value("QUEUED"))
            .andExpect(jsonPath("$.items[0].position").value(1));
        mockMvc.perform(submit(body))
            .andExpect(jsonPath("$.queued").value(0))
            .andExpect(jsonPath("$.items[0].outcome").value("IN_PROGRESS"));
        mockMvc.perform(authorized(get(REELS)))
            .andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.content[0].status").value("NEW"))
            .andExpect(jsonPath("$.content[0].source").value("API"));
    }

    @Test
    @DisplayName("paczka z rozszerzenia dostaje wynik dla każdego linku")
    void submit_whenBatchHasInvalidLink_reportsEachLink() throws Exception {

        // given
        String body = """
            {"urls": ["https://www.instagram.com/reel/AAAAAAAAAAA/", "nie link", ""],
             "source": "CHROME_EXT", "collection": "Przepisy"}""";

        // when / then
        mockMvc.perform(submit(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queued").value(1))
            .andExpect(jsonPath("$.items[*].outcome",
                contains("QUEUED", "INVALID_LINK", "INVALID_LINK")));
        mockMvc.perform(authorized(get(REELS + "/AAAAAAAAAAA")))
            .andExpect(jsonPath("$.source").value("CHROME_EXT"))
            .andExpect(jsonPath("$.collection").value("Przepisy"));
    }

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
        mockMvc.perform(submit(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("bez tokenu nic nie trafia do kolejki")
    void submit_whenTokenIsMissing_returnsUnauthorized() throws Exception {

        // given
        String body = """
            {"urls": ["https://www.instagram.com/reel/DehZj9wggt0/"]}""";

        // when / then
        mockMvc.perform(post(REELS).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isUnauthorized())
            .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"))
            .andExpect(jsonPath("$.traceId", notNullValue()));
        mockMvc.perform(authorized(get(REELS)))
            .andExpect(jsonPath("$.totalElements").value(0));
    }

    @ParameterizedTest
    @DisplayName("zły token albo zły schemat daje 401")
    @ValueSource(strings = {
        "Bearer zly-token",
        "Bearer ",
        "Basic dGVzdDp0ZXN0",
        "test-token-test-token-test-token"
    })
    void list_whenTokenIsWrong_returnsUnauthorized(String header) throws Exception {

        // when / then
        mockMvc.perform(get(REELS).header(HttpHeaders.AUTHORIZATION, header))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("lista idzie od najnowszej i łączy filtry")
    void list_whenFiltersAreGiven_returnsMatchingReels() throws Exception {

        // given
        reel("older-import").source(ReelSource.META_EXPORT).collection("Przepisy")
            .age(Duration.ofHours(2)).insert(jdbcClient);
        reel("newer-import").source(ReelSource.META_EXPORT).collection("Przepisy")
            .age(Duration.ofHours(1)).insert(jdbcClient);
        reel("other-collection").source(ReelSource.META_EXPORT).collection("Treningi")
            .insert(jdbcClient);
        reel("failed-import").source(ReelSource.META_EXPORT).collection("Przepisy")
            .status(ReelStatus.FAILED).insert(jdbcClient);

        // when / then
        mockMvc.perform(authorized(get(REELS)
                .param("collection", "Przepisy")
                .param("source", "META_EXPORT")
                .param("status", "NEW")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].shortcode",
                contains("newer-import", "older-import")));
    }

    @Test
    @DisplayName("strona ma domyślnie 20 pozycji i podaje liczbę wszystkich")
    void list_whenMoreThanOnePage_returnsRequestedPage() throws Exception {

        // given
        IntStream.range(0, 23)
            .forEach(index -> reel("reel-%03d".formatted(index)).insert(jdbcClient));

        // when / then
        mockMvc.perform(authorized(get(REELS)))
            .andExpect(jsonPath("$.content.length()").value(20))
            .andExpect(jsonPath("$.totalElements").value(23))
            .andExpect(jsonPath("$.totalPages").value(2));
        mockMvc.perform(authorized(get(REELS).param("page", "1")))
            .andExpect(jsonPath("$.content.length()").value(3));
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
    }

    @Test
    @DisplayName("szczegóły pokazują powód błędu")
    void get_whenReelHasFailed_returnsLastError() throws Exception {

        // given
        reel("failed-reel").status(ReelStatus.FAILED).attempts(4).insert(jdbcClient);

        // when / then
        mockMvc.perform(authorized(get(REELS + "/failed-reel")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("FAILED"))
            .andExpect(jsonPath("$.attempts").value(4))
            .andExpect(jsonPath("$.lastError").value("poprzedni błąd"))
            .andExpect(jsonPath("$.contentType", nullValue()));
    }

    @Test
    @DisplayName("nieznana rolka daje 404 w formacie błędu")
    void get_whenReelIsUnknown_returnsNotFound() throws Exception {

        // when / then
        mockMvc.perform(authorized(get(REELS + "/nieznana")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.errorCode").value("REEL_NOT_FOUND"));
    }

    @Test
    @DisplayName("nieznany adres to 404, a nie błąd serwera")
    void anyPath_whenItDoesNotExist_returnsNotFound() throws Exception {

        // when / then
        mockMvc.perform(authorized(get("/reels/api/v1/nic")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.errorCode").value("REQUEST_REJECTED"));
    }

    private static MockHttpServletRequestBuilder submit(String body) {

        return authorized(post(REELS).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request) {

        return request.header(HttpHeaders.AUTHORIZATION, IntegrationTest.BEARER);
    }
}
