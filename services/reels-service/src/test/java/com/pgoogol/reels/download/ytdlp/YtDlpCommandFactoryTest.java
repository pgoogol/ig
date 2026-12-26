package com.pgoogol.reels.download.ytdlp;

import static org.assertj.core.api.Assertions.assertThat;

import com.pgoogol.reels.domain.ingest.Shortcode;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class YtDlpCommandFactoryTest {

    private static final Path WORK_DIRECTORY = Path.of("robocze");

    @Test
    @DisplayName("adres powstaje z identyfikatora i stoi po --, więc nie udaje opcji")
    void download_whenShortcodeStartsWithDash_putsUrlAfterSeparator() {

        // given
        YtDlpCommandFactory factory = factory("", "");

        // when
        List<String> command = factory.download(new Shortcode("-Cmh1cukG2"), WORK_DIRECTORY);

        // then
        assertThat(command).startsWith("yt-dlp", "--ignore-config");
        assertThat(command).endsWith("--", "https://www.instagram.com/reel/-Cmh1cukG2/");
    }

    @Test
    @DisplayName("bez ustawień nie ma proxy ani ciasteczek")
    void download_whenProxyIsBlank_connectsDirectly() {

        // given
        YtDlpCommandFactory factory = factory("", " ");

        // when
        List<String> command = factory.download(new Shortcode("DehZj9wggt0"), WORK_DIRECTORY);

        // then
        assertThat(command).doesNotContain("--proxy", "--cookies");
    }

    @Test
    @DisplayName("proxy i ciasteczka idą jako osobne argumenty")
    void download_whenProxyAndCookiesAreSet_passesThem() {

        // given
        YtDlpCommandFactory factory = factory("socks5h://tailscale:1055", "/data/cookies.txt");

        // when
        List<String> command = factory.download(new Shortcode("DehZj9wggt0"), WORK_DIRECTORY);

        // then
        assertThat(command).containsSequence("--proxy", "socks5h://tailscale:1055");
        assertThat(command).containsSequence("--cookies", "/data/cookies.txt");
    }

    private static YtDlpCommandFactory factory(String proxy, String cookiesFile) {

        YtDlpProperties properties =
            YtDlpPropertiesFixtures.withProxyAndCookies(proxy, cookiesFile);
        return new YtDlpCommandFactory(properties);
    }
}
