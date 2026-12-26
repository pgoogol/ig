package com.pgoogol.reels.reel;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pgoogol.reels.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
class ReelQueryServiceTest {

    @Autowired
    private ReelQueryService reelQueryService;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @Transactional
    @DisplayName("typ dopisany do słownika działa bez zmiany w kodzie")
    void search_whenTypeWasAddedToDictionary_findsItsReels() {

        // given
        jdbcClient.sql("insert into content_type (code, name) values ('TRAVEL', 'Podróż')")
            .update();
        reel("travel-reel").contentType("TRAVEL").insert(jdbcClient);
        reel("recipe-reel").contentType("RECIPE").insert(jdbcClient);
        reel("waiting-reel").insert(jdbcClient);

        // when
        Page<Reel> found = reelQueryService.search("TRAVEL", null, null, null, 0, 20);

        // then
        assertThat(found).extracting(Reel::getShortcode).containsExactly("travel-reel");
    }

    @Test
    @DisplayName("typ spoza słownika nie zapisze się w rolce")
    void contentType_whenNotInDictionary_isRejectedByDatabase() {

        // given
        ReelRow misspelled = reel("typo-reel").contentType("RECPIE");

        // when / then
        assertThatThrownBy(() -> misspelled.insert(jdbcClient))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("fk_reel_content_type");
    }
}
