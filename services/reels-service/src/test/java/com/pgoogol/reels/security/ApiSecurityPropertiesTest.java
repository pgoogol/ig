package com.pgoogol.reels.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ApiSecurityPropertiesTest {

    @Test
    @DisplayName("za krótki token zatrzymuje start zamiast udawać zabezpieczenie")
    void constructor_whenTokenIsShort_throws() {

        // when / then
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new ApiSecurityProperties("haslo123"))
            .withMessageContaining("REELS_API_TOKEN")
            .withMessageNotContaining("haslo123");
    }

    @Test
    @DisplayName("token nie wychodzi na jaw w tekście konfiguracji")
    void toString_whenTokenIsSet_hidesIt() {

        // given
        String token = "x".repeat(ApiSecurityProperties.MIN_TOKEN_LENGTH);

        // when
        ApiSecurityProperties properties = new ApiSecurityProperties(token);

        // then
        assertThat(properties).hasToString("ApiSecurityProperties[hasToken=true]");
    }
}
