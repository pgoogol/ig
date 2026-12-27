package com.pgoogol.reels.download.ytdlp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProcessRunnerTest {

    private static final Duration LONG = Duration.ofSeconds(30);

    private final ProcessRunner runner = new ProcessRunner();

    @TempDir
    private Path directory;

    @Test
    @DisplayName("oba strumienie wracają osobno, a proces nie czeka na wejście")
    void run_whenProcessSucceeds_returnsBothStreams() throws Exception {

        // when
        ProcessOutput output = runner.run(FakeProcess.command("answer"), LONG);

        // then
        assertThat(output).isEqualTo(new ProcessOutput(0, "wynik -1", "uwaga", false));
        assertThat(output.succeeded()).isTrue();
    }

    @Test
    @DisplayName("kod błędu i jego treść docierają do nas")
    void run_whenProcessFails_returnsExitCode() throws Exception {

        // when
        ProcessOutput output = runner.run(FakeProcess.command("fail"), LONG);

        // then
        assertThat(output).isEqualTo(new ProcessOutput(3, "", "ERROR: awaria", false));
        assertThat(output.succeeded()).isFalse();
    }

    @Test
    @DisplayName("3 MB błędów nie zatrzymują procesu ani nie zostają w pamięci")
    void run_whenProcessFloodsStderr_keepsOnlyBeginning() throws Exception {

        // when
        ProcessOutput output = runner.run(FakeProcess.command("flood"), LONG);

        // then
        assertThat(output.stdout()).isEqualTo("koniec");
        assertThat(output.stderr()).hasSize(ProcessRunner.MAX_OUTPUT_BYTES);
    }

    @Test
    @DisplayName("wyjście nie ginie, gdy proces skończy się, zanim zaczniemy je czytać")
    void run_whenProcessEndsBeforeReading_returnsOutput() throws Exception {

        // given
        AtomicBoolean busy = new AtomicBoolean(true);
        int carriers = Runtime.getRuntime().availableProcessors();
        IntStream.range(0, carriers).forEach(index -> occupyCarrier(busy));
        Executor later = CompletableFuture.delayedExecutor(2, TimeUnit.SECONDS);
        later.execute(() -> busy.set(false));

        // when
        ProcessOutput output = runner.run(FakeProcess.command("answer"), LONG);

        // then
        assertThat(output).isEqualTo(new ProcessOutput(0, "wynik -1", "uwaga", false));
    }

    @Test
    @DisplayName("zawieszony proces kończy się po limicie czasu")
    void run_whenProcessHangs_stopsAfterTimeout() throws Exception {

        // when
        ProcessOutput output = runner.run(FakeProcess.command("hang"), Duration.ofSeconds(1));

        // then
        assertThat(output.timedOut()).isTrue();
        assertThat(output.succeeded()).isFalse();
    }

    @Test
    @DisplayName("przerwanie zabija też procesy potomne, np. ffmpeg po yt-dlp")
    void run_whenInterrupted_killsWholeProcessTree() throws Exception {

        // given
        Path pidFile = directory.resolve("pid");
        List<String> command = FakeProcess.command("hang-with-child", pidFile.toString());
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {

            Future<ProcessOutput> running = executor.submit(() -> runner.run(command, LONG));
            await().atMost(LONG).until(() -> Files.exists(pidFile));
            long childPid = Long.parseLong(Files.readString(pidFile));

            // when
            running.cancel(true);

            // then
            await().atMost(LONG).untilAsserted(() -> assertThat(isAlive(childPid)).isFalse());
        }
    }

    @Test
    @DisplayName("token API i hasło bazy nie przechodzą do procesu")
    void run_always_passesOnlyBasicEnvironment() throws Exception {

        // when
        ProcessOutput output = runner.run(FakeProcess.command("environment"), LONG);

        // then
        List<String> variables = output.stdout().lines().toList();
        assertAll(
            () -> assertThat(variables).anyMatch("PATH"::equalsIgnoreCase),
            () -> assertThat(System.getenv()).containsKey(ProcessRunnerTest.canary()),
            () -> assertThat(variables).doesNotContain(ProcessRunnerTest.canary()));
    }

    @Test
    @DisplayName("brak programu to wyjątek, a nie pusty wynik")
    void run_whenProgramIsMissing_throwsIoException() {

        // when / then
        assertThatThrownBy(() -> runner.run(List.of("nie-ma-takiego-programu"), LONG))
            .isInstanceOf(IOException.class);
    }

    /** Czytamy na wątkach wirtualnych, więc odczyt ruszy, gdy zwolnią się ich nośniki. */
    private static void occupyCarrier(AtomicBoolean busy) {

        Thread.ofVirtual().start(() -> {

            while (busy.get()) {

                Thread.onSpinWait();
            }
        });
    }

    private static boolean isAlive(long pid) {

        return ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false);
    }

    /** Dowolna zmienna, którą ma ten test, a której proces nie powinien dostać. */
    private static String canary() {

        List<String> passed = List.of("PATH", "HOME", "LANG", "LC_ALL", "TMPDIR", "TEMP", "TMP",
            "SYSTEMROOT", "USERPROFILE");
        return System.getenv().keySet().stream()
            .filter(name -> !passed.contains(name.toUpperCase()))
            .sorted()
            .findFirst()
            .orElseThrow();
    }
}
