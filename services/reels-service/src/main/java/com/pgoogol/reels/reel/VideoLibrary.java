package com.pgoogol.reels.reel;

import java.nio.file.Path;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/** Pobrane filmy do odczytu. Zapisuje je tylko adapter yt-dlp. */
@Component
public class VideoLibrary {

    private final Path directory;

    public VideoLibrary(@Value("${reels.video-directory}") Path directory) {

        this.directory = directory;
    }

    /** @return pusto, gdy filmu nie ma już na dysku */
    public Optional<Resource> find(String fileName) {

        Path file = directory.resolve(fileName);
        Resource video = new FileSystemResource(file);
        return Optional.of(video).filter(Resource::isReadable);
    }
}
