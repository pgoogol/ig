package com.pgoogol.reels.download.ytdlp;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.stereotype.Component;

/** Uruchamia program z listy argumentów, bez powłoki. */
@Component
public class ProcessRunner {

    static final int MAX_OUTPUT_BYTES = 1_000_000;

    /** Reszta środowiska zostaje u nas: są w nim token API i hasło bazy. */
    private static final Set<String> PASSED_VARIABLES = Set.of("PATH", "Path", "HOME", "LANG",
        "LC_ALL", "TMPDIR", "TEMP", "TMP", "SystemRoot", "USERPROFILE");

    /** @throws IOException gdy programu nie da się uruchomić */
    public ProcessOutput run(List<String> command, Duration timeout)
        throws IOException, InterruptedException {

        Process process = start(command);
        // Oba strumienie trzeba czytać naraz: pełny bufor jednego z nich
        // zatrzymałby proces. Zamknięcie executora czeka na koniec czytania.
        try (ExecutorService readers = Executors.newVirtualThreadPerTaskExecutor()) {

            Future<String> stdout = readers.submit(() -> read(process.getInputStream()));
            Future<String> stderr = readers.submit(() -> read(process.getErrorStream()));
            boolean finished = waitOrKill(process, timeout);
            if (!finished) {

                return ProcessOutput.afterTimeout();
            }
            int exitCode = process.exitValue();
            return new ProcessOutput(exitCode, stdout.get(), stderr.get(), false);
        } catch (ExecutionException ex) {

            throw new IOException("Nie udało się odczytać wyjścia procesu", ex);
        }
    }

    private static Process start(List<String> command) throws IOException {

        ProcessBuilder builder = new ProcessBuilder(command);
        Map<String, String> environment = builder.environment();
        Set<String> variables = environment.keySet();
        variables.retainAll(PASSED_VARIABLES);
        Process process = builder.start();
        OutputStream stdin = process.getOutputStream();
        stdin.close();
        return process;
    }

    private static boolean waitOrKill(Process process, Duration timeout)
        throws InterruptedException {

        try {

            return process.waitFor(timeout);
        } finally {

            killTree(process);
        }
    }

    /** Samo zabicie yt-dlp zostawiłoby jego ffmpeg. */
    private static void killTree(Process process) {

        // na Linuksie destroyForcibly zamyka strumienie także po końcu procesu, a my
        // możemy jeszcze czytać jego wyjście
        if (!process.isAlive()) {

            return;
        }
        List<ProcessHandle> children = process.descendants().toList();
        process.destroyForcibly();
        children.forEach(ProcessHandle::destroyForcibly);
    }

    /** Nadmiar jest czytany i porzucany, żeby proces mógł pisać dalej. */
    private static String read(InputStream stream) throws IOException {

        try (stream) {

            byte[] kept = stream.readNBytes(MAX_OUTPUT_BYTES);
            stream.transferTo(OutputStream.nullOutputStream());
            return new String(kept, StandardCharsets.UTF_8);
        }
    }
}
