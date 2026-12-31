package com.pgoogol.reels.ingest;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelRepository;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class ReelImportServiceTest {

    @Autowired
    private ReelImportService reelImportService;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("nowe rolki czekają jako zaległe, w kolejności z importu")
    void importAll_whenReelsAreNew_addsThemInOrder() {

        // given
        List<SavedReel> reels = List.of(saved("zz-newest", "Na lato"), saved("mm-middle", null),
            saved("aa-oldest", "Remont"));

        // when
        int added = reelImportService.importAll(reels);

        // then
        List<Reel> stored = reelRepository.findAll(Sort.by("createdAt"));
        assertAll(
            () -> assertThat(added).isEqualTo(3),
            () -> assertThat(stored).extracting(Reel::getShortcode)
                .containsExactly("zz-newest", "mm-middle", "aa-oldest"),
            () -> assertThat(stored).extracting(Reel::getCreatedAt).doesNotHaveDuplicates(),
            () -> assertThat(stored).extracting(Reel::getCollection)
                .containsExactly("Na lato", null, "Remont"),
            () -> assertThat(stored).extracting(Reel::getSource)
                .containsOnly(ReelSource.META_EXPORT),
            () -> assertThat(stored).extracting(Reel::getStatus).containsOnly(ReelStatus.NEW));
    }

    @ParameterizedTest
    @DisplayName("znana rolka zostaje bez zmian, także nieudana")
    @EnumSource(names = {"NEW", "ANALYZED", "FAILED"})
    void importAll_whenReelIsKnown_leavesItAlone(ReelStatus status) {

        // given
        reel("known-reel").status(status).attempts(2).insert(jdbcClient);

        // when
        int added = reelImportService.importAll(List.of(saved("known-reel", "Na lato")));

        // then
        Reel stored = reelRepository.findByShortcode("known-reel").orElseThrow();
        assertAll(
            () -> assertThat(added).isZero(),
            () -> assertThat(stored.getStatus()).isEqualTo(status),
            () -> assertThat(stored.getAttempts()).isEqualTo(2),
            () -> assertThat(stored.getSource()).isEqualTo(ReelSource.TELEGRAM));
    }

    @Test
    @DisplayName("powtórzony i zły link nie odrzucają pozostałych")
    void importAll_whenLinkRepeatsOrIsInvalid_addsTheRest() {

        // given
        SavedReel notReel = new SavedReel("https://www.instagram.com/jakis.profil/", null);
        List<SavedReel> reels = List.of(saved("reel-one", null), notReel, saved("reel-one", null),
            saved("reel-two", null));

        // when
        int added = reelImportService.importAll(reels);

        // then
        assertThat(added).isEqualTo(2);
        assertThat(reelRepository.count()).isEqualTo(2);
    }

    private static SavedReel saved(String shortcode, String collection) {

        return new SavedReel("https://www.instagram.com/reel/" + shortcode + "/", collection);
    }
}
