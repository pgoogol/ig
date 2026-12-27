package com.pgoogol.reels.download.ytdlp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import com.pgoogol.reels.domain.ingest.Shortcode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.stubbing.OngoingStubbing;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class YtDlpVideoDownloaderTest {

    private static final Shortcode SHORTCODE = new Shortcode("DehZj9wggt0");
    private static final String METADATA = """
        {"channel": "natgeo", "description": "Wilki \\ud83d\\udc3a", "extra": 1}""";

    @TempDir
    private Path directory;

    @Mock
    private ProcessRunner processRunner;

    private YtDlpVideoDownloader downloader;

    @BeforeEach
    void createDownloader() {

        YtDlpProperties properties = YtDlpPropertiesFixtures.inDirectory(directory);
        YtDlpCommandFactory commandFactory = new YtDlpCommandFactory(properties);
        downloader = new YtDlpVideoDownloader(commandFactory, processRunner,
            new YtDlpErrorClassifier(), new VideoStorage(properties),
            new VideoProbe(processRunner, commandFactory), new JsonMapper(), properties);
    }

    @Test
    @DisplayName("gotowy film leży w bibliotece pod nazwą rolki")
    void download_whenYtDlpSucceeds_storesVideoWithMetadata() throws Exception {

        // given
        whenYtDlpRuns().thenAnswer(call -> saveVideo(METADATA));
        whenFfprobeRuns().thenReturn(succeeded("41.767\n"));

        // when
        DownloadResult result = downloader.download(SHORTCODE);

        // then
        assertThat(result).isEqualTo(new Downloaded("DehZj9wggt0.mp4", Optional.of("natgeo"),
            Optional.of("Wilki 🐺"), Duration.ofMillis(41_767)));
        assertThat(directory).isDirectoryContaining("glob:**/DehZj9wggt0.mp4");
    }

    @Test
    @DisplayName("rolka bez opisu też jest poprawna")
    void download_whenMetadataIsMissing_returnsEmptyFields() throws Exception {

        // given
        whenYtDlpRuns().thenAnswer(call -> saveVideo("{\"channel\": null, \"description\": \"\"}"));
        whenFfprobeRuns().thenReturn(succeeded("5"));

        // when
        DownloadResult result = downloader.download(SHORTCODE);

        // then
        assertThat(result).isEqualTo(new Downloaded("DehZj9wggt0.mp4", Optional.empty(),
            Optional.empty(), Duration.ofSeconds(5)));
    }

    @Test
    @DisplayName("błąd yt-dlp wraca jako wynik, a urwany plik nie trafia do biblioteki")
    void download_whenYtDlpFails_returnsClassifiedResult() throws Exception {

        // given
        whenYtDlpRuns().thenAnswer(call -> {

            Files.writeString(workDirectory().resolve("video.mp4.part"), "urwany");
            return new ProcessOutput(1, "", "ERROR: [Instagram] x: empty media response", false);
        });

        // when
        DownloadResult result = downloader.download(SHORTCODE);

        // then
        assertThat(result).isInstanceOf(Transient.class);
        assertThat(directory).isDirectoryNotContaining("glob:**.mp4*");
    }

    @Test
    @DisplayName("sukces bez pliku oznacza film ponad limit rozmiaru")
    void download_whenYtDlpSkipsTooLargeFile_returnsUnavailable() throws Exception {

        // given
        whenYtDlpRuns().thenReturn(succeeded(""));

        // when / then
        assertThat(downloader.download(SHORTCODE))
            .isEqualTo(new Unavailable("Film jest większy niż 300M"));
    }

    @Test
    @DisplayName("plik, którego ffprobe nie rozumie, nie trafia do biblioteki")
    void download_whenFileIsNotVideo_returnsTransient() throws Exception {

        // given
        whenYtDlpRuns().thenAnswer(call -> saveVideo(METADATA));
        whenFfprobeRuns().thenReturn(new ProcessOutput(1, "", "Invalid data found", false));

        // when
        DownloadResult result = downloader.download(SHORTCODE);

        // then
        assertThat(result).isInstanceOf(Transient.class);
        assertThat(directory).isDirectoryNotContaining("glob:**.mp4");
    }

    @Test
    @DisplayName("resztki po przerwanym pobieraniu znikają przed następnym")
    void download_whenWorkDirectoryHasLeftovers_cleansItFirst() throws Exception {

        // given
        Files.createDirectories(workDirectory());
        Files.writeString(workDirectory().resolve("video.mp4"), "stary film innej rolki");
        whenYtDlpRuns().thenReturn(succeeded(""));

        // when
        DownloadResult result = downloader.download(SHORTCODE);

        // then
        assertThat(result).isInstanceOf(Unavailable.class);
    }

    @Test
    @DisplayName("brak yt-dlp to wina otoczenia, nie rolki")
    void download_whenProgramCannotStart_returnsMisconfigured() throws Exception {

        // given
        whenYtDlpRuns().thenThrow(new IOException("Cannot run program \"yt-dlp\""));

        // when / then
        assertThat(downloader.download(SHORTCODE)).isInstanceOf(Misconfigured.class);
    }

    @Test
    @DisplayName("nieczytelna odpowiedź yt-dlp to nieudana próba, a nie wyjątek")
    void download_whenMetadataIsBroken_returnsTransient() throws Exception {

        // given
        whenYtDlpRuns().thenAnswer(call -> saveVideo("to nie jest JSON"));
        whenFfprobeRuns().thenReturn(succeeded("5"));

        // when / then
        assertThat(downloader.download(SHORTCODE)).isInstanceOf(Transient.class);
    }

    @Test
    @DisplayName("zamykanie aplikacji przerywa pobieranie i zostawia znacznik przerwania")
    void download_whenInterrupted_rethrowsAndKeepsInterruptFlag() throws Exception {

        // given
        whenYtDlpRuns().thenThrow(new InterruptedException());

        // when / then
        assertAll(
            () -> assertThatThrownBy(() -> downloader.download(SHORTCODE))
                .isInstanceOf(IllegalStateException.class),
            () -> assertThat(Thread.interrupted()).isTrue());
    }

    private OngoingStubbing<ProcessOutput> whenYtDlpRuns() throws Exception {

        return when(processRunner.run(argThat(command -> isProgram(command, "yt-dlp")), any()));
    }

    private OngoingStubbing<ProcessOutput> whenFfprobeRuns() throws Exception {

        return when(processRunner.run(argThat(command -> isProgram(command, "ffprobe")), any()));
    }

    private static boolean isProgram(List<String> command, String program) {

        return Objects.nonNull(command) && Objects.equals(command.getFirst(), program);
    }

    private ProcessOutput saveVideo(String metadata) throws IOException {

        Files.writeString(workDirectory().resolve("video.mp4"), "film");
        return succeeded(metadata);
    }

    private Path workDirectory() {

        return directory.resolve("tmp");
    }

    private static ProcessOutput succeeded(String stdout) {

        return new ProcessOutput(0, stdout, "", false);
    }
}
