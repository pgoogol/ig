package com.pgoogol.reels.domain.port;

import com.pgoogol.reels.domain.notification.Notification;

public interface NotificationSender {

    /**
     * @return false, gdy trzeba spróbować później. Wiadomość, której czat nie przyjmie nigdy,
     *     też jest załatwiona, bo następna próba skończyłaby się tak samo
     */
    boolean send(Notification notification);
}
