package com.pgoogol.reels.reel;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.analysis.AnalysisFixtures;
import com.pgoogol.reels.analysis.AnalysisOutcomeService;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class ReelQueryServiceTest {

    @Autowired
    private ReelQueryService reelQueryService;

    @Autowired
    private AnalysisOutcomeService analysisOutcomeService;

    @Autowired
    private JdbcClient jdbcClient;

    /** Notatka „Żelazne nogi" z {@link AnalysisFixtures} i dwie rolki, które nie pasują. */
    @BeforeEach
    void insertReels() {

        reel("workout").status(ReelStatus.ANALYZING).caption("Nogi z Zoë w 15 minut 100%")
            .insert(jdbcClient);
        analysisOutcomeService.save(new Shortcode("workout"), AnalysisFixtures.analyzed());
        reel("travel").status(ReelStatus.ANALYZED).contentType("Podróże").collection("Na lato")
            .caption("Zakopane zimą").insert(jdbcClient);
        reel("waiting").insert(jdbcClient);
    }

    @ParameterizedTest
    @DisplayName("szuka w tytule, podsumowaniu, sekcjach, tagach i opisie, bez ogonków i kropek")
    @ValueSource(strings = {
        "żelazne",
        "ZELAZNE",
        "zelazne nogi",
        "nogi żelazne",
        "kwadrans",
        "cwiczenia",
        "zabki",
        "wykrok",
        "trening",
        "minut 100%",
        "zoe",
        "  nogi  "
    })
    void search_whenWordsMatch_findsReel(String words) {

        // when / then
        assertThat(codes(words)).containsExactly("workout");
    }

    @ParameterizedTest
    @DisplayName("brak choć jednego słowa wyklucza rolkę, a nazwy pól notatki nie są treścią")
    @ValueSource(strings = {"nogi zakopane", "sections", "heading", "true", "n_gi", "nog%"})
    void search_whenWordIsMissing_findsNothing(String words) {

        // when / then
        assertThat(codes(words)).isEmpty();
    }

    @Test
    @DisplayName("typ, którego nikt wcześniej nie znał, działa w filtrze jak każdy inny")
    void search_whenTypeIsGiven_findsItsReels() {

        // given
        ReelSearch filters = new ReelSearch("", "Podróże", null, null, null,
            ReelOrder.NEWEST);

        // when
        Page<Reel> found = reelQueryService.search(filters, 0, 20);

        // then
        assertThat(found).extracting(Reel::getShortcode).containsExactly("travel");
    }

    @Test
    @DisplayName("kilka stanów naraz daje rolki z każdego z nich")
    void search_whenStatusesAreGiven_findsReelsInAnyOfThem() {

        // given
        List<ReelStatus> statuses = List.of(ReelStatus.NEW, ReelStatus.FAILED);
        ReelSearch filters = new ReelSearch("", null, null, statuses, null,
            ReelOrder.NEWEST);

        // when
        Page<Reel> found = reelQueryService.search(filters, 0, 20);

        // then
        assertThat(found).extracting(Reel::getShortcode).containsExactly("waiting");
    }

    @Test
    @DisplayName("kolejka zaczyna się od rolki, która pójdzie następna, a import stoi na końcu")
    void search_whenOrderIsQueue_putsNextReelFirst() {

        // given
        reel("import-1").source(ReelSource.META_EXPORT).age(Duration.ofDays(2)).insert(jdbcClient);
        reel("import-2").source(ReelSource.META_EXPORT).age(Duration.ofDays(1)).insert(jdbcClient);
        reel("waiting-longer").age(Duration.ofHours(1)).insert(jdbcClient);
        ReelSearch filters = new ReelSearch("", null, null, List.of(ReelStatus.NEW), null,
            ReelOrder.QUEUE);

        // when
        Page<Reel> found = reelQueryService.search(filters, 0, 20);

        // then
        assertThat(found).extracting(Reel::getShortcode)
            .containsExactly("waiting-longer", "waiting", "import-1", "import-2");
    }

    @Test
    @DisplayName("do wyboru w filtrach są tylko wartości, które mają rolki")
    void getFilters_whenReelsExist_returnsUsedValues() {

        // when / then
        assertThat(reelQueryService.getContentTypes()).containsExactly("Podróże", "Trening");
        assertThat(reelQueryService.getCollections()).containsExactly("Na lato");
    }

    @Test
    @DisplayName("film, którego nie ma na dysku, to brak filmu, a nie błąd serwisu")
    void getVideo_whenFileIsGone_throwsNotFound() {

        // when / then
        assertThatThrownBy(() -> reelQueryService.getVideo("workout"))
            .hasMessage("Nie ma filmu z rolki workout");
    }

    private List<String> codes(String words) {

        ReelSearch filters = new ReelSearch(words, null, null, null, null,
            ReelOrder.NEWEST);
        Page<Reel> found = reelQueryService.search(filters, 0, 20);
        return found.map(Reel::getShortcode).toList();
    }
}
