package com.pgoogol.reels.download.ytdlp;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Program, który udaje yt-dlp. Napisany w Javie, żeby działał też na Windowsie. */
public final class FakeProcess {

    private static final int FLOOD_BYTES = 3 * ProcessRunner.MAX_OUTPUT_BYTES;

    private FakeProcess() {

    }

    static List<String> command(String... arguments) {

        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        List<String> launcher =
            List.of(java.toString(), "-cp", classPath(), FakeProcess.class.getName());
        return Stream.concat(launcher.stream(), Stream.of(arguments)).toList();
    }

    public static void main(String[] arguments) throws Exception {

        switch (arguments[0]) {

            case "answer" -> answer();
            case "fail" -> fail();
            case "flood" -> flood();
            case "environment" -> printEnvironment();
            case "hang" -> hang();
            case "hang-with-child" -> hangWithChild(Path.of(arguments[1]));
            default -> throw new IllegalArgumentException(arguments[0]);
        }
    }

    private static void answer() throws IOException {

        int fromStdin = System.in.read();
        System.out.print("wynik " + fromStdin);
        System.err.print("uwaga");
    }

    private static void fail() {

        System.err.print("ERROR: awaria");
        System.exit(3);
    }

    private static void flood() {

        System.err.print("x".repeat(FLOOD_BYTES));
        System.out.print("koniec");
    }

    private static void printEnvironment() {

        Map<String, String> environment = System.getenv();
        System.out.print(String.join("\n", environment.keySet()));
    }

    private static void hang() throws InterruptedException {

        Thread.sleep(60_000);
    }

    private static void hangWithChild(Path pidFile) throws Exception {

        Process child = new ProcessBuilder(command("hang")).start();
        Path written = Files.writeString(pidFile.resolveSibling("pid.tmp"), child.pid() + "");
        Files.move(written, pidFile);
        hang();
    }

    private static String classPath() {

        try {

            CodeSource source = FakeProcess.class.getProtectionDomain().getCodeSource();
            Path testClasses = Path.of(source.getLocation().toURI());
            CodeSource main = ProcessRunner.class.getProtectionDomain().getCodeSource();
            Path mainClasses = Path.of(main.getLocation().toURI());
            return testClasses + File.pathSeparator + mainClasses;
        } catch (URISyntaxException ex) {

            throw new IllegalStateException(ex);
        }
    }
}
