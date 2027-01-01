package com.pgoogol.reels.telegram;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.notification.Notification;
import com.pgoogol.reels.domain.notification.Notification.NoteReady;
import com.pgoogol.reels.domain.notification.Notification.ReelDelayed;
import com.pgoogol.reels.domain.notification.Notification.ReelFailed;
import com.pgoogol.reels.domain.notification.Notification.StepPaused;
import com.pgoogol.reels.domain.port.NotificationSender;
import com.pgoogol.reels.domain.render.MarkdownFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TelegramNotificationSender implements NotificationSender {

    private static final String REEL_FAILED = """
        Z tej rolki nie będzie notatki: %s
        Powód: %s
        Żeby spróbować od nowa, wyślij link jeszcze raz.""";

    private static final String REEL_DELAYED = """
        Tej rolki jeszcze nie mam: %s
        Powód: %s
        Następna próba za dobę. Żeby nie czekać, wyślij link jeszcze raz.""";

    private static final String STEP_PAUSED = """
        %s stoi. Rolki czekają w kolejce i ruszą same, gdy przyczyna minie.
        Powód: %s""";

    private final TelegramClient telegramClient;
    private final TelegramNoteFormatter noteFormatter;
    private final MarkdownFormatter markdownFormatter;

    @Override
    public boolean send(Notification notification) {

        return switch (notification) {

            case NoteReady(Shortcode shortcode, AnalysisResult note) -> sendNote(shortcode, note);
            case ReelFailed(Shortcode shortcode, String reason) -> {

                String text = REEL_FAILED.formatted(shortcode.url(), reason);
                yield telegramClient.sendText(text);
            }
            case ReelDelayed(Shortcode shortcode, String reason) -> {

                String text = REEL_DELAYED.formatted(shortcode.url(), reason);
                yield telegramClient.sendText(text);
            }
            case StepPaused(WorkerStep step, String reason) -> {

                String text = STEP_PAUSED.formatted(step.label(), reason);
                yield telegramClient.sendText(text);
            }
        };
    }

    /** Przerwana wysyłka zaczyna się od nowa, więc początek notatki może przyjść dwa razy. */
    private boolean sendNote(Shortcode shortcode, AnalysisResult note) {

        List<String> messages = noteFormatter.format(note, shortcode);
        String markdown = markdownFormatter.format(note, shortcode);
        String fileName = shortcode.value() + ".md";
        boolean noteSent = messages.stream().allMatch(telegramClient::sendHtml);
        return noteSent && telegramClient.sendFile(fileName, markdown);
    }
}
