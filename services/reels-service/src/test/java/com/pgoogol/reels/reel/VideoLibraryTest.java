package com.pgoogol.reels.reel;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VideoLibraryTest {

    @TempDir
    private Path directory;

    @Test
    @DisplayName("znajduje film po nazwie, a skasowanego nie udaje")
    void find_whenFileExists_returnsIt() throws IOException {

        // given
        Files.writeString(directory.resolve("DehZj9wggt0.mp4"), "film");
        VideoLibrary library = new VideoLibrary(directory);

        // when / then
        assertThat(library.find("DehZj9wggt0.mp4")).isPresent();
        assertThat(library.find("skasowany.mp4")).isEmpty();
    }
}
