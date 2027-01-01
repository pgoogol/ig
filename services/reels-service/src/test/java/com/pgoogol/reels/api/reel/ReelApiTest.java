package com.pgoogol.reels.api.reel;

import static com.pgoogol.reels.api.ApiRequests.authorized;
import static com.pgoogol.reels.api.ApiRequests.withJson;
import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.analysis.AnalysisFixtures;
import com.pgoogol.reels.analysis.AnalysisOutcomeService;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.reel.ReelQueue;
import java.time.Duration;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class ReelApiTest {

    private static final String REELS = "/reels/api/v1/reels";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AnalysisOutcomeService outcomeService;

    @Autowired
    private ReelQueue reelQueue;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("wysłany link staje się rolką NEW, a duplikat nie tworzy drugiej")
    void submit_whenSameLinkComesTwice_createsOneReel() throws Exception {

        // when / then
        String body = """
            {"urls": ["https://www.instagram.com/reel/DehZj9wggt0/?igsh=1"]}""";
        mockMvc.perform(authorized(withJson(post(REELS), body)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queued").value(1))
            .andExpect(jsonPath("$.items[0].shortcode").value("DehZj9wggt0"))
            .andExpect(jsonPath("$.items[0].outcome").value("QUEUED"))
            .andExpect(jsonPath("$.items[0].position").value(1));
        mockMvc.perform(authorized(withJson(post(REELS), body)))
            .andExpect(jsonPath("$.items[0].outcome").value("QUEUED"))
            .andExpect(jsonPath("$.items[0].position").value(1));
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
        mockMvc.perform(authorized(withJson(post(REELS), body)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.queued").value(1))
            .andExpect(jsonPath("$.items[*].outcome",
                contains("QUEUED", "INVALID_LINK", "INVALID_LINK")));
        mockMvc.perform(authorized(get(REELS + "/AAAAAAAAAAA")))
            .andExpect(jsonPath("$.source").value("CHROME_EXT"))
            .andExpect(jsonPath("$.collection").value("Przepisy"));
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

    @Test
    @DisplayName("szczegóły pokazują powód błędu")
    void get_whenReelHasFailed_returnsLastError() throws Exception {

        // given
        reel("failed-reel").status(ReelStatus.FAILED).attempts(4).contentType("Podróże")
            .insert(jdbcClient);

        // when / then
        mockMvc.perform(authorized(get(REELS + "/failed-reel")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("FAILED"))
            .andExpect(jsonPath("$.attempts").value(4))
            .andExpect(jsonPath("$.lastError").value("poprzedni błąd"))
            .andExpect(jsonPath("$.contentType").value("Podróże"));
    }

    @Test
    @DisplayName("gotowa rolka ma tytuł na liście i całą notatkę w szczegółach")
    void get_whenReelIsAnalyzed_returnsNote() throws Exception {

        // given
        reel("some-reel").status(ReelStatus.ANALYZING).insert(jdbcClient);
        outcomeService.save(new Shortcode("some-reel"), AnalysisFixtures.note());

        // when / then
        mockMvc.perform(authorized(get(REELS).param("q", "zelazne")))
            .andExpect(jsonPath("$.content[0].title").value("Żelazne nogi"))
            .andExpect(jsonPath("$.content[0].summary").value("Kwadrans bez sprzętu."));
        mockMvc.perform(authorized(get(REELS + "/some-reel")))
            .andExpect(jsonPath("$.note.title").value("Żelazne nogi"))
            .andExpect(jsonPath("$.note.summary").value("Kwadrans bez sprzętu."))
            .andExpect(jsonPath("$.note.sections[0].heading").value("Ćwiczenia"))
            .andExpect(jsonPath("$.note.sections[0].numbered").value(true))
            .andExpect(jsonPath("$.note.sections[0].items[1]").value("Żabki: 30 sekund"))
            .andExpect(jsonPath("$.note.tags", contains("nogi")));
    }

    @Test
    @DisplayName("rolka przed analizą ma pustą notatkę")
    void get_whenReelIsNotAnalyzed_hasNoNote() throws Exception {

        // given
        reel("some-reel").insert(jdbcClient);

        // when / then
        mockMvc.perform(authorized(get(REELS + "/some-reel")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.note").value(nullValue()));
        mockMvc.perform(authorized(get(REELS + "/some-reel/video")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.errorCode").value("VIDEO_NOT_FOUND"));
    }

    @Test
    @DisplayName("kolejka podaje liczby i powód przerwy, a filtry użyte typy")
    void queueAndFilters_whenAnalysisIsPaused_describeState() throws Exception {

        // given
        reel("waiting").insert(jdbcClient);
        reel("travel").status(ReelStatus.ANALYZED).contentType("Podróże").insert(jdbcClient);
        reelQueue.pause(WorkerStep.ANALYSIS, "limit");

        // when / then
        mockMvc.perform(authorized(get("/reels/api/v1/queue")))
            .andExpect(jsonPath("$.toDownload").value(1))
            .andExpect(jsonPath("$.pauses[0].step").value("ANALYSIS"))
            .andExpect(jsonPath("$.pauses[0].reason").value("limit"));
        mockMvc.perform(authorized(get("/reels/api/v1/filters")))
            .andExpect(jsonPath("$.contentTypes", contains("Podróże")))
            .andExpect(jsonPath("$.collections", empty()));
    }

    @Test
    @DisplayName("gotowa notatka przychodzi jako Markdown z polskimi znakami")
    void getMarkdown_whenReelIsAnalyzed_returnsNote() throws Exception {

        // given
        reel("some-reel").status(ReelStatus.ANALYZING).insert(jdbcClient);
        outcomeService.save(new Shortcode("some-reel"), AnalysisFixtures.note());

        // when / then
        mockMvc.perform(authorized(get(REELS + "/some-reel/markdown")))
            .andExpect(status().isOk())
            .andExpect(content().contentType("text/markdown;charset=UTF-8"))
            .andExpect(content().string(startsWith("# Żelazne nogi")))
            .andExpect(content().string(containsString("2. Żabki: 30 sekund")));
        mockMvc.perform(authorized(get(REELS).param("type", "Trening")))
            .andExpect(jsonPath("$.content[*].shortcode", contains("some-reel")));
    }

    @Test
    @DisplayName("rolka przed analizą nie ma notatki, a odpowiedź podaje jej stan")
    void getMarkdown_whenReelIsNotAnalyzed_returnsNotFound() throws Exception {

        // given
        reel("some-reel").status(ReelStatus.DOWNLOADED).insert(jdbcClient);

        // when / then
        mockMvc.perform(authorized(get(REELS + "/some-reel/markdown")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.errorCode").value("REEL_NOT_ANALYZED"))
            .andExpect(jsonPath("$.message", containsString("DOWNLOADED")));
    }

    @Test
    @DisplayName("nieznana rolka daje 404 w formacie błędu")
    void get_whenReelIsUnknown_returnsNotFound() throws Exception {

        // when / then
        mockMvc.perform(authorized(get(REELS + "/nieznana")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.errorCode").value("REEL_NOT_FOUND"));
    }
}
