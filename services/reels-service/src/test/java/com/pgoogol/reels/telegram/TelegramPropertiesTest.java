package com.pgoogol.reels.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TelegramPropertiesTest {

    private static final String API = "https://api.telegram.org";

    @Test
    @DisplayName("bot działa dopiero z tokenem i czatem naraz")
    void isComplete_whenAnyPartIsMissing_returnsFalse() {

        // when / then
        assertThat(new TelegramProperties("123:abc", 42L, API).isComplete()).isTrue();
        assertThat(new TelegramProperties("123:abc", null, API).isComplete()).isFalse();
        assertThat(new TelegramProperties("", 42L, API).isComplete()).isFalse();
    }

    @Test
    @DisplayName("token nie wychodzi w opisie ustawień")
    void toString_whenTokenIsSet_hidesIt() {

        // given
        TelegramProperties properties = new TelegramProperties("123:sekret", 42L, API);

        // when / then
        assertThat(properties).asString().doesNotContain("sekret");
    }
}
