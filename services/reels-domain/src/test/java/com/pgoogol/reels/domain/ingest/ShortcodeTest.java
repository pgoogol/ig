package com.pgoogol.reels.domain.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ShortcodeTest {

    @Test
    @DisplayName("adres nie ma parametrów")
    void url_forAnyShortcode_isNormalized() {

        // given
        Shortcode shortcode = new Shortcode("-Cmh1cukG2_");

        // when
        String url = shortcode.url();

        // then
        assertThat(url).isEqualTo("https://www.instagram.com/reel/-Cmh1cukG2_/");
    }

    @ParameterizedTest
    @DisplayName("znaki groźne w ścieżce pliku albo w adresie nie przejdą")
    @ValueSource(strings = {"", "abc", "../../etc/passwd", "abc def", "abcde?x=1", "żółty"})
    void constructor_whenValueIsUnsafe_throws(String value) {

        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> new Shortcode(value));
    }
}
