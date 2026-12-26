package com.pgoogol.reels.download;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Różne rolki, które z rzędu dostały pustą odpowiedź. Lista żyje w pamięci: po
 * restarcie worker wykryje blokadę najwyżej kilka rolek później.
 */
@Component
public class SilentReels {

    private final Set<String> shortcodes = ConcurrentHashMap.newKeySet();

    public void add(String shortcode) {

        shortcodes.add(shortcode);
    }

    public int count() {

        return shortcodes.size();
    }

    public void clear() {

        shortcodes.clear();
    }
}
