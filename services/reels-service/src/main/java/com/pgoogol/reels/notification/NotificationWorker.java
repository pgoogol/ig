package com.pgoogol.reels.notification;

import com.pgoogol.reels.domain.notification.Notification;
import com.pgoogol.reels.domain.port.NotificationSender;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Jedna wiadomość naraz: weź najstarszą, wyślij, zapisz, że czat ją ma. */
@Component
@RequiredArgsConstructor
public class NotificationWorker {

    private final NotificationService notificationService;
    private final NotificationSender notificationSender;

    @Scheduled(fixedDelayString = "${reels.notification.interval}")
    public void sendNext() {

        Optional<Notification> next = notificationService.findNext();
        next.ifPresent(this::send);
    }

    private void send(Notification notification) {

        boolean done = notificationSender.send(notification);
        if (done) {

            notificationService.markNotified(notification);
        }
    }
}
