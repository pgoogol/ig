package com.pgoogol.reels.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ApiSecurityPropertiesTest {

    private static final String LONG = "x".repeat(ApiSecurityProperties.MIN_TOKEN_LENGTH);

    @Test
    @DisplayName("za krótki token zatrzymuje start zamiast udawać zabezpieczenie")
    void constructor_whenTokenIsShort_throws() {

        // when / then
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new ApiSecurityProperties("haslo123", LONG))
            .withMessageContaining("REELS_API_TOKEN")
            .withMessageNotContaining("haslo123");
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new ApiSecurityProperties(LONG, "haslo123"))
            .withMessageContaining("REELS_EXTENSION_TOKEN")
            .withMessageNotContaining("haslo123");
    }

    @Test
    @DisplayName("tokeny nie wychodzą na jaw w tekście konfiguracji")
    void toString_whenTokensAreSet_hidesThem() {

        // when
        ApiSecurityProperties properties = new ApiSecurityProperties(LONG, LONG);

        // then
        assertThat(properties.toString()).doesNotContain(LONG);
    }
}
