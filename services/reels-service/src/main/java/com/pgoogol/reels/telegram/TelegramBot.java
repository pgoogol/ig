package com.pgoogol.reels.telegram;

import com.pgoogol.reels.telegram.TelegramUpdate.Chat;
import com.pgoogol.reels.telegram.TelegramUpdate.Message;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Odbiera wiadomości i odpowiada na nie, ale tylko na jednym czacie. */
@Slf4j
@Component
@RequiredArgsConstructor
public class TelegramBot {

    private static final String BROKEN = """
        Coś się zepsuło i nie wiem, czy link trafił do kolejki. Wyślij go jeszcze raz.""";

    private final TelegramClient telegramClient;
    private final BotReplies botReplies;
    private final TelegramProperties properties;

    private long nextUpdateId;

    @Scheduled(fixedDelayString = "${reels.telegram.interval}")
    public void receive() {

        List<TelegramUpdate> updates = telegramClient.receive(nextUpdateId);
        updates.forEach(this::handle);
    }

    private void handle(TelegramUpdate update) {

        nextUpdateId = update.updateId() + 1;
        Optional.ofNullable(update.message()).ifPresent(this::answer);
    }

    private void answer(Message message) {

        Chat chat = message.chat();
        boolean stranger = !Objects.equals(chat.id(), properties.chatId());
        if (stranger) {

            log.warn("Pominięta wiadomość z obcego czatu");
            return;
        }
        String text = Objects.requireNonNullElse(message.text(), "");
        String reply = replyTo(text, chat.id());
        telegramClient.sendText(reply);
    }

    /** Wyjątek nie może uciec: ktoś czeka na odpowiedź, a za nim są następne wiadomości. */
    private String replyTo(String text, long chatId) {

        try {

            return botReplies.replyTo(text, chatId);
        } catch (RuntimeException ex) {

            log.error("Nieobsłużona wiadomość z czatu", ex);
            return BROKEN;
        }
    }
}
