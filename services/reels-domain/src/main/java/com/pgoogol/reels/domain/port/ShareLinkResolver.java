package com.pgoogol.reels.domain.port;

public interface ShareLinkResolver {

    /**
     * Zamienia w tekście linki z przycisku „Udostępnij" na adresy, do których prowadzą. Link, o
     * którym Instagram nic nie powie, zostaje bez zmian.
     */
    String resolve(String text);
}
