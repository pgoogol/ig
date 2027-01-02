package com.pgoogol.reels.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.ShortcodeParser;
import com.pgoogol.reels.domain.ingest.SubmitResult.InvalidLink;
import com.pgoogol.reels.domain.ingest.SubmitResult.Queued;
import com.pgoogol.reels.domain.model.ReelSource;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LinkSubmissionServiceTest {

    @Mock
    private ReelIngestService reelIngestService;

    private LinkSubmissionService service;

    @BeforeEach
    void createService() {

        service = new LinkSubmissionService(
            text -> text.replace("/share/BAbc_12-X", "/reel/DehZj9wggt0"), new ShortcodeParser(),
            reelIngestService);
    }

    @Test
    @DisplayName("zły link nie zatrzymuje pozostałych i nie dociera do kolejki")
    void submitAll_whenOneLinkIsInvalid_submitsTheRestInOrder() {

        // given
        Shortcode shortcode = new Shortcode("DehZj9wggt0");
        String goodLink = "https://www.instagram.com/p/DehZj9wggt0/?igsh=1";
        when(reelIngestService.submit(shortcode, ReelSource.CHROME_EXT, "Przepisy", null))
            .thenReturn(new Queued(1));

        // when
        List<LinkSubmission> submissions = service.submitAll(List.of("to nie link", goodLink),
            ReelSource.CHROME_EXT, "Przepisy");

        // then
        assertThat(submissions).containsExactly(
            new LinkSubmission("to nie link", null, new InvalidLink()),
            new LinkSubmission(goodLink, shortcode, new Queued(1)));
        verifyNoMoreInteractions(reelIngestService);
    }

    @Test
    @DisplayName("link z przycisku „Udostępnij\" dodaje rolkę, do której prowadzi, a wraca taki, jak przyszedł")
    void submitAll_whenLinkIsShared_submitsReelItLeadsTo() {

        // given
        Shortcode shortcode = new Shortcode("DehZj9wggt0");
        String shared = "https://www.instagram.com/share/BAbc_12-X";
        when(reelIngestService.submit(shortcode, ReelSource.API, null, null))
            .thenReturn(new Queued(1));

        // when
        List<LinkSubmission> submissions =
            service.submitAll(List.of(shared), ReelSource.API, null);

        // then
        assertThat(submissions).containsExactly(
            new LinkSubmission(shared, shortcode, new Queued(1)));
    }
}
