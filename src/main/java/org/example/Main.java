package org.example;

import com.scuola.telegram.ASteven.StevenApi;
import com.scuola.telegram.Dati.Database;
import com.scuola.telegram.bot.BotCiaoBot;
import com.scuola.telegram.config.ConfigurationManager;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;

public class Main {
    static void main() {

        ConfigurationManager config = ConfigurationManager.getInstance();
        String botToken = config.getBotToken();

        try (TelegramBotsLongPollingApplication botsApplication = new TelegramBotsLongPollingApplication()) {

            popolaDatabase();

            botsApplication.registerBot(botToken, new BotCiaoBot(botToken));

            System.out.println(" Bot @" + config.getBotUsername() + " avviato con successo (v10.3.0)!");

            Thread.currentThread().join();
        } catch (Exception e) {
            System.err.println(" Errore durante l'esecuzione del bot:");
            e.printStackTrace();
        }
    }

    // Se la tabella è vuota scarica personaggi ed episodi da TVMaze
    private static void popolaDatabase() throws Exception {
        Database db = Database.getInstance();
        if (!db.leggi("SELECT 1 FROM gemme LIMIT 1").isEmpty()) return;
        for (var voce : new StevenApi().tutti()) db.salvaDatoApi(voce);
        db.esegui("UPDATE gemme SET ricerche = 0");
    }
}
