package com.scuola.telegram.bot;

import com.scuola.telegram.ASteven.StevenApi;
import com.scuola.telegram.ASteven.WikiPage;
import com.scuola.telegram.Dati.Database;
import com.scuola.telegram.config.ConfigurationManager;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
public class BotCiaoBot implements LongPollingSingleThreadUpdateConsumer {
    private final TelegramClient telegramClient;
    private final StevenApi api = new StevenApi();
    private final Database db;
    public BotCiaoBot(String botToken) throws SQLException {
        this.db = Database.getInstance();
        this.telegramClient =new OkHttpTelegramClient(botToken);
    }
    @Override
    public void consume(Update update) {
        // Controlliamo che l'Update contenga un messaggio con testo
        if (update.hasMessage() && update.getMessage().hasText()) {
            String messageText = update.getMessage().getText();
            long chatId =update.getMessage().getChatId();
            String firstName =update.getMessage().getFrom().getFirstName();
            String botUsername = ConfigurationManager.getInstance().getBotUsername();
            var from = update.getMessage().getFrom();
            String[] parti = messageText.trim().split("\\s+", 2);
            String comando = parti[0].split("@")[0].toLowerCase();
            String argomento = parti.length > 1 ? parti[1] : "";
            long userId = from.getId();
            db.registraUtenti(userId, from.getUserName(), firstName);
            db.RegistraComando(userId, comando);
            switch (comando) {
                case "/gemma" -> cerca(chatId, argomento);
                case "/casuale" -> mostra(chatId, db.leggi("SELECT nome, estratto, immagine_url FROM gemme ORDER BY RANDOM() LIMIT 1"));
                case "/top" -> sendText(chatId, "🔎 Le più cercate:\n" + db.getTopGemme(10));
                case "/quiz" -> quiz(chatId);
                case "/classifica" -> elenco(chatId, "🏆 Classifica (punti)", db.leggi(
                        "SELECT u.nome, COUNT(*) FROM log_comandi l JOIN utenti u ON u.telegram_id = l.telegram_id WHERE l.comando = 'quiz_giusto' GROUP BY u.telegram_id ORDER BY COUNT(*) DESC LIMIT 10"));
                case "/stats" -> elenco(chatId, "📊 Comandi più usati", db.leggi(
                        "SELECT comando, COUNT(*) FROM log_comandi WHERE comando LIKE '/%' GROUP BY comando ORDER BY COUNT(*) DESC LIMIT 5"));
                case "/start" -> sendText(chatId,
                        "Ciao " + firstName + "! 👋 Benvenuto su @" + botUsername + " (v10.3.0)!");
                case "/help"  -> sendText(chatId,
                        " Comandi disponibili:\n/start - Messaggio di benvenuto\n/info - Dettagli tecnici\n/menu - Tastiera interattiva\n/gemma nome - Cerca un personaggio o un episodio\n/casuale\n/quiz\n/classifica\n/top\n/stats");
                case "/info"  -> sendText(chatId,
                        " Powered by Java 25 + Maven + TelegramBots 10.3.0 + .env Singleton!");
                case "/menu"  -> sendInlineMenu(chatId);
                default       -> sendText(chatId, "Comando sconosciuto, usa /help");
            }
        } else if (update.hasCallbackQuery()) {
            String callbackData =update.getCallbackQuery().getData();
            long chatId =update.getCallbackQuery().getMessage().getChatId();
            String callbackId = update.getCallbackQuery().getId();
            try {
                telegramClient.execute(AnswerCallbackQuery.builder()
                        .callbackQueryId(callbackId)
                        .build());
            } catch (TelegramApiException e) {
                e.printStackTrace();
            }

            if (callbackData.startsWith("Q:")) {
                rispostaQuiz(chatId, update.getCallbackQuery().getFrom().getId(), callbackData);
            }

            if ("CHECK_STATUS".equals(callbackData)) {
                sendText(chatId, " Sistema operativo! Token caricato correttamente da .env.");
            }

        }
    }
    private void cerca(long chatId, String nome) {
        if (nome.isBlank()) {
            sendText(chatId, "Scrivi un nome, per esempio: /gemma Garnet");
            return;
        }
        try {
            WikiPage page = api.getGemmaOrPage(nome);
            if (page == null) {
                sendText(chatId, "Non ho trovato nulla. Controlla il nome (in inglese).");
                return;
            }
            db.salvaDatoApi(page);
            mostra(chatId, db.leggi("SELECT nome, estratto, immagine_url FROM gemme WHERE nome = ?", page.title()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            e.printStackTrace();
            sendText(chatId, "TVMaze non risponde, riprova più tardi.");
        }
    }
    private void mostra(long chatId, List<String[]> righe) {
        if (righe.isEmpty()) {
            sendText(chatId, "Nessun dato, prova /gemma Garnet");
            return;
        }
        String[] gemma = righe.getFirst();
        String testo = "💎 " + gemma[0] + "\n\n" + gemma[1];
        if (testo.length() > 1000) testo = testo.substring(0, 1000) + "...";
        if (gemma[2].isBlank()) {
            sendText(chatId, testo);
            return;
        }
        try (var client = java.net.http.HttpClient.newBuilder()
                .followRedirects(java.net.http.HttpClient.Redirect.NORMAL).build()) {
            var richiesta = java.net.http.HttpRequest.newBuilder(java.net.URI.create(gemma[2])).build();
            var risposta = client.send(richiesta, java.net.http.HttpResponse.BodyHandlers.ofByteArray());
            var foto = new InputFile(new java.io.ByteArrayInputStream(risposta.body()), "gemma.jpg");
            telegramClient.execute(SendPhoto.builder().chatId(chatId).photo(foto).caption(testo).build());
        } catch (Exception e) {
            e.printStackTrace();
            sendText(chatId, testo);
        }
    }
    private void elenco(long chatId, String titolo, List<String[]> righe) {
        StringBuilder testo = new StringBuilder(titolo).append("\n");
        for (String[] riga : righe) testo.append(String.join(" - ", riga)).append("\n");
        if (righe.isEmpty()) testo.append("Ancora niente.");
        sendText(chatId, testo.toString());
    }
    private void quiz(long chatId) {
        List<String[]> scelte = new ArrayList<>(db.leggi(
                "SELECT id, nome, estratto FROM gemme WHERE estratto <> '' ORDER BY RANDOM() LIMIT 4"));
        if (scelte.size() < 4) {
            sendText(chatId, "Servono almeno 4 voci nel database.");
            return;
        }
        String[] giusta = scelte.getFirst();
        String indizio = giusta[2];
        for (String parola : giusta[1].split(" ")) indizio = indizio.replace(parola, "???");
        if (indizio.length() > 400) indizio = indizio.substring(0, 400) + "...";
        Collections.shuffle(scelte);
        List<InlineKeyboardRow> righe = new ArrayList<>();
        for (String[] s : scelte) {
            righe.add(new InlineKeyboardRow(InlineKeyboardButton.builder()
                    .text(s[1]).callbackData("Q:" + giusta[0] + ":" + s[0]).build()));
        }
        try {
            telegramClient.execute(SendMessage.builder().chatId(chatId).text("Chi è?\n\n" + indizio)
                    .replyMarkup(InlineKeyboardMarkup.builder().keyboard(righe).build()).build());
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
    private void rispostaQuiz(long chatId, long userId, String dati) {
        String[] parti = dati.split(":");
        boolean corretta = parti[1].equals(parti[2]);
        db.RegistraComando(userId, corretta ? "quiz_giusto" : "quiz_sbagliato");
        var nome = db.leggi("SELECT nome FROM gemme WHERE id = ?", parti[1]);
        if (!nome.isEmpty()) sendText(chatId, (corretta ? "✅ Giusto! " : "❌ Sbagliato! ") + "Era " + nome.getFirst()[0]);
    }
    private void sendText(long chatId,String text){
        SendMessage message = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .build();
        try {
            telegramClient.execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
    private void sendInlineMenu(long chatId) {
        InlineKeyboardButton docsBtn = InlineKeyboardButton.builder()
                .text("📖 Docs v10.3.0")
                .url("https://rubenlagus.github.io/TelegramBotsDocumentation/getting-started.html")
                .build();

        InlineKeyboardButton statusBtn = InlineKeyboardButton.builder()
                .text("⚡ Stato Bot")
                .callbackData("CHECK_STATUS")
                .build();

        InlineKeyboardMarkup keyboard = InlineKeyboardMarkup.builder()
                .keyboardRow(new InlineKeyboardRow(docsBtn, statusBtn))
                .build();

        SendMessage message = SendMessage.builder()
                .chatId(chatId)
                .text("Scegli un'opzione dal menu interattivo:")
                .replyMarkup(keyboard)
                .build();

        try {
            telegramClient.execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }
}
