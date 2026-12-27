package com.pgoogol.reels.reel;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;

import com.pgoogol.reels.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class ReelQueryServiceTest {

    @Autowired
    private ReelQueryService reelQueryService;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("typ, którego nikt wcześniej nie znał, działa w filtrze jak każdy inny")
    void search_whenTypeIsNew_findsItsReels() {

        // given
        reel("travel-reel").contentType("Podróże").insert(jdbcClient);
        reel("recipe-reel").contentType("Przepis").insert(jdbcClient);
        reel("waiting-reel").insert(jdbcClient);

        // when
        Page<Reel> found = reelQueryService.search("Podróże", null, null, null, 0, 20);

        // then
        assertThat(found).extracting(Reel::getShortcode).containsExactly("travel-reel");
    }
}
