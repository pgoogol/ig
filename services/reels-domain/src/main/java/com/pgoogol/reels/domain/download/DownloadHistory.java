package com.pgoogol.reels.domain.download;

/**
 * Co wiadomo w chwili niepowodzenia.
 *
 * @param failedAttempts nieudane próby tej rolki, licząc bieżącą
 * @param silentReels    ile różnych rolek z rzędu dostało pustą odpowiedź
 * @param previousBlocks ile blokad było od ostatniej odpowiedzi Instagrama
 */
public record DownloadHistory(int failedAttempts, int silentReels, int previousBlocks) {
}
