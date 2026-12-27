package com.pgoogol.reels.download.ytdlp;

import com.pgoogol.reels.domain.ingest.Shortcode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;

/**
 * Film powstaje w katalogu roboczym i dopiero gotowy trafia do biblioteki, więc
 * nie ma w niej urwanych plików.
 */
@Component
@RequiredArgsConstructor
public class VideoStorage {

    private final YtDlpProperties properties;

    /** Sprząta też po poprzednim pobieraniu, udanym i przerwanym. */
    public Path prepareWorkDirectory() throws IOException {

        Path directory = properties.directory();
        Path workDirectory = directory.resolve("tmp");
        FileSystemUtils.deleteRecursively(workDirectory);
        return Files.createDirectories(workDirectory);
    }

    /** @return nazwa pliku w bibliotece */
    public String store(Path video, Shortcode shortcode) throws IOException {

        String fileName = shortcode.value() + ".mp4";
        Path directory = properties.directory();
        Path target = directory.resolve(fileName);
        Files.move(video, target, StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING);
        return fileName;
    }
}
