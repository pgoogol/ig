package com.pgoogol.reels.download.ytdlp;

/**
 * @param timedOut proces przekroczył limit i został zabity; pozostałe pola nic
 *                 wtedy nie znaczą
 */
public record ProcessOutput(int exitCode, String stdout, String stderr, boolean timedOut) {

    static ProcessOutput afterTimeout() {

        return new ProcessOutput(-1, "", "", true);
    }

    public boolean succeeded() {

        return !timedOut && exitCode == 0;
    }
}
