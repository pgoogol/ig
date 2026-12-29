package com.pgoogol.reels.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WebLoginPropertiesTest {

    private static final String HASH =
        "$2a$04$rBbqAcuTZOVW1MJrmwnHwewjzcH9/9wdyxzN77yNQrW5XJC3w1Ure";

    @ParameterizedTest
    @DisplayName("hasło zamiast skrótu i skrót zjedzony przez podstawianie zmiennych nie przejdą")
    @ValueSource(strings = {
        "moje-haslo",
        "a$04$rBbqAcuTZOVW1MJrmwnHwewjzcH9/9wdyxzN77yNQrW5XJC3w1Ure",
        "'$2a$04$rBbqAcuTZOVW1MJrmwnHwewjzcH9/9wdyxzN77yNQrW5XJC3w1Ure'"
    })
    void constructor_whenHashIsMalformed_throwsWithoutRevealingIt(String malformed) {

        // when / then
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new WebLoginProperties(malformed))
            .withMessageContaining("REELS_WEB_PASSWORD_HASH")
            .withMessageNotContaining(malformed);
    }

    @Test
    @DisplayName("skrót nie wychodzi w opisie ustawień")
    void toString_whenHashIsSet_hidesIt() {

        // when / then
        assertThat(new WebLoginProperties(HASH)).hasToString("WebLoginProperties[isEnabled=true]");
    }
}
