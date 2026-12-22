package com.scuola.telegram.ASteven;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

public class StevenApi {
    private static final String URL = "https://api.tvmaze.com/singlesearch/shows"
            + "?q=steven+universe&embed%5B%5D=episodes&embed%5B%5D=cast";
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private List<WikiPage> voci;

    // Tutti i personaggi e gli episodi (scaricati una sola volta)
    public List<WikiPage> tutti() throws IOException, InterruptedException {
        if (voci != null) return voci;

        HttpResponse<String> risposta = client.send(HttpRequest.newBuilder(URI.create(URL)).build(),
                HttpResponse.BodyHandlers.ofString());
        if (risposta.statusCode() != 200) {
            throw new IOException("Errore HTTP da TVMaze: " + risposta.statusCode());
        }
        JsonObject dati = JsonParser.parseString(risposta.body()).getAsJsonObject().getAsJsonObject("_embedded");

        List<WikiPage> lista = new ArrayList<>();
        for (JsonElement e : dati.getAsJsonArray("cast")) {
            JsonObject personaggio = e.getAsJsonObject().getAsJsonObject("character");
            String voce = e.getAsJsonObject().getAsJsonObject("person").get("name").getAsString();
            String nome = personaggio.get("name").getAsString();
            lista.add(crea(personaggio, nome, nome + " is a Steven Universe character, voiced by " + voce + "."));
        }
        for (JsonElement e : dati.getAsJsonArray("episodes")) {
            JsonObject episodio = e.getAsJsonObject();
            String trama = episodio.get("summary").isJsonNull() ? ""
                    : episodio.get("summary").getAsString().replaceAll("<[^>]+>", "");
            lista.add(crea(episodio, episodio.get("name").getAsString(), trama));
        }
        voci = lista;
        return voci;
    }

    // Cerca prima il nome esatto, poi un nome che lo contiene
    public WikiPage getGemmaOrPage(String nome) throws IOException, InterruptedException {
        if (nome == null || nome.isBlank()) return null;
        String cercato = nome.trim().toLowerCase();
        for (WikiPage voce : tutti()) {
            if (voce.title().equalsIgnoreCase(cercato)) return voce;
        }
        for (WikiPage voce : tutti()) {
            if (voce.title().toLowerCase().contains(cercato)) return voce;
        }
        return null;
    }

    private WikiPage crea(JsonObject oggetto, String titolo, String testo) {
        WikiThumbnail immagine = null;
        if (oggetto.has("image") && !oggetto.get("image").isJsonNull()) {
            immagine = new WikiThumbnail(oggetto.getAsJsonObject("image").get("medium").getAsString(), 0, 0);
        }
        return new WikiPage(oggetto.get("id").getAsInt(), titolo, testo, immagine);
    }
}
