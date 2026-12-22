package com.scuola.telegram.config;
import io.github.cdimascio.dotenv.Dotenv;
public class ConfigurationManager {
    private static volatile ConfigurationManager instance;
    private final String botToken;
    private final String botUsername;

    private ConfigurationManager() {
        Dotenv dotenv = Dotenv.configure()
                .ignoreIfMissing() // Utile in produzione se si usano env vars di sistema
                .load();

        this.botToken = dotenv.get("BOT_TOKEN");
        this.botUsername = dotenv.get("BOT_USERNAME");

        // Controllo Fail-Fast: blocca subito l'avvio se manca il token
        if (this.botToken == null || this.botToken.isBlank()) {
            throw new IllegalStateException(
                    "ERRORE CRITICO: BOT_TOKEN non trovato o vuoto nel file .env!"
            );
        }
    }

    // Punto di accesso globale (Double-Checked Locking)
    public static ConfigurationManager getInstance() {
        if (instance == null) {
            synchronized (ConfigurationManager.class) {
                if (instance == null) {
                    instance = new ConfigurationManager();
                }
            }
        }
        return instance;
    }

    public String getBotToken() {
        return botToken;
    }

    public String getBotUsername() {
        return (botUsername != null && !botUsername.isBlank()) ? botUsername : "BotCiaoBot";
    }


}
