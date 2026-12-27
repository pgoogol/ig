package com.pgoogol.reels.download.ytdlp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class YtDlpVersionTest {

    @Mock
    private ProcessRunner processRunner;

    private YtDlpVersion version;

    @BeforeEach
    void createVersion() {

        YtDlpCommandFactory commandFactory =
            new YtDlpCommandFactory(YtDlpPropertiesFixtures.inDirectory(Path.of("filmy")));
        version = new YtDlpVersion(processRunner, commandFactory);
    }

    @Test
    @DisplayName("po błędzie pyta ponownie, a udaną odpowiedź pamięta")
    void read_whenFirstRunFails_asksAgainUntilItSucceeds() throws Exception {

        // given
        when(processRunner.run(any(), any()))
            .thenThrow(new IOException("brak programu"))
            .thenReturn(new ProcessOutput(0, "2026.12.12\n", "", false));

        // when
        Optional<String> first = version.read();
        Optional<String> second = version.read();
        Optional<String> third = version.read();

        // then
        assertThat(first).isEmpty();
        assertThat(second).contains("2026.12.12");
        assertThat(third).contains("2026.12.12");
        verify(processRunner, times(2)).run(any(), any());
    }
}
