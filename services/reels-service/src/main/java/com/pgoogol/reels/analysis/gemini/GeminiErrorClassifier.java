package com.pgoogol.reels.analysis.gemini;

import com.google.genai.errors.ApiException;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.ServiceUnavailable;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Transient;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Set;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;

/**
 * Pytanie jest jedno: czy następna rolka skończyłaby tak samo. Jeśli tak, zawiniło
 * otoczenie. W pozostałych przypadkach próbę traci ta jedna rolka, więc nie
 * zatrzyma innych na zawsze.
 */
@Component
public class GeminiErrorClassifier {

    /** Limit na minutę ma ten sam status i kod, a różni się tylko treścią. */
    private static final String DAILY_LIMIT = "per day";

    /** Klucz, płatności, uprawnienia i nazwa modelu. */
    private static final Set<Integer> REFUSED_STATUSES = Set.of(401, 402, 403, 404);

    /** Trwa godzinami i dotyka każdej rolki, a odmowy zużywają dzienny limit. */
    private static final int OVERLOADED = 503;

    /** Zły klucz wraca jako zwykłe 400, a poznać go można tylko po treści. */
    private static final String INVALID_KEY = "API_KEY_INVALID";

    public AnalysisOutcome classify(RuntimeException ex) {

        return switch (ex) {

            case ApiException refusal -> classifyRefusal(refusal);
            case JacksonException _ -> new Transient("Odpowiedź Gemini nie pasuje do schematu");
            default -> classifyConnection(ex);
        };
    }

    private static AnalysisOutcome classifyRefusal(ApiException refusal) {

        String message = refusal.message();
        if (message.contains(DAILY_LIMIT)) {

            return new ServiceUnavailable("Wyczerpany dzienny limit Gemini");
        }
        boolean overloaded = refusal.code() == OVERLOADED;
        if (overloaded) {

            return new ServiceUnavailable("Gemini jest przeciążone");
        }
        boolean invalidKey = message.contains(INVALID_KEY);
        boolean badSettings = invalidKey || REFUSED_STATUSES.contains(refusal.code());
        if (badSettings) {

            return new ServiceUnavailable("Gemini odrzuca klucz albo model: " + message);
        }
        return new Transient("Błąd Gemini %d: %s".formatted(refusal.code(), message));
    }

    private static AnalysisOutcome classifyConnection(RuntimeException ex) {

        return switch (ex.getCause()) {

            case UnknownHostException _, ConnectException _, NoRouteToHostException _ ->
                new ServiceUnavailable("Brak połączenia z Gemini");
            case SocketTimeoutException _ -> new Transient("Gemini nie odpowiedziało na czas");
            case null, default -> new Transient("Analiza się nie udała: " + ex.getMessage());
        };
    }
}
